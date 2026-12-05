package com.campus.market.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.campus.market.dto.LoginDTO;
import com.campus.market.dto.MerchantRegisterDTO;
import com.campus.market.dto.UserRegisterDTO;
import com.campus.market.entity.Merchant;
import org.springframework.web.multipart.MultipartFile;

/**
 * 认证与注册服务接口
 * 覆盖：登录、验证码校验、普通用户注册、商家注册、用户/商家审核
 */
public interface AuthService {

    /**
     * 登录：校验账号密码与审核状态，返回签发的 JWT Token
     * @param dto 登录表单（username/password/role）
     * @return JWT Token 字符串
     */
    String login(LoginDTO dto);

    /**
     * 普通用户注册（状态设为待审核）
     * @param dto         注册表单
     * @param sessionCode session 中保存的验证码
     * @return 新用户ID
     */
    Long registerUser(UserRegisterDTO dto, String sessionCode);

    /**
     * 商家注册（状态设为待审核，上传营业执照与身份证图片）
     * @param dto              注册表单
     * @param businessLicense  营业执照图片
     * @param idCard           身份证图片
     * @param sessionCode      session 中保存的验证码
     * @return 新商家ID
     */
    Long registerMerchant(MerchantRegisterDTO dto, MultipartFile businessLicense,
                          MultipartFile idCard, String sessionCode);

    /**
     * 管理员审核普通用户（通过/驳回），通过后创建钱包并允许登录
     */
    void auditUser(Long userId, boolean pass, String remark);

    /**
     * 管理员审核商家（通过/驳回），通过后创建钱包并允许登录
     */
    void auditMerchant(Long merchantId, boolean pass, String remark);

    /**
     * 管理员分页查询商家（可按状态筛选）
     */
    IPage<Merchant> listMerchants(Integer status, Integer page, Integer size);

    /**
     * 管理员封禁/解封普通用户
     * @param userId 用户ID
     * @param banned true 封禁，false 解封
     */
    void banUser(Long userId, boolean banned);

    /**
     * 管理员调整商家等级（1-5，对应交易费率）
     */
    void updateMerchantLevel(Long merchantId, Integer level);
}
