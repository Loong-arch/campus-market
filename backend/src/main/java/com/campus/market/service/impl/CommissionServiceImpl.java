package com.campus.market.service.impl;

import com.campus.market.entity.Wallet;
import com.campus.market.entity.WalletRecord;
import com.campus.market.mapper.EscrowAccountMapper;
import com.campus.market.service.CommissionService;
import com.campus.market.service.WalletService;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 平台手续费统计实现
 */
@Service
public class CommissionServiceImpl implements CommissionService {

    /** 平台虚拟钱包：owner_type=2, owner_id=0 */
    private static final int OWNER_TYPE_PLATFORM = 2;
    private static final long PLATFORM_OWNER_ID = 0L;

    /** 钱包流水类型：5 手续费 */
    private static final int RECORD_FEE = 5;

    @Resource
    private EscrowAccountMapper escrowAccountMapper;

    @Resource
    private WalletService walletService;

    /**平台钱包余额、⼿续费总额、按商家/按⽉汇总**/
    @Override
    public Map<String, Object> adminSummary() {
        Wallet platformWallet = walletService.getWallet(OWNER_TYPE_PLATFORM, PLATFORM_OWNER_ID);
        Map<String, Object> result = new HashMap<>();
        result.put("platformBalance", platformWallet.getBalance());
        result.put("totals", escrowAccountMapper.sumFeeTotals());
        result.put("byMerchant", escrowAccountMapper.sumFeeByMerchant());
        result.put("byMonth", escrowAccountMapper.sumFeeByMonth());
        return result;
    }

    /**平台钱包 type=5 流⽔，含整单退货冲正的负数记录**/
    @Override
    public List<WalletRecord> platformFeeRecords() {
        return walletService.listWalletRecords(OWNER_TYPE_PLATFORM, PLATFORM_OWNER_ID)
                .stream()
                .filter(r -> r.getType() != null && r.getType() == RECORD_FEE)
                .collect(Collectors.toList());
    }
}
