package com.campus.market;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 校园二手交易市场系统 - 启动类
 *
 * @author campus-market
 */
@SpringBootApplication
// 扫描 Mapper 接口所在包，生成代理实现并注入 Spring 容器
@MapperScan("com.campus.market.mapper")
// 开启定时任务（用于7天自动确认收货）
@EnableScheduling
public class CampusMarketApplication {

    public static void main(String[] args) {
        SpringApplication.run(CampusMarketApplication.class, args);
        System.out.println("==== 校园二手交易市场系统后端启动成功 ====");
    }
}
