package com.campus.market.service.impl;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.market.common.BusinessException;
import com.campus.market.dto.ProductPublishDTO;
import com.campus.market.dto.ProductVO;
import com.campus.market.entity.Merchant;
import com.campus.market.entity.Product;
import com.campus.market.entity.ProductImage;
import com.campus.market.mapper.MerchantMapper;
import com.campus.market.mapper.ProductImageMapper;
import com.campus.market.mapper.ProductMapper;
import com.campus.market.service.FileStorageService;
import com.campus.market.service.ProductService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import javax.annotation.Resource;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 商品服务实现
 */
@Slf4j
@Service
public class ProductServiceImpl implements ProductService {

    /** 商品状态常量 */
    private static final int STATUS_CREATED = 0;   // 创建
    private static final int STATUS_PENDING = 1;   // 待审核
    private static final int STATUS_PUBLISHED = 2; // 已发布
    private static final int STATUS_OFF_SHELF = 5; // 已下架

    @Resource
    private ProductMapper productMapper;

    @Resource
    private ProductImageMapper productImageMapper;

    @Resource
    private MerchantMapper merchantMapper;

    @Resource
    private FileStorageService fileStorageService;

    /**多图落盘 → 插 product（status=0）→ 批量插product_image**/
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long publishProduct(Long merchantId, ProductPublishDTO dto, List<MultipartFile> images) {
        // 1. 校验商家已审核通过
        Merchant merchant = merchantMapper.selectById(merchantId);
        if (merchant == null || merchant.getStatus() != 1) {
            throw new BusinessException("商家未审核通过，不能发布商品");
        }
        // 限时封禁：到期按读取时判断，商家仍可登录处理订单，仅禁止发布新商品
        java.time.LocalDateTime now = java.time.LocalDateTime.now();
        if (merchant.getBanUntil() != null && merchant.getBanUntil().isAfter(now)) {
            throw new BusinessException("账号处于封禁期（至 "
                    + merchant.getBanUntil().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
                    + "），暂不能发布商品");
        }
        // 关店暂停营业：仅禁止发布新商品
        if (Integer.valueOf(1).equals(merchant.getShopClosed())) {
            throw new BusinessException("店铺已暂停营业，暂不能发布商品");
        }

        // 2. 构建商品对象，状态为待审核
        Product product = new Product();
        product.setMerchantId(merchantId);
        product.setName(dto.getName());
        product.setCategory(dto.getCategory());
        product.setOriginalPrice(dto.getOriginalPrice());
        product.setDiscountPrice(dto.getDiscountPrice());
        product.setSize(dto.getSize());
        product.setDescription(dto.getDescription());
        product.setAllowBargain(dto.getAllowBargain() == null ? 0 : dto.getAllowBargain());
        product.setStock(dto.getStock());
        product.setConditionLevel(dto.getConditionLevel() == null ? 1 : dto.getConditionLevel());
        product.setStatus(STATUS_PENDING); // 待审核
        product.setSalesCount(0);
        product.setGoodRate(new java.math.BigDecimal("100.00"));
        productMapper.insert(product);

        // 3. 保存多张图片，写入 product_image（一对多）
        if (images != null && !images.isEmpty()) {
            int sort = 0;
            for (MultipartFile image : images) {
                if (image.isEmpty()) {
                    continue;
                }
                String url = fileStorageService.save(image, "product");
                ProductImage productImage = new ProductImage();
                productImage.setProductId(product.getId());
                productImage.setImageUrl(url);
                productImage.setSortOrder(sort++);
                productImageMapper.insert(productImage);
            }
        }

        log.info("商家 [{}] 发布商品 [{}]，等待审核", merchantId, product.getId());
        return product.getId();
    }

    /**⾸⻚商品⽹格：模糊搜索 + 类别筛选 + 价格/销量/好评率排序**/
    @Override
    public IPage<ProductVO> listProducts(String keyword, String category, String sort, Integer page, Integer size) {
        Page<Product> pageObj = new Page<>(page == null ? 1 : page, size == null ? 10 : size);
        LambdaQueryWrapper<Product> wrapper = new LambdaQueryWrapper<>();
        // 只查询已发布商品
        wrapper.eq(Product::getStatus, STATUS_PUBLISHED);
        // 关店商家的商品前台不可见
        wrapper.notInSql(Product::getMerchantId, "SELECT id FROM merchant WHERE shop_closed = 1 AND deleted = 0");
        // 名称关键词模糊搜索
        if (StrUtil.isNotBlank(keyword)) {
            wrapper.like(Product::getName, keyword);
        }
        // 类别筛选：精确匹配，未传或空串表示不限类别
        if (StrUtil.isNotBlank(category)) {
            wrapper.eq(Product::getCategory, category.trim());
        }
        // 排序：价格升/降、销量、好评率
        if ("price_asc".equals(sort)) {
            wrapper.orderByAsc(Product::getDiscountPrice);
        } else if ("price_desc".equals(sort)) {
            wrapper.orderByDesc(Product::getDiscountPrice);
        } else if ("sales".equals(sort)) {
            wrapper.orderByDesc(Product::getSalesCount);
        } else if ("rate".equals(sort)) {
            wrapper.orderByDesc(Product::getGoodRate);
        } else {
            wrapper.orderByDesc(Product::getCreateTime); // 默认最新
        }
        IPage<Product> productPage = productMapper.selectPage(pageObj, wrapper);

        // product 表不含图片字段，图片存在 product_image 表，列表批量取每个商品的首图作为封面
        List<Product> records = productPage.getRecords();
        Map<Long, String> coverImageMap = new HashMap<>();
        Map<Long, Merchant> merchantMap = new HashMap<>();
        if (!records.isEmpty()) {
            List<Long> productIds = records.stream().map(Product::getId).collect(Collectors.toList());
            List<ProductImage> images = productImageMapper.selectList(new LambdaQueryWrapper<ProductImage>()
                    .in(ProductImage::getProductId, productIds)
                    .orderByAsc(ProductImage::getSortOrder)
                    .orderByAsc(ProductImage::getId));
            for (ProductImage image : images) {
                coverImageMap.putIfAbsent(image.getProductId(), image.getImageUrl());
            }
            // 批量取商家信息（店铺名/名称），避免逐条查询
            List<Long> merchantIds = records.stream().map(Product::getMerchantId)
                    .distinct().collect(Collectors.toList());
            for (Merchant merchant : merchantMapper.selectBatchIds(merchantIds)) {
                merchantMap.put(merchant.getId(), merchant);
            }
        }

        Page<ProductVO> voPage = new Page<>(productPage.getCurrent(), productPage.getSize(), productPage.getTotal());
        voPage.setRecords(records.stream().map(product -> {
            ProductVO vo = new ProductVO();
            BeanUtils.copyProperties(product, vo);
            // 列表只回传封面，详情接口仍返回完整图片列表
            vo.setCoverImage(coverImageMap.get(product.getId()));
            fillMerchant(vo, merchantMap.get(product.getMerchantId()));
            return vo;
        }).collect(Collectors.toList()));
        return voPage;
    }

    /**已发布商品的类别去重，供筛选下拉**/
    @Override
    public List<String> listCategories() {
        // 商品类别为商家发布时自由填写，没有统一字典，直接取已发布商品中非空的类别去重
        QueryWrapper<Product> wrapper = new QueryWrapper<>();
        wrapper.select("DISTINCT category")
                .eq("status", STATUS_PUBLISHED)
                .notInSql("merchant_id", "SELECT id FROM merchant WHERE shop_closed = 1 AND deleted = 0")
                .isNotNull("category")
                .ne("category", "")
                .orderByAsc("category");
        return productMapper.selectObjs(wrapper).stream()
                .map(String::valueOf)
                .filter(StrUtil::isNotBlank)
                .collect(Collectors.toList());
    }

    /**商品详情 + 图⽚列表**/
    @Override
    public ProductVO detailProduct(Long productId) {
        Product product = productMapper.selectById(productId);
        if (product == null) {
            throw new BusinessException("商品不存在");
        }
        // 仅已发布商品可查看，已下架/未审核商品前台不可见
        if (product.getStatus() == null || product.getStatus() != STATUS_PUBLISHED) {
            throw new BusinessException("商品已下架");
        }
        Merchant merchant = merchantMapper.selectById(product.getMerchantId());
        if (merchant == null || merchant.getStatus() == null || merchant.getStatus() != 1) {
            throw new BusinessException("商品已下架");
        }
        // 关店期间店铺与商品前台不可见
        if (Integer.valueOf(1).equals(merchant.getShopClosed())) {
            throw new BusinessException("店铺暂停营业，商品暂不可查看");
        }
        // 复制商品基本信息到 VO
        ProductVO vo = new ProductVO();
        BeanUtils.copyProperties(product, vo);
        fillMerchant(vo, merchant);
        // 查询商品图片列表
        List<ProductImage> images = productImageMapper.selectList(new LambdaQueryWrapper<ProductImage>()
                .eq(ProductImage::getProductId, productId)
                .orderByAsc(ProductImage::getSortOrder));
        vo.setImages(images.stream().map(ProductImage::getImageUrl).collect(Collectors.toList()));
        return vo;
    }

    /** 填充商家店铺名与名称，供前端展示“XXX店” */
    private void fillMerchant(ProductVO vo, Merchant merchant) {
        if (merchant != null) {
            vo.setShopName(merchant.getShopName());
            vo.setMerchantName(merchant.getName());
        }
    }

    /**商家下架（校验归属）**/
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void offShelf(Long merchantId, Long productId) {
        Product product = productMapper.selectById(productId);
        if (product == null) {
            throw new BusinessException("商品不存在");
        }
        // 校验归属：只能下架自己的商品
        if (!product.getMerchantId().equals(merchantId)) {
            throw new BusinessException("无权操作该商品");
        }
        if (product.getStatus() != STATUS_PUBLISHED) {
            throw new BusinessException("商品非已发布状态，不能下架");
        }
        product.setStatus(STATUS_OFF_SHELF);
        productMapper.updateById(product);
        log.info("商家 [{}] 下架商品 [{}]", merchantId, productId);
    }

    /**管理员审核商品**/
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void auditProduct(Long productId, boolean pass, String remark) {
        Product product = productMapper.selectById(productId);
        if (product == null) {
            throw new BusinessException("商品不存在");
        }
        if (product.getStatus() != STATUS_PENDING) {
            throw new BusinessException("该商品已审核，不能重复操作");
        }
        // 通过 -> 已发布(2)；驳回 -> 回到创建(0)，商家可修改后重新提交
        // 若商家店铺仍处于关店状态，审核通过直接落为已下架(5)，避免关店期间商品被放出
        int target = STATUS_CREATED;
        if (pass) {
            Merchant merchant = merchantMapper.selectById(product.getMerchantId());
            target = merchant != null && Integer.valueOf(1).equals(merchant.getShopClosed())
                    ? STATUS_OFF_SHELF : STATUS_PUBLISHED;
        }
        product.setStatus(target);
        productMapper.updateById(product);
        log.info("商品 [{}] 审核结果：{}，备注：{}", productId, pass ? "通过" : "驳回", remark);
    }

    /**商家⾃⼰的商品列表**/
    @Override
    public IPage<Product> listMerchantProducts(Long merchantId, Integer page, Integer size) {
        Page<Product> pageObj = new Page<>(page == null ? 1 : page, size == null ? 10 : size);
        return productMapper.selectPage(pageObj, new LambdaQueryWrapper<Product>()
                .eq(Product::getMerchantId, merchantId)
                .orderByDesc(Product::getCreateTime));
    }

    /**管理员商品列表**/
    @Override
    public IPage<Product> listAllProducts(Integer status, Integer page, Integer size) {
        Page<Product> pageObj = new Page<>(page == null ? 1 : page, size == null ? 10 : size);
        LambdaQueryWrapper<Product> wrapper = new LambdaQueryWrapper<Product>()
                .orderByDesc(Product::getCreateTime);
        if (status != null) {
            wrapper.eq(Product::getStatus, status);
        }
        return productMapper.selectPage(pageObj, wrapper);
    }
}
