package com.campus.market.service.impl;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.market.common.BusinessException;
import com.campus.market.dto.BlacklistDTO;
import com.campus.market.dto.BuyerBlacklistVO;
import com.campus.market.dto.BuyerBlockStatusVO;
import com.campus.market.entity.Admin;
import com.campus.market.entity.BuyerBlacklist;
import com.campus.market.entity.Merchant;
import com.campus.market.entity.User;
import com.campus.market.mapper.AdminMapper;
import com.campus.market.mapper.BuyerBlacklistMapper;
import com.campus.market.mapper.MerchantMapper;
import com.campus.market.mapper.UserMapper;
import com.campus.market.service.BuyerBlacklistService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 买家黑名单服务实现
 * 1. 拉黑/解除在事务内对 user 行加锁，并发下不会产生重复生效记录。
 * 2. 限期拉黑在读取时懒判断到期，不引入定时任务。
 * 3. 平台级拉黑不复用 user.status=3，买家仍可登录、收货、退货、评价。
 */
@Slf4j
@Service
public class BuyerBlacklistServiceImpl implements BuyerBlacklistService {

    private static final int SCOPE_MERCHANT = 1;
    private static final int SCOPE_PLATFORM = 2;

    private static final int STATUS_ACTIVE = 1;
    private static final int STATUS_REVOKED = 0;
    private static final int STATUS_EXPIRED = 2;

    private static final int OPERATOR_MERCHANT = 1;
    private static final int OPERATOR_ADMIN = 2;

    private static final String MSG_PLATFORM = "平台已限制你的购买权限，暂无法购买";
    private static final String MSG_MERCHANT = "该商家已将你加入黑名单，暂无法购买";

    @Resource
    private BuyerBlacklistMapper blacklistMapper;

    @Resource
    private UserMapper userMapper;

    @Resource
    private MerchantMapper merchantMapper;

    @Resource
    private AdminMapper adminMapper;

    /**拉⿊（两个层级⼊⼝）**/

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long blacklistByMerchant(Long merchantId, BlacklistDTO dto, Long operatorId) {
        Merchant merchant = merchantMapper.selectById(merchantId);
        if (merchant == null || merchant.getStatus() == null || merchant.getStatus() != 1) {
            throw new BusinessException("商家未审核通过，不能拉黑买家");
        }
        if (dto.getUserId() == null) {
            throw new BusinessException("请选择要拉黑的买家");
        }
        User user = lockUser(dto.getUserId());
        expireLazy(user.getId(), LocalDateTime.now());
        String operatorName = StrUtil.isNotBlank(merchant.getShopName())
                ? merchant.getShopName() : "商家M" + merchantId;
        return upsert(SCOPE_MERCHANT, merchantId, user.getId(), dto,
                OPERATOR_MERCHANT, operatorId, operatorName);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long blacklistByAdmin(Long userId, BlacklistDTO dto, Long operatorId) {
        User user = lockUser(userId);
        expireLazy(user.getId(), LocalDateTime.now());
        return upsert(SCOPE_PLATFORM, null, user.getId(), dto,
                OPERATOR_ADMIN, operatorId, adminName(operatorId));
    }

    /**解除拉⿊**/

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void revokeByMerchant(Long id, Long merchantId, Long operatorId) {
        BuyerBlacklist record = blacklistMapper.selectById(id);
        if (record == null || record.getScope() == null || record.getScope() != SCOPE_MERCHANT
                || !merchantId.equals(record.getMerchantId())) {
            throw new BusinessException("黑名单记录不存在");
        }
        if (record.getStatus() == null || record.getStatus() != STATUS_ACTIVE) {
            throw new BusinessException("该拉黑记录已失效");
        }
        lockUser(record.getUserId());
        LocalDateTime now = LocalDateTime.now();
        blacklistMapper.update(null, new LambdaUpdateWrapper<BuyerBlacklist>()
                .set(BuyerBlacklist::getStatus, STATUS_REVOKED)
                .set(BuyerBlacklist::getEndTime, now)
                .eq(BuyerBlacklist::getId, id)
                .eq(BuyerBlacklist::getStatus, STATUS_ACTIVE));
        log.info("商家 [{}] 解除对买家 [{}] 的拉黑，记录ID {}", merchantId, record.getUserId(), id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void revokePlatform(Long userId, Long operatorId) {
        lockUser(userId);
        expireLazy(userId, LocalDateTime.now());
        BuyerBlacklist active = findActive(SCOPE_PLATFORM, null, userId);
        if (active == null) {
            throw new BusinessException("该买家当前未被平台拉黑");
        }
        blacklistMapper.update(null, new LambdaUpdateWrapper<BuyerBlacklist>()
                .set(BuyerBlacklist::getStatus, STATUS_REVOKED)
                .set(BuyerBlacklist::getEndTime, LocalDateTime.now())
                .eq(BuyerBlacklist::getId, active.getId())
                .eq(BuyerBlacklist::getStatus, STATUS_ACTIVE));
        log.info("管理员 [{}] 解除买家 [{}] 的平台级拉黑", operatorId, userId);
    }

    /**⿊名单分⻚**/

    @Override
    public IPage<BuyerBlacklistVO> listMerchant(Long merchantId, String keyword, Integer page, Integer size) {
        return list(SCOPE_MERCHANT, merchantId, keyword, page, size);
    }

    @Override
    public IPage<BuyerBlacklistVO> listPlatform(String keyword, Integer page, Integer size) {
        return list(SCOPE_PLATFORM, null, keyword, page, size);
    }

    /**⽣效中的买家 ID 集合**/

    @Override
    public List<Long> activeUserIdsByMerchant(Long merchantId) {
        expireAll();
        return blacklistMapper.selectList(new LambdaQueryWrapper<BuyerBlacklist>()
                        .eq(BuyerBlacklist::getScope, SCOPE_MERCHANT)
                        .eq(BuyerBlacklist::getMerchantId, merchantId)
                        .eq(BuyerBlacklist::getStatus, STATUS_ACTIVE))
                .stream().map(BuyerBlacklist::getUserId).distinct().collect(Collectors.toList());
    }

    @Override
    public List<Long> activePlatformUserIds() {
        expireAll();
        return blacklistMapper.selectList(new LambdaQueryWrapper<BuyerBlacklist>()
                        .eq(BuyerBlacklist::getScope, SCOPE_PLATFORM)
                        .eq(BuyerBlacklist::getStatus, STATUS_ACTIVE))
                .stream().map(BuyerBlacklist::getUserId).distinct().collect(Collectors.toList());
    }

    /**买家当前限制状态**/
    @Override
    public BuyerBlockStatusVO blockStatus(Long userId) {
        expireLazy(userId, LocalDateTime.now());
        List<BuyerBlacklist> records = blacklistMapper.selectList(new LambdaQueryWrapper<BuyerBlacklist>()
                .eq(BuyerBlacklist::getUserId, userId)
                .eq(BuyerBlacklist::getStatus, STATUS_ACTIVE));
        BuyerBlockStatusVO vo = new BuyerBlockStatusVO();
        boolean platform = false;
        List<Long> merchantIds = new ArrayList<>();
        for (BuyerBlacklist r : records) {
            if (r.getScope() != null && r.getScope() == SCOPE_PLATFORM) {
                platform = true;
            } else if (r.getMerchantId() != null) {
                merchantIds.add(r.getMerchantId());
            }
        }
        vo.setPlatformBlocked(platform);
        vo.setBlockedMerchantIds(merchantIds);
        return vo;
    }

    /**校验账号可⽤——堵住封禁后旧 Token 继续下单**/
    @Override
    public void assertUserActive(Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        if (user.getStatus() == null || user.getStatus() != 1) {
            if (user.getStatus() != null && user.getStatus() == 3) {
                throw new BusinessException("账号已被封禁，暂无法购买");
            }
            throw new BusinessException("账号状态异常，暂无法购买");
        }
    }

    /**下单前置校验，命中任⼀⿊名单则整单拒绝**/
    @Override
    public void assertCanBuy(Long userId, Collection<Long> merchantIds) {
        BuyerBlockStatusVO status = blockStatus(userId);
        if (Boolean.TRUE.equals(status.getPlatformBlocked())) {
            throw new BusinessException(MSG_PLATFORM);
        }
        if (merchantIds != null && !merchantIds.isEmpty()) {
            for (Long merchantId : merchantIds) {
                if (merchantId != null && status.getBlockedMerchantIds().contains(merchantId)) {
                    throw new BusinessException(MSG_MERCHANT);
                }
            }
        }
    }

    // ---------------- 内部方法 ----------------

    private Long upsert(int scope, Long merchantId, Long userId, BlacklistDTO dto,
                        int operatorType, Long operatorId, String operatorName) {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime newEnd = dto.getDays() == null ? null : now.plusDays(dto.getDays());
        BuyerBlacklist active = findActive(scope, merchantId, userId);

        if (active != null) {
            // 重复拉黑不新增记录：永久保持永久，限期则取更长截止时间
            boolean existingPermanent = active.getEndTime() == null;
            if (existingPermanent) {
                throw new BusinessException("该买家已在黑名单中");
            }
            if (newEnd != null && !newEnd.isAfter(active.getEndTime())) {
                throw new BusinessException("该买家已在黑名单中");
            }
            blacklistMapper.update(null, new LambdaUpdateWrapper<BuyerBlacklist>()
                    .set(BuyerBlacklist::getEndTime, newEnd)
                    .set(BuyerBlacklist::getReason, dto.getReason())
                    .set(BuyerBlacklist::getOperatorId, operatorId)
                    .set(BuyerBlacklist::getOperatorName, operatorName)
                    .eq(BuyerBlacklist::getId, active.getId()));
            log.info("重复拉黑买家 [{}]，更新记录 {} 截止时间", userId, active.getId());
            return active.getId();
        }

        BuyerBlacklist record = new BuyerBlacklist();
        record.setScope(scope);
        record.setMerchantId(merchantId);
        record.setUserId(userId);
        record.setReason(dto.getReason());
        record.setStartTime(now);
        record.setEndTime(newEnd);
        record.setStatus(STATUS_ACTIVE);
        record.setOperatorType(operatorType);
        record.setOperatorId(operatorId);
        record.setOperatorName(operatorName);
        blacklistMapper.insert(record);
        log.info("拉黑买家 [{}] scope={} merchant={}，记录ID {}", userId, scope, merchantId, record.getId());
        return record.getId();
    }

    private IPage<BuyerBlacklistVO> list(int scope, Long merchantId, String keyword, Integer page, Integer size) {
        expireAll();
        Page<BuyerBlacklist> pageObj = new Page<>(page == null ? 1 : page, size == null ? 10 : size);
        LambdaQueryWrapper<BuyerBlacklist> wrapper = new LambdaQueryWrapper<BuyerBlacklist>()
                .eq(BuyerBlacklist::getScope, scope)
                .eq(BuyerBlacklist::getStatus, STATUS_ACTIVE)
                .orderByDesc(BuyerBlacklist::getId);
        if (scope == SCOPE_MERCHANT) {
            wrapper.eq(BuyerBlacklist::getMerchantId, merchantId);
        }
        if (StrUtil.isNotBlank(keyword)) {
            List<Long> ids = matchUserIds(keyword);
            if (ids.isEmpty()) {
                return new Page<>(pageObj.getCurrent(), pageObj.getSize(), 0);
            }
            wrapper.in(BuyerBlacklist::getUserId, ids);
        }
        IPage<BuyerBlacklist> records = blacklistMapper.selectPage(pageObj, wrapper);

        Map<Long, User> userMap = new HashMap<>();
        List<Long> userIds = records.getRecords().stream()
                .map(BuyerBlacklist::getUserId).distinct().collect(Collectors.toList());
        if (!userIds.isEmpty()) {
            for (User user : userMapper.selectBatchIds(userIds)) {
                userMap.put(user.getId(), user);
            }
        }
        Page<BuyerBlacklistVO> result = new Page<>(records.getCurrent(), records.getSize(), records.getTotal());
        List<BuyerBlacklistVO> vos = new ArrayList<>();
        for (BuyerBlacklist r : records.getRecords()) {
            BuyerBlacklistVO vo = new BuyerBlacklistVO();
            vo.setId(r.getId());
            vo.setScope(r.getScope());
            vo.setMerchantId(r.getMerchantId());
            vo.setUserId(r.getUserId());
            vo.setReason(r.getReason());
            vo.setStartTime(r.getStartTime());
            vo.setEndTime(r.getEndTime());
            vo.setStatus(r.getStatus());
            vo.setOperatorType(r.getOperatorType());
            vo.setOperatorName(r.getOperatorName());
            vo.setCreateTime(r.getCreateTime());
            User user = userMap.get(r.getUserId());
            if (user != null) {
                vo.setUsername(user.getUsername());
                vo.setName(user.getName());
                vo.setBuyerGoodRate(user.getBuyerGoodRate());
            }
            vos.add(vo);
        }
        result.setRecords(vos);
        return result;
    }

    private List<Long> matchUserIds(String keyword) {
        String kw = keyword.trim();
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
        wrapper.and(w -> {
            w.like(User::getUsername, kw).or().like(User::getName, kw);
            try {
                w.or().eq(User::getId, Long.parseLong(kw));
            } catch (NumberFormatException ignored) {
                // 非数字关键词不按ID匹配
            }
        });
        return userMapper.selectList(wrapper).stream().map(User::getId).collect(Collectors.toList());
    }

    private User lockUser(Long userId) {
        if (userId == null) {
            throw new BusinessException("请选择买家");
        }
        User user = userMapper.selectByIdForUpdate(userId);
        if (user == null) {
            throw new BusinessException("买家不存在");
        }
        return user;
    }

    private BuyerBlacklist findActive(int scope, Long merchantId, Long userId) {
        LambdaQueryWrapper<BuyerBlacklist> wrapper = new LambdaQueryWrapper<BuyerBlacklist>()
                .eq(BuyerBlacklist::getScope, scope)
                .eq(BuyerBlacklist::getUserId, userId)
                .eq(BuyerBlacklist::getStatus, STATUS_ACTIVE)
                .orderByDesc(BuyerBlacklist::getId)
                .last("LIMIT 1");
        if (scope == SCOPE_MERCHANT) {
            wrapper.eq(BuyerBlacklist::getMerchantId, merchantId);
        } else {
            wrapper.isNull(BuyerBlacklist::getMerchantId);
        }
        return blacklistMapper.selectOne(wrapper);
    }

    /** 读取时懒清理：过期记录置为已到期 */
    private void expireLazy(Long userId, LocalDateTime now) {
        blacklistMapper.update(null, new LambdaUpdateWrapper<BuyerBlacklist>()
                .set(BuyerBlacklist::getStatus, STATUS_EXPIRED)
                .eq(BuyerBlacklist::getUserId, userId)
                .eq(BuyerBlacklist::getStatus, STATUS_ACTIVE)
                .isNotNull(BuyerBlacklist::getEndTime)
                .le(BuyerBlacklist::getEndTime, now));
    }

    private void expireAll() {
        blacklistMapper.update(null, new LambdaUpdateWrapper<BuyerBlacklist>()
                .set(BuyerBlacklist::getStatus, STATUS_EXPIRED)
                .eq(BuyerBlacklist::getStatus, STATUS_ACTIVE)
                .isNotNull(BuyerBlacklist::getEndTime)
                .le(BuyerBlacklist::getEndTime, LocalDateTime.now()));
    }

    private String adminName(Long operatorId) {
        if (operatorId == null) {
            return "管理员";
        }
        Admin admin = adminMapper.selectById(operatorId);
        if (admin != null && StrUtil.isNotBlank(admin.getName())) {
            return admin.getName();
        }
        return "管理员A" + operatorId;
    }
}
