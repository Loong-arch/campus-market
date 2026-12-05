package com.campus.market.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.campus.market.dto.BannerDTO;
import com.campus.market.dto.BannerVO;
import com.campus.market.entity.Banner;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 首页轮播图服务
 * 公开读取 + 管理员后台维护
 */
public interface BannerService {

    /**
     * 首页生效中的轮播（按排序取前 5 条）
     * 已过滤停用、不在生效时间、以及目标商品下架/店铺未审核的记录
     */
    List<BannerVO> listActiveBanners();

    /**
     * 管理员分页查询轮播图（可按启停状态筛选）
     */
    IPage<Banner> listBanners(Integer status, Integer page, Integer size);

    /**
     * 新增轮播图
     */
    Long createBanner(BannerDTO dto);

    /**
     * 编辑轮播图
     */
    void updateBanner(Long id, BannerDTO dto);

    /**
     * 启用/停用轮播图
     */
    void updateStatus(Long id, Integer status);

    /**
     * 逻辑删除轮播图
     */
    void deleteBanner(Long id);

    /**
     * 上传轮播图片，返回可访问 URL（复用现有上传与静态资源路径）
     */
    String uploadImage(MultipartFile file);
}
