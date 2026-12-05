package com.campus.market.interceptor;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import cn.hutool.jwt.JWT;
import cn.hutool.jwt.JWTUtil;
import com.campus.market.common.Result;
import com.campus.market.common.ResultCode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * Token 登录鉴权拦截器
 * 校验请求头 Authorization 中的 Token（Hutool JWT），
 * 校验通过后将 userId、role 写入请求属性，供 Controller 通过参数或工具类获取。
 */
@Component
public class TokenInterceptor implements HandlerInterceptor {

    /** Token 签名密钥 */
    @Value("${token.secret}")
    private String secret;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        // 放行跨域预检请求
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }

        // 放行公开浏览接口：GET /api/products/**（商品列表/详情）、GET /api/shops/**（店铺列表/详情/店内商品与评价）、
        // GET /api/reviews/merchant/{商家ID}（商家评价）、GET /api/banners（首页轮播）
        if ("GET".equalsIgnoreCase(request.getMethod())
                && (request.getRequestURI().startsWith("/api/products")
                || request.getRequestURI().startsWith("/api/shops")
                || request.getRequestURI().startsWith("/api/banners")
                || request.getRequestURI().matches("^/api/reviews/merchant/\\d+$"))) {
            return true;
        }

        // 从请求头获取 Token（约定格式：Authorization: <token>）
        String token = request.getHeader("Authorization");
        if (StrUtil.isBlank(token)) {
            writeUnauthorized(response);
            return false;
        }

        try {
            // 校验 Token 签名与有效期
            if (!JWTUtil.verify(token, secret.getBytes())) {
                writeUnauthorized(response);
                return false;
            }
            // 解析 Token 载荷，取出用户信息放入请求属性
            JWT jwt = JWTUtil.parseToken(token);
            Long userId = Long.valueOf(String.valueOf(jwt.getPayload("userId")));
            String role = String.valueOf(jwt.getPayload("role"));
            request.setAttribute("userId", userId);
            request.setAttribute("role", role);
        } catch (Exception e) {
            // 解析失败视为未登录
            writeUnauthorized(response);
            return false;
        }
        return true;
    }

    /** 返回 401 统一响应（HTTP 状态保持 200，通过业务 code 区分） */
    private void writeUnauthorized(HttpServletResponse response) throws IOException {
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(JSONUtil.toJsonStr(Result.error(ResultCode.UNAUTHORIZED)));
    }
}
