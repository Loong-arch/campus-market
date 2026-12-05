package com.campus.market.service.impl;

import cn.hutool.core.date.DateUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.crypto.digest.BCrypt;
import cn.hutool.jwt.JWT;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.market.common.BusinessException;
import com.campus.market.common.ResultCode;
import com.campus.market.dto.LoginDTO;
import com.campus.market.dto.MerchantRegisterDTO;
import com.campus.market.dto.UserRegisterDTO;
import com.campus.market.entity.Admin;
import com.campus.market.entity.Merchant;
import com.campus.market.entity.User;
import com.campus.market.mapper.AdminMapper;
import com.campus.market.mapper.MerchantMapper;
import com.campus.market.mapper.UserMapper;
import com.campus.market.service.AuthService;
import com.campus.market.service.FileStorageService;
import com.campus.market.service.WalletService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import javax.annotation.Resource;
import java.math.BigDecimal;
import java.util.Date;

/**
 * 认证服务实现
 * 登录、验证码校验、用户/商家注册（待审核）、管理员审核
 */
@Slf4j
@Service
public class AuthServiceImpl implements AuthService {

    /** 注册状态常量 */
    private static final int STATUS_PENDING = 0;  // 待审核
    private static final int STATUS_PASSED = 1;   // 审核通过
    private static final int STATUS_REJECTED = 2; // 审核驳回
    private static final int STATUS_BANNED = 3;   // 封禁

    /** Token 签名密钥与有效期（秒），对应 application.yml 的 token.secret / token.expire */
    @Value("${token.secret}")
    private String tokenSecret;

    @Value("${token.expire}")
    private int tokenExpire;

    @Resource
    private UserMapper userMapper;

    @Resource
    private MerchantMapper merchantMapper;

    @Resource
    private AdminMapper adminMapper;

    @Resource
    private WalletService walletService;

    @Resource
    private FileStorageService fileStorageService;

    /**按 role 分三⽀（user/merchant/admin），BCrypt 校验 + 状态⻔控 + 签发 JWT*/
    @Override
    public String login(LoginDTO dto) {
        String role = dto.getRole();
        // 根据角色分别校验账号密码与状态，签发 Token
        if ("user".equals(role)) {
            return loginUser(dto);
        } else if ("merchant".equals(role)) {
            return loginMerchant(dto);
        } else if ("admin".equals(role)) {
            return loginAdmin(dto);
        }
        throw new BusinessException("角色参数错误");
    }

    /**验证码校验 → 账号/⼿机号唯⼀校验 → BCrypt 加密→ status=0 待审核**/
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long registerUser(UserRegisterDTO dto, String sessionCode) {
        // 1. 校验图片验证码
        checkCaptcha(dto.getCaptchaCode(), sessionCode);
        // 2. 校验账号、手机号唯一
        checkUserUnique(dto.getUsername(), dto.getPhone());
        // 3. 构建用户对象，状态为待审核
        User user = new User();
        user.setUsername(dto.getUsername());
        user.setPassword(BCrypt.hashpw(dto.getPassword())); // 密码 BCrypt 加密
        user.setName(dto.getName());
        user.setPhone(dto.getPhone());
        user.setEmail(dto.getEmail());
        user.setCity(dto.getCity());
        user.setGender(dto.getGender() == null ? 0 : dto.getGender());
        user.setBankAccount(dto.getBankAccount());
        user.setStatus(STATUS_PENDING);            // 待管理员审核
        user.setBuyerGoodRate(new BigDecimal("100.00")); // 初始好评率100%
        userMapper.insert(user);
        log.info("普通用户 [{}] 注册成功，等待管理员审核", dto.getUsername());
        return user.getId();
    }

    /**额外落盘营业执照和⾝份证，默认 level=1**/
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long registerMerchant(MerchantRegisterDTO dto, MultipartFile businessLicense,
                                 MultipartFile idCard, String sessionCode) {
        // 1. 校验图片验证码
        checkCaptcha(dto.getCaptchaCode(), sessionCode);
        // 2. 校验账号、手机号唯一
        checkMerchantUnique(dto.getUsername(), dto.getPhone());
        // 3. 保存营业执照、身份证图片，返回可访问 URL
        String businessLicenseUrl = fileStorageService.save(businessLicense, "merchant/license");
        String idCardUrl = fileStorageService.save(idCard, "merchant/idcard");
        // 4. 构建商家对象，状态为待审核
        Merchant merchant = new Merchant();
        merchant.setUsername(dto.getUsername());
        merchant.setPassword(BCrypt.hashpw(dto.getPassword()));
        merchant.setName(dto.getName());
        merchant.setPhone(dto.getPhone());
        merchant.setGender(dto.getGender() == null ? 0 : dto.getGender());
        merchant.setBankAccount(dto.getBankAccount());
        merchant.setShopName(dto.getShopName());
        merchant.setBusinessLicenseUrl(businessLicenseUrl);
        merchant.setIdCardUrl(idCardUrl);
        merchant.setLevel(1);         // 默认等级1（费率0.1%）
        merchant.setStatus(STATUS_PENDING); // 待管理员审核
        merchantMapper.insert(merchant);
        log.info("商家 [{}] 注册成功，等待管理员审核", dto.getUsername());
        return merchant.getId();
    }

    /**管理员审核⽤⼾，通过时⾃动开⼾钱包**/
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void auditUser(Long userId, boolean pass, String remark) {
        // 1. 查询用户并校验状态
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        if (user.getStatus() != STATUS_PENDING) {
            throw new BusinessException("该用户已审核，不能重复操作");
        }
        // 2. 更新审核状态：通过(1) 或 驳回(2)
        user.setStatus(pass ? STATUS_PASSED : STATUS_REJECTED);
        userMapper.updateById(user);
        // 3. 审核通过后创建钱包（用户后续才能交易/充值）
        if (pass) {
            walletService.getWallet(0, userId);
        }
        log.info("用户 [{}] 审核结果：{}，备注：{}", userId, pass ? "通过" : "驳回", remark);
    }

    /**管理员审核商家，通过时⾃动开⼾钱包**/
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void auditMerchant(Long merchantId, boolean pass, String remark) {
        // 1. 查询商家并校验状态
        Merchant merchant = merchantMapper.selectById(merchantId);
        if (merchant == null) {
            throw new BusinessException("商家不存" +
                    "在");
        }
        if (merchant.getStatus() != STATUS_PENDING) {
            throw new BusinessException("该商家已审核，不能重复操作");
        }
        // 2. 更新审核状态：通过(1) 或 驳回(2)
        merchant.setStatus(pass ? STATUS_PASSED : STATUS_REJECTED);
        merchantMapper.updateById(merchant);
        // 3. 审核通过后创建商家钱包（后续收款/结算使用）
        if (pass) {
            walletService.getWallet(1, merchantId);
        }
        log.info("商家 [{}] 审核结果：{}，备注：{}", merchantId, pass ? "通过" : "驳回", remark);
    }

    /**管理员查商家列表**/
    @Override
    public IPage<Merchant> listMerchants(Integer status, Integer page, Integer size) {
        Page<Merchant> pageObj = new Page<>(page == null ? 1 : page, size == null ? 10 : size);
        LambdaQueryWrapper<Merchant> wrapper = new LambdaQueryWrapper<Merchant>()
                .orderByDesc(Merchant::getCreateTime);
        if (status != null) {
            wrapper.eq(Merchant::getStatus, status);
        }
        return merchantMapper.selectPage(pageObj, wrapper);
    }

    /**封禁/解封（status 3 ↔ 1）**/
    @Override
    public void banUser(Long userId, boolean banned) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        Integer targetStatus;
        Integer beforeBan;
        if (banned) {
            // 重复封禁不覆盖已记录的封禁前状态
            beforeBan = Integer.valueOf(STATUS_BANNED).equals(user.getStatus())
                    ? user.getStatusBeforeBan() : user.getStatus();
            targetStatus = STATUS_BANNED;
        } else {
            // 解封恢复封禁前状态；无记录时兜底为审核通过
            beforeBan = null;
            targetStatus = user.getStatusBeforeBan() == null ? STATUS_PASSED : user.getStatusBeforeBan();
        }
        userMapper.update(null, new LambdaUpdateWrapper<User>()
                .eq(User::getId, userId)
                .set(User::getStatus, targetStatus)
                .set(User::getStatusBeforeBan, beforeBan));
        log.info("用户 [{}] 已{}，状态恢复为 {}", userId, banned ? "封禁" : "解封", targetStatus);
    }

    /**管理员⼿动调等级（仅影响后续结算）**/
    @Override
    public void updateMerchantLevel(Long merchantId, Integer level) {
        if (level == null || level < 1 || level > 5) {
            throw new BusinessException("商家等级必须在1-5之间");
        }
        Merchant merchant = merchantMapper.selectById(merchantId);
        if (merchant == null) {
            throw new BusinessException("商家不存在");
        }
        merchant.setLevel(level);
        // 人工调整：标记来源为手动，并加 90 天保护期，期内不参与自动评估
        merchant.setLevelSource(0);
        merchant.setLevelUpdateTime(java.time.LocalDateTime.now());
        merchant.setLevelLockUntil(java.time.LocalDateTime.now().plusDays(90));
        merchant.setLevelFailStreak(0);
        merchantMapper.updateById(merchant);
        log.info("商家 [{}] 等级人工调整为 {}，锁定90天", merchantId, level);
    }

    // ==================== 私有方法 ====================

    /**
     * 普通用户登录：校验账号密码 + 审核状态，签发 Token
     */
    private String loginUser(LoginDTO dto) {
        User user = userMapper.selectOne(new LambdaQueryWrapper<User>()
                .eq(User::getUsername, dto.getUsername()));
        if (user == null || !BCrypt.checkpw(dto.getPassword(), user.getPassword())) {
            throw new BusinessException(ResultCode.PASSWORD_ERROR);
        }
        // 待审核/驳回/封禁状态均不可登录
        if (user.getStatus() == STATUS_PENDING) {
            throw new BusinessException(ResultCode.USER_NOT_AUDITED);
        }
        if (user.getStatus() == STATUS_REJECTED) {
            throw new BusinessException("账号审核被驳回，无法登录");
        }
        if (user.getStatus() == STATUS_BANNED) {
            throw new BusinessException(ResultCode.USER_BANNED);
        }
        return generateToken(user.getId(), "user");
    }

    /**
     * 商家登录：校验账号密码 + 审核状态，签发 Token
     */
    private String loginMerchant(LoginDTO dto) {
        Merchant merchant = merchantMapper.selectOne(new LambdaQueryWrapper<Merchant>()
                .eq(Merchant::getUsername, dto.getUsername()));
        if (merchant == null || !BCrypt.checkpw(dto.getPassword(), merchant.getPassword())) {
            throw new BusinessException(ResultCode.PASSWORD_ERROR);
        }
        if (merchant.getStatus() == STATUS_PENDING) {
            throw new BusinessException(ResultCode.USER_NOT_AUDITED);
        }
        if (merchant.getStatus() == STATUS_REJECTED) {
            throw new BusinessException("账号审核被驳回，无法登录");
        }
        if (merchant.getStatus() == STATUS_BANNED) {
            throw new BusinessException(ResultCode.USER_BANNED);
        }
        return generateToken(merchant.getId(), "merchant");
    }

    /**
     * 管理员登录：校验账号密码，签发 Token
     */
    private String loginAdmin(LoginDTO dto) {
        Admin admin = adminMapper.selectOne(new LambdaQueryWrapper<Admin>()
                .eq(Admin::getUsername, dto.getUsername()));
        if (admin == null || !BCrypt.checkpw(dto.getPassword(), admin.getPassword())) {
            throw new BusinessException(ResultCode.PASSWORD_ERROR);
        }
        return generateToken(admin.getId(), "admin");
    }

    /**
     * 签发 JWT Token（Hutool），payload 含 userId 与 role
     */
    private String generateToken(Long userId, String role) {
        JWT jwt = JWT.create()
                .setPayload("userId", userId)
                .setPayload("role", role)
                .setExpiresAt(DateUtil.offsetSecond(new Date(), tokenExpire))
                .setKey(tokenSecret.getBytes());
        return jwt.sign();
    }

    /**
     * 校验图片验证码：与 session 中保存的验证码比对（忽略大小写）
     */
    private void checkCaptcha(String captchaCode, String sessionCode) {
        if (StrUtil.isBlank(sessionCode)) {
            throw new BusinessException(ResultCode.CAPTCHA_ERROR);
        }
        if (!sessionCode.equalsIgnoreCase(captchaCode)) {
            throw new BusinessException(ResultCode.CAPTCHA_ERROR);
        }
    }

    /**
     * 校验普通用户账号、手机号唯一
     */
    private void checkUserUnique(String username, String phone) {
        Long count = userMapper.selectCount(new LambdaQueryWrapper<User>()
                .eq(User::getUsername, username)
                .or()
                .eq(User::getPhone, phone));
        if (count != null && count > 0) {
            throw new BusinessException("账号或手机号已被注册");
        }
    }

    /**
     * 校验商家账号、手机号唯一
     */
    private void checkMerchantUnique(String username, String phone) {
        Long count = merchantMapper.selectCount(new LambdaQueryWrapper<Merchant>()
                .eq(Merchant::getUsername, username)
                .or()
                .eq(Merchant::getPhone, phone));
        if (count != null && count > 0) {
            throw new BusinessException("账号或手机号已被注册");
        }
    }
}
