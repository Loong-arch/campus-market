package com.campus.market.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.campus.market.dto.ProductPublishDTO;
import com.campus.market.dto.ProductVO;
import com.campus.market.entity.Product;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 商品服务接口
 * 覆盖：商品发布、查询、下架、管理员审核
 */
public interface ProductService {

    /**
     * 商家发布商品（含多图上传），状态为待审核
     * @param merchantId 商家ID
     * @param dto        商品表单
     * @param images     商品图片列表
     * @return 新商品ID
     */
    Long publishProduct(Long merchantId, ProductPublishDTO dto, List<MultipartFile> images);

    /**
     * 分页查询已发布商品，支持名称搜索、类别筛选与排序
     * @param keyword  名称关键词
     * @param category 商品类别（精确匹配），为空表示不限类别
     * @param sort     排序方式：price_asc / price_desc / sales / rate
     */
    IPage<ProductVO> listProducts(String keyword, String category, String sort, Integer page, Integer size);

    /**
     * 已发布商品的类别集合（去重，用于首页筛选下拉）
     */
    List<String> listCategories();

    /**
     * 商品详情（含图片列表）
     */
    ProductVO detailProduct(Long productId);

    /**
     * 商家下架商品
     */
    void offShelf(Long merchantId, Long productId);

    /**
     * 管理员审核商品（通过/驳回）
     */
    void auditProduct(Long productId, boolean pass, String remark);

    /**
     * 商家查看自己店铺的商品列表（分页）
     */
    IPage<Product> listMerchantProducts(Long merchantId, Integer page, Integer size);

    /**
     * 管理员分页查询商品（可按状态筛选）
     */
    IPage<Product> listAllProducts(Integer status, Integer page, Integer size);
}
