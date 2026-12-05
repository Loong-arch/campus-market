package com.campus.market.controller;

import cn.hutool.captcha.CaptchaUtil;
import cn.hutool.captcha.LineCaptcha;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * 图片验证码接口
 * 使用 Hutool 生成图片验证码，验证码文本存入 session
 */
@RestController
public class CaptchaController {

    /**
     * 生成图片验证码
     * 直接向响应流输出 PNG 图片，验证码文本存 session（key: captcha）
     * 前端通过 <img src="/api/captcha"> 直接显示
     */
    @GetMapping("/api/captcha")
    public void captcha(HttpServletRequest request, HttpServletResponse response) throws IOException {
        // 生成线段干扰验证码：宽120 高40 4位 干扰线20条
        LineCaptcha captcha = CaptchaUtil.createLineCaptcha(120, 40, 4, 20);

        // 验证码文本存入 session，注册时取出比对
        request.getSession().setAttribute("captcha", captcha.getCode());

        // 禁止缓存，避免浏览器复用旧验证码图片
        response.setContentType("image/png");
        response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate");
        response.setHeader("Pragma", "no-cache");

        // 输出图片流
        captcha.write(response.getOutputStream());
    }
}
