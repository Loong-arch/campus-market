package com.campus.market.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.campus.market.common.BusinessException;
import com.campus.market.common.Result;
import com.campus.market.common.ResultCode;
import com.campus.market.dto.BannerDTO;
import com.campus.market.dto.BannerStatusDTO;
import com.campus.market.entity.Banner;
import com.campus.market.service.BannerService;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import javax.annotation.Resource;
import javax.validation.Valid;

/**
 * 管理员轮播图管理接口
 * 全部需要管理员 token
 */
@RestController
@RequestMapping("/api/admin/banners")
public class AdminBannerController {

    @Resource
    private BannerService bannerService;

    /**
     * 轮播图列表（分页，可按启停状态筛选）
     */
    @GetMapping
    public Result<IPage<Banner>> list(@RequestAttribute("role") String role,
                                      @RequestParam(required = false) Integer status,
                                      @RequestParam(defaultValue = "1") Integer page,
                                      @RequestParam(defaultValue = "10") Integer size) {
        checkAdmin(role);
        return Result.success(bannerService.listBanners(status, page, size));
    }

    /**
     * 新增轮播图
     */
    @PostMapping
    public Result<Long> create(@RequestAttribute("role") String role,
                               @Valid @RequestBody BannerDTO dto) {
        checkAdmin(role);
        return Result.success("新增成功", bannerService.createBanner(dto));
    }

    /**
     * 编辑轮播图
     */
    @PutMapping("/{id}")
    public Result<Void> update(@RequestAttribute("role") String role,
                               @PathVariable("id") Long id,
                               @Valid @RequestBody BannerDTO dto) {
        checkAdmin(role);
        bannerService.updateBanner(id, dto);
        return Result.success("保存成功", null);
    }

    /**
     * 启用/停用轮播图
     */
    @PutMapping("/{id}/status")
    public Result<Void> updateStatus(@RequestAttribute("role") String role,
                                     @PathVariable("id") Long id,
                                     @Valid @RequestBody BannerStatusDTO dto) {
        checkAdmin(role);
        bannerService.updateStatus(id, dto.getStatus());
        return Result.success("状态已更新", null);
    }

    /**
     * 删除轮播图（逻辑删除）
     */
    @DeleteMapping("/{id}")
    public Result<Void> delete(@RequestAttribute("role") String role,
                               @PathVariable("id") Long id) {
        checkAdmin(role);
        bannerService.deleteBanner(id);
        return Result.success("已删除", null);
    }

    /**
     * 上传轮播图片（multipart，字段名 file），返回 /upload/banner/xxx
     */
    @PostMapping("/image")
    public Result<String> uploadImage(@RequestAttribute("role") String role,
                                      @RequestParam("file") MultipartFile file) {
        checkAdmin(role);
        return Result.success(bannerService.uploadImage(file));
    }

    /** 角色校验：仅允许管理员访问 */
    private void checkAdmin(String role) {
        if (!"admin".equals(role)) {
            throw new BusinessException(ResultCode.FORBIDDEN);
        }
    }
}
