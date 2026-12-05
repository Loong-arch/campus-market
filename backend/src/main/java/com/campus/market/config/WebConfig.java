package com.campus.market.config;

import com.campus.market.interceptor.TokenInterceptor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import javax.annotation.Resource;

/**
 * Web MVC 配置类
 * 负责：拦截器注册、跨域、静态资源（文件上传）映射
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Resource
    private TokenInterceptor tokenInterceptor;

    /** 文件上传根路径，对应 application.yml 的 file.upload.path */
    @Value("${file.upload.path}")
    private String uploadPath;

    /**
     * 注册登录鉴权拦截器
     * 放行登录、注册、验证码等无需鉴权的接口，
     * 以及 /upload/** 静态图片资源（<img>/el-image 无法携带 Authorization 头）
     */
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(tokenInterceptor)
                .addPathPatterns("/**")
                .excludePathPatterns(
                        "/api/auth/login",
                        "/api/auth/register/**",
                        "/api/captcha",
                        "/upload/**",
                        "/error"
                );
    }

    /**
     * 跨域配置（前后端分离，前端独立部署时的跨域支持）
     */
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/**")
                .allowedOriginPatterns("*")
                .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .allowCredentials(true)
                .maxAge(3600);
    }

    /**
     * 静态资源映射：将 /upload/** 映射到本地文件上传目录
     * 使上传的图片可通过 URL 直接访问
     */
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/upload/**")
                .addResourceLocations("file:" + uploadPath);
    }
}
