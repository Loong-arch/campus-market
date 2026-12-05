package com.campus.market.service;

import com.campus.market.entity.WalletRecord;

import java.util.List;
import java.util.Map;

/**
 * 平台手续费统计服务
 * 手续费不新建台账表：金额快照在 escrow_account，流水在平台虚拟钱包 wallet_record(type=5)
 */
public interface CommissionService {

    /**
     * 管理端手续费汇总：平台钱包余额、手续费总额、按商家、按月
     */
    Map<String, Object> adminSummary();

    /**
     * 平台手续费流水（平台钱包 type=5，按时间倒序，含整单退货冲正负数记录）
     */
    List<WalletRecord> platformFeeRecords();
}
