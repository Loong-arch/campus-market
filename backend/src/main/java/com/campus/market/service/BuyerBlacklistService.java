package com.campus.market.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.campus.market.dto.BlacklistDTO;
import com.campus.market.dto.BuyerBlacklistVO;
import com.campus.market.dto.BuyerBlockStatusVO;

import java.util.Collection;
import java.util.List;

/**
 * 买家黑名单服务
 * 商家级与平台级独立存储，均支持限期/永久、解除与读取时到期判断
 */
public interface BuyerBlacklistService {

    /** 商家拉黑买家（scope=1） */
    Long blacklistByMerchant(Long merchantId, BlacklistDTO dto, Long operatorId);

    /** 管理员平台级拉黑（scope=2） */
    Long blacklistByAdmin(Long userId, BlacklistDTO dto, Long operatorId);

    /** 商家解除自己名下的拉黑记录 */
    void revokeByMerchant(Long id, Long merchantId, Long operatorId);

    /** 管理员解除某买家的平台级拉黑 */
    void revokePlatform(Long userId, Long operatorId);

    /** 商家黑名单分页 */
    IPage<BuyerBlacklistVO> listMerchant(Long merchantId, String keyword, Integer page, Integer size);

    /** 平台黑名单分页 */
    IPage<BuyerBlacklistVO> listPlatform(String keyword, Integer page, Integer size);

    /** 本店生效中的被拉黑买家ID */
    List<Long> activeUserIdsByMerchant(Long merchantId);

    /** 平台级生效中的被拉黑买家ID */
    List<Long> activePlatformUserIds();

    /** 买家当前限制状态（平台级 + 商家级商家ID集合） */
    BuyerBlockStatusVO blockStatus(Long userId);

    /** 校验用户状态可用（堵住封禁后旧 token 继续下单） */
    void assertUserActive(Long userId);

    /** 校验买家可向这些商家购买，命中平台级或商家级黑名单即抛出提示 */
    void assertCanBuy(Long userId, Collection<Long> merchantIds);
}
