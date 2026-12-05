package com.campus.market.service;

import com.campus.market.entity.PointsRecord;
import com.campus.market.entity.Wallet;
import com.campus.market.entity.WalletRecord;

import java.math.BigDecimal;
import java.util.List;

/**
 * 钱包服务接口
 * 封装钱包余额/积分变动，统一记录流水，保证金额操作并发安全
 */
public interface WalletService {

    /**
     * 获取钱包，不存在则自动创建
     * @param ownerType 账户类型 0普通用户 1商家 2平台（平台钱包 ownerId 固定为 0）
     * @param ownerId   账户ID
     */
    Wallet getWallet(Integer ownerType, Long ownerId);

    /**
     * 扣减余额（余额不足抛业务异常）
     */
    void deductBalance(Integer ownerType, Long ownerId, BigDecimal amount,
                       Integer recordType, Long orderId, String remark);

    /**
     * 增加余额
     */
    void addBalance(Integer ownerType, Long ownerId, BigDecimal amount,
                    Integer recordType, Long orderId, String remark);

    /**
     * 扣减积分（积分不足抛业务异常）
     */
    void deductPoints(Integer ownerType, Long ownerId, Integer points, Long orderId, String remark);

    /**
     * 增加积分
     */
    void addPoints(Integer ownerType, Long ownerId, Integer points, Long orderId, String remark);

    /**
     * 管理员给用户钱包充值
     */
    void recharge(Long userId, BigDecimal amount);

    /**
     * 用户自助充值（模拟支付）
     * 通过 requestNo 保证幂等，单笔与单日累计限额在服务端校验
     * @param userId    充值用户ID
     * @param amount    充值金额（元）
     * @param requestNo 客户端幂等号
     * @return 充值后的最新钱包
     */
    Wallet rechargeByUser(Long userId, BigDecimal amount, String requestNo);

    /**
     * 查询钱包收支流水（按时间倒序）
     */
    List<WalletRecord> listWalletRecords(Integer ownerType, Long ownerId);

    /**
     * 查询积分记录（按时间倒序）
     */
    List<PointsRecord> listPointsRecords(Integer ownerType, Long ownerId);
}
