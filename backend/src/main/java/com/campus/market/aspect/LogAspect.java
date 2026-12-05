package com.campus.market.aspect;

import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Pointcut;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.multipart.MultipartFile;

import javax.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.regex.Pattern;

/**
 * AOP 日志切面示例
 * 使用 @Around 环绕通知记录 Controller 层请求的入参、耗时与返回结果，
 * 体现 Spring AOP 在横切关注点（日志）上的应用。
 */
@Slf4j
@Aspect
@Component
public class LogAspect {

    /** 敏感字段：键名包含 password / passwd / pwd（忽略大小写）时统一替换为掩码 */
    private static final Pattern SENSITIVE_KEY =
            Pattern.compile("password|passwd|pwd", Pattern.CASE_INSENSITIVE);
    private static final String MASK = "******";

    /** 切点：拦截 controller 包下所有 Controller 的公开方法 */
    @Pointcut("execution(* com.campus.market.controller..*.*(..))")
    public void controllerPointcut() {
    }

    /**
     * 环绕通知：记录请求日志
     */
    @Around("controllerPointcut()")
    public Object around(ProceedingJoinPoint joinPoint) throws Throwable {
        long start = System.currentTimeMillis();

        // 获取请求信息
        ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        String method = "UNKNOWN";
        String uri = "UNKNOWN";
        if (attributes != null) {
            HttpServletRequest request = attributes.getRequest();
            method = request.getMethod();
            uri = request.getRequestURI();
        }

        // 获取目标方法签名与参数
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        String className = signature.getDeclaringType().getSimpleName();
        String methodName = signature.getName();
        Object[] args = joinPoint.getArgs();

        log.info("【请求日志】{} {} -> {}.{}({})", method, uri, className, methodName, formatArgs(args));

        Object result;
        try {
            result = joinPoint.proceed();
        } catch (Throwable t) {
            log.error("【异常日志】{}.{} 执行异常，耗时 {}ms", className, methodName, System.currentTimeMillis() - start, t);
            throw t;
        }

        log.info("【响应日志】{}.{} 执行完成，耗时 {}ms", className, methodName, System.currentTimeMillis() - start);
        return result;
    }

    /**
     * 入参转 JSON 并脱敏：password / passwd / pwd 类字段替换为掩码，
     * 其余参数（普通 DTO、路径参数、查询参数、文件名）保持原样输出，便于排查
     */
    private String formatArgs(Object[] args) {
        if (args == null || args.length == 0) {
            return "";
        }
        try {
            JSONArray array = new JSONArray();
            for (Object arg : args) {
                array.add(normalizeArg(arg));
            }
            maskSensitive(array);
            return array.toString();
        } catch (Exception e) {
            // 序列化失败时不回退打印原始入参，避免密码等敏感信息被带出
            return "[参数序列化失败]";
        }
    }

    /**
     * 上传文件只保留文件名与大小，避免把文件内容/内部对象写进日志
     */
    private Object normalizeArg(Object arg) {
        if (arg instanceof MultipartFile) {
            MultipartFile file = (MultipartFile) arg;
            return "MultipartFile[" + file.getOriginalFilename() + ", " + file.getSize() + "B]";
        }
        if (arg instanceof Collection) {
            List<Object> items = new ArrayList<>();
            for (Object item : (Collection<?>) arg) {
                items.add(normalizeArg(item));
            }
            return items;
        }
        return arg;
    }

    /**
     * 递归遍历 JSON，按键名脱敏敏感字段
     */
    private void maskSensitive(Object node) {
        if (node instanceof JSONObject) {
            JSONObject object = (JSONObject) node;
            for (String key : new ArrayList<>(object.keySet())) {
                Object value = object.get(key);
                if (SENSITIVE_KEY.matcher(key).find()) {
                    object.set(key, MASK);
                } else {
                    maskSensitive(value);
                }
            }
        } else if (node instanceof JSONArray) {
            for (Object item : (JSONArray) node) {
                maskSensitive(item);
            }
        }
    }
}
