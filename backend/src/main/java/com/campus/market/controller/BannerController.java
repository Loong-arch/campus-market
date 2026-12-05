package com.campus.market.controller;

import com.campus.market.common.Result;
import com.campus.market.dto.BannerVO;
import com.campus.market.service.BannerService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import java.util.List;

/**
 * 首页轮播图（公开读取）
 * 仅返回生效中的前 5 条，目标商品下架/店铺未审核的已在服务层过滤
 */
@RestController
@RequestMapping("/api/banners")
public class BannerController {

    @Resource
    private BannerService bannerService;

    @GetMapping
    public Result<List<BannerVO>> list() {
        return Result.success(bannerService.listActiveBanners());
    }
}
