package com.campus.market.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.campus.market.dto.BargainCreateDTO;
import com.campus.market.dto.BargainVO;

/**
 * 商品议价服务
 * 覆盖买家出价、买家/商家查询、商家接受/拒绝、按成交价下单
 */
public interface BargainService {

    /**
     * 买家发起报价
     * @param userId 买家用户ID
     * @param dto    商品与出价
     * @return 报价ID
     */
    Long create(Long userId, BargainCreateDTO dto);

    /**
     * 我的报价（分页，可按状态筛选）
     */
    IPage<BargainVO> listMine(Long userId, Integer status, Integer page, Integer size);

    /**
     * 商家收到的报价（分页，可按状态筛选）
     */
    IPage<BargainVO> listMerchant(Long merchantId, Integer status, Integer page, Integer size);

    /**
     * 商家接受报价：固化成交价，给出24小时下单有效期
     */
    void accept(Long merchantId, Long id, String replyMessage);

    /**
     * 商家拒绝报价
     */
    void reject(Long merchantId, Long id, String replyMessage);

    /**
     * 买家按已接受的成交价下单
     * @return 生成的订单ID
     */
    Long placeOrder(Long userId, Long id);
}
