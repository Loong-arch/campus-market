package com.campus.market.service.impl;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.market.common.BusinessException;
import com.campus.market.dto.BannerDTO;
import com.campus.market.dto.BannerVO;
import com.campus.market.entity.Banner;
import com.campus.market.entity.Merchant;
import com.campus.market.entity.Product;
import com.campus.market.mapper.BannerMapper;
import com.campus.market.mapper.MerchantMapper;
import com.campus.market.mapper.ProductMapper;
import com.campus.market.service.BannerService;
import com.campus.market.service.FileStorageService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 首页轮播图服务实现
 */
@Slf4j
@Service
public class BannerServiceImpl implements BannerService {

    /** 商品状态：已发布 */
    private static final int PRODUCT_PUBLISHED = 2;

    /** 轮播展示条数上限 */
    private static final int ACTIVE_LIMIT = 5;

    /** 候选记录最多取多少条（过滤失效目标后再截取上限） */
    private static final int CANDIDATE_LIMIT = 20;

    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Resource
    private BannerMapper bannerMapper;

    @Resource
    private ProductMapper productMapper;

    @Resource
    private MerchantMapper merchantMapper;

    @Resource
    private FileStorageService fileStorageService;

    /**公开：⽣效中、在时间窗内、且⽬标商品/店铺仍有效的，取前 5 条**/
    @Override
    public List<BannerVO> listActiveBanners() {
        LocalDateTime now = LocalDateTime.now();
        LambdaQueryWrapper<Banner> wrapper = new LambdaQueryWrapper<Banner>()
                .eq(Banner::getStatus, 1)
                .eq(Banner::getDeleted, 0)
                .and(w -> w.isNull(Banner::getStartTime).or().le(Banner::getStartTime, now))
                .and(w -> w.isNull(Banner::getEndTime).or().ge(Banner::getEndTime, now))
                .orderByAsc(Banner::getSortOrder)
                .orderByDesc(Banner::getId);
        List<Banner> candidates = bannerMapper.selectPage(new Page<>(1, CANDIDATE_LIMIT), wrapper).getRecords();
        if (candidates.isEmpty()) {
            return new ArrayList<>();
        }

        // 批量校验跳转目标：商品需仍在售（已发布且未删除），店铺需审核通过且未删除
        Set<Long> validProductIds = new HashSet<>();
        Set<Long> validMerchantIds = new HashSet<>();
        List<Long> productIds = candidates.stream()
                .filter(b -> Integer.valueOf(1).equals(b.getLinkType()))
                .map(b -> parseIdQuietly(b.getLinkValue()))
                .filter(id -> id != null)
                .distinct().collect(Collectors.toList());
        List<Long> merchantIds = candidates.stream()
                .filter(b -> Integer.valueOf(2).equals(b.getLinkType()))
                .map(b -> parseIdQuietly(b.getLinkValue()))
                .filter(id -> id != null)
                .distinct().collect(Collectors.toList());
        if (!productIds.isEmpty()) {
            for (Product p : productMapper.selectBatchIds(productIds)) {
                if (p.getStatus() != null && p.getStatus() == PRODUCT_PUBLISHED
                        && !Integer.valueOf(1).equals(p.getDeleted())) {
                    validProductIds.add(p.getId());
                }
            }
        }
        if (!merchantIds.isEmpty()) {
            for (Merchant m : merchantMapper.selectBatchIds(merchantIds)) {
                if (m.getStatus() != null && m.getStatus() == 1
                        && !Integer.valueOf(1).equals(m.getDeleted())) {
                    validMerchantIds.add(m.getId());
                }
            }
        }

        return candidates.stream()
                .filter(b -> {
                    Long targetId = parseIdQuietly(b.getLinkValue());
                    if (targetId == null) {
                        return false;
                    }
                    if (Integer.valueOf(1).equals(b.getLinkType())) {
                        return validProductIds.contains(targetId);
                    }
                    if (Integer.valueOf(2).equals(b.getLinkType())) {
                        return validMerchantIds.contains(targetId);
                    }
                    return false;
                })
                .limit(ACTIVE_LIMIT)
                .map(this::toVO)
                .collect(Collectors.toList());
    }

    /**管理员 CRUD + 上下架 + 逻辑删除**/

    @Override
    public IPage<Banner> listBanners(Integer status, Integer page, Integer size) {
        Page<Banner> pageObj = new Page<>(page == null ? 1 : page, size == null ? 10 : size);
        LambdaQueryWrapper<Banner> wrapper = new LambdaQueryWrapper<Banner>()
                .eq(Banner::getDeleted, 0)
                .orderByAsc(Banner::getSortOrder)
                .orderByDesc(Banner::getId);
        if (status != null) {
            wrapper.eq(Banner::getStatus, status);
        }
        return bannerMapper.selectPage(pageObj, wrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createBanner(BannerDTO dto) {
        Long targetId = validate(dto);
        Banner banner = new Banner();
        fillBanner(banner, dto, targetId);
        banner.setDeleted(0);
        bannerMapper.insert(banner);
        log.info("新增轮播图 [{}]，跳转类型 [{}] 目标 [{}]", banner.getId(), dto.getLinkType(), targetId);
        return banner.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateBanner(Long id, BannerDTO dto) {
        Banner banner = requireBanner(id);
        Long targetId = validate(dto);
        fillBanner(banner, dto, targetId);
        bannerMapper.updateById(banner);
        log.info("编辑轮播图 [{}]", id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateStatus(Long id, Integer status) {
        requireBanner(id);
        if (status == null || (status != 0 && status != 1)) {
            throw new BusinessException("状态取值只能是 0 或 1");
        }
        bannerMapper.update(null, new LambdaUpdateWrapper<Banner>()
                .eq(Banner::getId, id)
                .set(Banner::getStatus, status));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteBanner(Long id) {
        requireBanner(id);
        bannerMapper.update(null, new LambdaUpdateWrapper<Banner>()
                .eq(Banner::getId, id)
                .set(Banner::getDeleted, 1));
        log.info("删除轮播图 [{}]", id);
    }

    /**上传轮播图，复⽤现有上传与静态资源路径**/
    @Override
    public String uploadImage(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("请上传图片");
        }
        // 优先按 Content-Type 判断；部分客户端（curl 等）上传 webp 时为 application/octet-stream，再按扩展名兜底
        String contentType = file.getContentType();
        String filename = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase();
        boolean imageContentType = contentType != null && contentType.startsWith("image/");
        boolean imageExtension = filename.endsWith(".jpg") || filename.endsWith(".jpeg")
                || filename.endsWith(".png") || filename.endsWith(".gif")
                || filename.endsWith(".webp") || filename.endsWith(".bmp");
        if (!imageContentType && !imageExtension) {
            throw new BusinessException("只支持图片文件");
        }
        return fileStorageService.save(file, "banner");
    }

    /** 校验跳转类型与目标是否存在，返回解析后的目标ID */
    private Long validate(BannerDTO dto) {
        if (dto.getLinkType() == null || (dto.getLinkType() != 1 && dto.getLinkType() != 2)) {
            throw new BusinessException("跳转类型仅支持商品或店铺");
        }
        Long targetId = parseIdQuietly(dto.getLinkValue());
        if (targetId == null) {
            throw new BusinessException("跳转目标ID格式不正确");
        }
        if (dto.getLinkType() == 1) {
            if (productMapper.selectById(targetId) == null) {
                throw new BusinessException("跳转商品不存在");
            }
        } else if (merchantMapper.selectById(targetId) == null) {
            throw new BusinessException("跳转店铺不存在");
        }
        LocalDateTime start = parseTime(dto.getStartTime(), "生效开始时间");
        LocalDateTime end = parseTime(dto.getEndTime(), "生效结束时间");
        if (start != null && end != null && !end.isAfter(start)) {
            throw new BusinessException("生效结束时间必须晚于开始时间");
        }
        return targetId;
    }

    /** 把表单字段写入实体，时间字段先解析为 LocalDateTime */
    private void fillBanner(Banner banner, BannerDTO dto, Long targetId) {
        banner.setTitle(StrUtil.trimToNull(dto.getTitle()));
        banner.setImageUrl(dto.getImageUrl().trim());
        banner.setLinkType(dto.getLinkType());
        banner.setLinkValue(String.valueOf(targetId));
        banner.setSortOrder(dto.getSortOrder() == null ? 0 : dto.getSortOrder());
        banner.setStatus(dto.getStatus() == null ? 1 : dto.getStatus());
        banner.setStartTime(parseTime(dto.getStartTime(), "生效开始时间"));
        banner.setEndTime(parseTime(dto.getEndTime(), "生效结束时间"));
    }

    private Banner requireBanner(Long id) {
        Banner banner = bannerMapper.selectById(id);
        if (banner == null || Integer.valueOf(1).equals(banner.getDeleted())) {
            throw new BusinessException("轮播图不存在");
        }
        return banner;
    }

    private BannerVO toVO(Banner banner) {
        BannerVO vo = new BannerVO();
        vo.setId(banner.getId());
        vo.setTitle(banner.getTitle());
        vo.setImageUrl(banner.getImageUrl());
        vo.setLinkType(banner.getLinkType());
        vo.setLinkValue(banner.getLinkValue());
        vo.setSortOrder(banner.getSortOrder());
        return vo;
    }

    private Long parseIdQuietly(String value) {
        if (StrUtil.isBlank(value)) {
            return null;
        }
        try {
            return Long.valueOf(value.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** 支持 "yyyy-MM-dd HH:mm:ss" 与 ISO 两种写法，空串为 null */
    private LocalDateTime parseTime(String value, String fieldName) {
        if (StrUtil.isBlank(value)) {
            return null;
        }
        try {
            return LocalDateTime.parse(value.trim(), TIME_FORMATTER);
        } catch (Exception ignored) {
            try {
                return LocalDateTime.parse(value.trim());
            } catch (Exception e) {
                throw new BusinessException(fieldName + "格式不正确");
            }
        }
    }
}
