package com.campus.market.service;

import com.campus.market.dto.MerchantPunishmentStatusVO;
import com.campus.market.dto.PunishDTO;
import com.campus.market.entity.MerchantPunishment;

import java.util.List;

/**
 * 商家处罚服务：限时封禁与关店下架两类处罚相互独立，可同时生效
 */
public interface MerchantPunishmentService {

    /** 对商家执行处罚，返回处罚记录ID */
    Long punish(Long merchantId, PunishDTO dto, Long operatorId);

    /** 提前解除某类处罚 */
    void revoke(Long merchantId, Integer type, Long operatorId);

    /** 处罚记录（含生效中/已解除/已到期），按时间倒序 */
    List<MerchantPunishment> list(Long merchantId);

    /** 商家当前处罚状态（读取时判断封禁是否到期） */
    MerchantPunishmentStatusVO status(Long merchantId);
}
