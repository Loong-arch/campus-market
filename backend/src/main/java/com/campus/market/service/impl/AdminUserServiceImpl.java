package com.campus.market.service.impl;

import cn.hutool.crypto.digest.BCrypt;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.market.common.BusinessException;
import com.campus.market.dto.UserAdminVO;
import com.campus.market.dto.UserUpdateDTO;
import com.campus.market.entity.BuyerBlacklist;
import com.campus.market.entity.CartItem;
import com.campus.market.entity.MerchantReview;
import com.campus.market.entity.Order;
import com.campus.market.entity.ProductReview;
import com.campus.market.entity.ReturnRequest;
import com.campus.market.entity.User;
import com.campus.market.entity.Wallet;
import com.campus.market.mapper.BuyerBlacklistMapper;
import com.campus.market.mapper.CartItemMapper;
import com.campus.market.mapper.MerchantReviewMapper;
import com.campus.market.mapper.OrderMapper;
import com.campus.market.mapper.ProductReviewMapper;
import com.campus.market.mapper.ReturnRequestMapper;
import com.campus.market.mapper.UserMapper;
import com.campus.market.mapper.WalletMapper;
import com.campus.market.service.AdminUserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 管理端用户服务实现
 */
@Slf4j
@Service
public class AdminUserServiceImpl implements AdminUserService {

    /** 钱包账户类型：普通用户 */
    private static final int OWNER_TYPE_USER = 0;
    /** 黑名单范围：平台级 */
    private static final int BLACKLIST_SCOPE_PLATFORM = 2;
    /** 黑名单状态：生效中 */
    private static final int BLACKLIST_STATUS_ACTIVE = 1;

    @Resource
    private UserMapper userMapper;

    @Resource
    private WalletMapper walletMapper;

    @Resource
    private OrderMapper orderMapper;

    @Resource
    private ReturnRequestMapper returnRequestMapper;

    @Resource
    private CartItemMapper cartItemMapper;

    @Resource
    private BuyerBlacklistMapper buyerBlacklistMapper;

    @Resource
    private ProductReviewMapper productReviewMapper;

    @Resource
    private MerchantReviewMapper merchantReviewMapper;


    /**⽤⼾列表（⼿机号脱敏、银⾏卡脱敏）**/
    @Override
    public IPage<UserAdminVO> pageUsers(String keyword, Integer status, Integer page, Integer size) {
        int current = page == null || page < 1 ? 1 : page;
        int limit = size == null || size < 1 ? 10 : Math.min(size, 100);
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<User>()
                .orderByDesc(User::getCreateTime);
        if (status != null) {
            wrapper.eq(User::getStatus, status);
        }
        if (keyword != null && !keyword.trim().isEmpty()) {
            String kw = keyword.trim();
            wrapper.and(w -> w.like(User::getUsername, kw)
                    .or().like(User::getName, kw)
                    .or().like(User::getPhone, kw));
        }
        IPage<User> userPage = userMapper.selectPage(new Page<>(current, limit), wrapper);
        Page<UserAdminVO> result = new Page<>(userPage.getCurrent(), userPage.getSize(), userPage.getTotal());
        result.setRecords(userPage.getRecords().stream().map(this::toListVO).collect(Collectors.toList()));
        return result;
    }

    /**详情，含钱包余额、积分、订单数、评价数、拉⿊状态**/
    @Override
    public UserAdminVO detail(Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        UserAdminVO vo = toListVO(user);
        vo.setBankAccount(maskBankAccount(user.getBankAccount()));

        Wallet wallet = walletMapper.selectOne(new LambdaQueryWrapper<Wallet>()
                .eq(Wallet::getOwnerType, OWNER_TYPE_USER)
                .eq(Wallet::getOwnerId, userId));
        vo.setWalletBalance(wallet == null || wallet.getBalance() == null ? BigDecimal.ZERO : wallet.getBalance());
        vo.setPoints(wallet == null || wallet.getPoints() == null ? 0 : wallet.getPoints());

        vo.setOrderCount(orderMapper.selectCount(new LambdaQueryWrapper<Order>().eq(Order::getUserId, userId)));
        long productReviews = productReviewMapper.selectCount(new LambdaQueryWrapper<ProductReview>()
                .eq(ProductReview::getUserId, userId));
        long merchantReviews = merchantReviewMapper.selectCount(new LambdaQueryWrapper<MerchantReview>()
                .eq(MerchantReview::getUserId, userId));
        vo.setReviewCount(productReviews + merchantReviews);

        long platformBlocked = buyerBlacklistMapper.selectCount(new LambdaQueryWrapper<BuyerBlacklist>()
                .eq(BuyerBlacklist::getUserId, userId)
                .eq(BuyerBlacklist::getScope, BLACKLIST_SCOPE_PLATFORM)
                .eq(BuyerBlacklist::getStatus, BLACKLIST_STATUS_ACTIVE)
                .and(w -> w.isNull(BuyerBlacklist::getEndTime)
                        .or().gt(BuyerBlacklist::getEndTime, LocalDateTime.now())));
        vo.setPlatformBlocked(platformBlocked > 0);
        return vo;
    }

    /**仅修改姓名/⼿机号/邮箱/城市/性别**/
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateProfile(Long userId, UserUpdateDTO dto) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        // 手机号唯一性校验（排除自身；已注销用户的手机号已改写，不参与占用）
        Long samePhone = userMapper.selectCount(new LambdaQueryWrapper<User>()
                .eq(User::getPhone, dto.getPhone())
                .ne(User::getId, userId));
        if (samePhone != null && samePhone > 0) {
            throw new BusinessException("手机号已被其他账号使用");
        }
        User update = new User();
        update.setId(userId);
        update.setName(dto.getName().trim());
        update.setPhone(dto.getPhone());
        update.setEmail(blankToNull(dto.getEmail()));
        update.setCity(blankToNull(dto.getCity()));
        update.setGender(dto.getGender());
        userMapper.updateById(update);
        log.info("管理员修改用户 [{}] 资料", userId);
    }

    /**注销：先校验⽆未完成订单/退款/余额，再逻辑删除 + 匿名
     化，保留订单与评价审计**/
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteUser(Long userId, Long operatorId, String reason) {
        // 1. 行锁读取，串行化同一用户的并发的封禁/注销/交易校验
        User user = userMapper.selectByIdForUpdate(userId);
        if (user == null || Integer.valueOf(1).equals(user.getDeleted())) {
            throw new BusinessException("用户不存在或已注销");
        }
        // 2. 前置校验：未完成订单（待付款/已付款/已发货/部分退款）
        long unfinishedOrders = orderMapper.selectCount(new LambdaQueryWrapper<Order>()
                .eq(Order::getUserId, userId)
                .in(Order::getStatus, 0, 1, 2, 5));
        if (unfinishedOrders > 0) {
            throw new BusinessException("该用户存在未完成订单，暂不能注销");
        }
        // 3. 前置校验：退货处理中
        long pendingReturns = returnRequestMapper.selectCount(new LambdaQueryWrapper<ReturnRequest>()
                .eq(ReturnRequest::getUserId, userId)
                .eq(ReturnRequest::getStatus, 0));
        if (pendingReturns > 0) {
            throw new BusinessException("该用户有处理中的退货申请，暂不能注销");
        }
        // 4. 前置校验：钱包余额与积分必须为 0
        Wallet wallet = walletMapper.selectOne(new LambdaQueryWrapper<Wallet>()
                .eq(Wallet::getOwnerType, OWNER_TYPE_USER)
                .eq(Wallet::getOwnerId, userId));
        if (wallet != null) {
            if (wallet.getBalance() != null && wallet.getBalance().compareTo(BigDecimal.ZERO) > 0) {
                throw new BusinessException("该用户钱包余额不为 0，请先处理余额");
            }
            if (wallet.getPoints() != null && wallet.getPoints() > 0) {
                throw new BusinessException("该用户积分不为 0，请先处理积分");
            }
        }
        // 5. 逻辑删除 + 匿名化：id 保留，订单/评价/资金流水可继续追溯
        String suffix = String.valueOf(userId);
        User anonymized = new User();
        anonymized.setId(userId);
        anonymized.setUsername("del_" + suffix);
        anonymized.setPhone("del_" + suffix);
        anonymized.setPassword(BCrypt.hashpw(UUID.randomUUID().toString()));
        anonymized.setName("已注销用户");
        anonymized.setEmail(null);
        anonymized.setCity(null);
        anonymized.setBankAccount(null);
        anonymized.setAvatar(null);
        anonymized.setDeleteTime(LocalDateTime.now());
        anonymized.setDeleteOperator(operatorId);
        anonymized.setDeleteReason(truncate(reason, 255));
        if (userMapper.anonymize(anonymized) == 0) {
            throw new BusinessException("注销失败，请刷新后重试");
        }
        // 6. 清空购物车（临时数据，无历史价值）
        cartItemMapper.delete(new LambdaQueryWrapper<CartItem>().eq(CartItem::getUserId, userId));
        // 7. 解除平台级拉黑；商家级拉黑记录保留为历史
        buyerBlacklistMapper.update(null, new LambdaUpdateWrapper<BuyerBlacklist>()
                .eq(BuyerBlacklist::getUserId, userId)
                .eq(BuyerBlacklist::getScope, BLACKLIST_SCOPE_PLATFORM)
                .eq(BuyerBlacklist::getStatus, BLACKLIST_STATUS_ACTIVE)
                .set(BuyerBlacklist::getStatus, 0)
                .set(BuyerBlacklist::getUpdateTime, LocalDateTime.now()));
        log.info("用户 [{}] 已注销（操作人 {}，原因：{}）", userId, operatorId, reason);
    }

    /** 列表对象：不含银行卡、钱包与统计字段 */
    private UserAdminVO toListVO(User user) {
        UserAdminVO vo = new UserAdminVO();
        vo.setId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setName(user.getName());
        vo.setPhone(maskPhone(user.getPhone()));
        vo.setEmail(user.getEmail());
        vo.setCity(user.getCity());
        vo.setGender(user.getGender());
        vo.setStatus(user.getStatus());
        vo.setBuyerGoodRate(user.getBuyerGoodRate());
        vo.setCreateTime(user.getCreateTime());
        return vo;
    }

    /** 手机号脱敏：保留前3位与后4位 */
    private String maskPhone(String phone) {
        if (phone == null || phone.trim().isEmpty()) {
            return phone;
        }
        if (phone.length() < 7) {
            return "****";
        }
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }

    /** 银行卡脱敏：仅保留后4位 */
    private String maskBankAccount(String account) {
        if (account == null || account.trim().isEmpty()) {
            return account;
        }
        if (account.length() <= 4) {
            return "****";
        }
        return "**** **** **** " + account.substring(account.length() - 4);
    }

    private String blankToNull(String value) {
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }

    private String truncate(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        return trimmed.length() > maxLength ? trimmed.substring(0, maxLength) : trimmed;
    }
}
