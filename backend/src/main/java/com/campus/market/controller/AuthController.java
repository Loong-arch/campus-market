package com.campus.market.controller;

import com.campus.market.common.Result;
import com.campus.market.dto.LoginDTO;
import com.campus.market.dto.MerchantRegisterDTO;
import com.campus.market.dto.UserRegisterDTO;
import com.campus.market.service.AuthService;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import javax.validation.Valid;

/**
 * 注册接口
 * 普通用户注册、商家注册（均需图片验证码，注册后待管理员审核）
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    @Resource
    private AuthService authService;

    /**
     * 登录：校验账号密码与审核状态，返回 JWT Token
     * body: { "username": "...", "password": "...", "role": "user/merchant/admin" }
     */
    @PostMapping("/login")
    public Result<String> login(@Valid @RequestBody LoginDTO dto) {
        String token = authService.login(dto);
        return Result.success(token);
    }

    /**
     * 普通用户注册
     * 提交 JSON 表单 + 验证码，注册成功状态为「待审核」，此时不能登录
     */
    @PostMapping("/register/user")
    public Result<Long> registerUser(@Valid @RequestBody UserRegisterDTO dto, HttpServletRequest request) {
        // 从 session 取出验证码，传给 Service 校验
        String sessionCode = (String) request.getSession().getAttribute("captcha");
        Long userId = authService.registerUser(dto, sessionCode);
        // 验证码一次性使用，校验后立即清除
        request.getSession().removeAttribute("captcha");
        return Result.success("注册成功，请等待管理员审核", userId);
    }

    /**
     * 商家注册
     * 提交 multipart 表单 + 营业执照、身份证图片 + 验证码，注册成功状态为「待审核」
     */
    @PostMapping("/register/merchant")
    public Result<Long> registerMerchant(@Valid @ModelAttribute MerchantRegisterDTO dto,
                                         @RequestParam("businessLicense") MultipartFile businessLicense,
                                         @RequestParam("idCard") MultipartFile idCard,
                                         HttpServletRequest request) {
        String sessionCode = (String) request.getSession().getAttribute("captcha");
        Long merchantId = authService.registerMerchant(dto, businessLicense, idCard, sessionCode);
        request.getSession().removeAttribute("captcha");
        return Result.success("注册成功，请等待管理员审核", merchantId);
    }
}
