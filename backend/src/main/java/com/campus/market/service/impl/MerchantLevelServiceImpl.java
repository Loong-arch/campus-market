package com.campus.market.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.campus.market.common.BusinessException;
import com.campus.market.entity.CommissionConfig;
import com.campus.market.entity.Merchant;
import com.campus.market.entity.MerchantLevel;
import com.campus.market.entity.MerchantLevelEval;
import com.campus.market.mapper.CommissionConfigMapper;
import com.campus.market.mapper.EscrowAccountMapper;
import com.campus.market.mapper.MerchantLevelEvalMapper;
import com.campus.market.mapper.MerchantLevelMapper;
import com.campus.market.mapper.MerchantMapper;
import com.campus.market.mapper.MerchantReviewMapper;
import com.campus.market.mapper.ProductReviewMapper;
import com.campus.market.service.MerchantLevelService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 商家等级动态评估实现
 * 半自动：默认只写建议，管理员确认后才修改 merchant.level
 */
@Slf4j
@Service
public class MerchantLevelServiceImpl implements MerchantLevelService {

    private static final int STATUS_PASSED = 1;

    @Resource
    private MerchantMapper merchantMapper;
    @Resource
    private MerchantLevelMapper merchantLevelMapper;
    @Resource
    private MerchantLevelEvalMapper merchantLevelEvalMapper;
    @Resource
    private CommissionConfigMapper commissionConfigMapper;
    @Resource
    private EscrowAccountMapper escrowAccountMapper;
    @Resource
    private ProductReviewMapper productReviewMapper;
    @Resource
    private MerchantReviewMapper merchantReviewMapper;

    /**五档费率与⻔槛的读写，修改后只影响新结算**/

    @Override
    public List<MerchantLevel> listLevels() {
        return merchantLevelMapper.selectList(new LambdaQueryWrapper<MerchantLevel>()
                .orderByAsc(MerchantLevel::getLevel));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateLevels(List<MerchantLevel> levels) {
        if (levels == null || levels.isEmpty()) {
            throw new BusinessException("等级配置不能为空");
        }
        List<MerchantLevel> sorted = new ArrayList<>(levels);
        sorted.sort(Comparator.comparing(MerchantLevel::getLevel));
        BigDecimal lastFee = null;
        BigDecimal lastGmv = null;
        BigDecimal lastSat = null;
        Integer lastOrders = null;
        BigDecimal lastReturn = null;
        for (MerchantLevel lv : sorted) {
            if (lv.getLevel() == null || lv.getLevel() < 1 || lv.getLevel() > 5) {
                throw new BusinessException("等级必须在1-5之间");
            }
            if (lv.getFeeRate() == null || lv.getFeeRate().compareTo(BigDecimal.ZERO) <= 0
                    || lv.getFeeRate().compareTo(new BigDecimal("0.05")) > 0) {
                throw new BusinessException("费率必须大于0且不超过5%");
            }
            if (lv.getMinGmv() == null || lv.getMinSatisfaction() == null
                    || lv.getMinOrders() == null || lv.getMaxReturnRate() == null) {
                throw new BusinessException("等级门槛不能为空");
            }
            // 等级越高：费率不降、GMV/满意度/单数门槛不降、允许退货率不升
            if (lastFee != null && lv.getFeeRate().compareTo(lastFee) < 0) {
                throw new BusinessException("等级越高费率必须越高或持平");
            }
            if (lastGmv != null && lv.getMinGmv().compareTo(lastGmv) < 0) {
                throw new BusinessException("等级越高成交额门槛不能降低");
            }
            if (lastSat != null && lv.getMinSatisfaction().compareTo(lastSat) < 0) {
                throw new BusinessException("等级越高满意度门槛不能降低");
            }
            if (lastOrders != null && lv.getMinOrders() < lastOrders) {
                throw new BusinessException("等级越高成交单数门槛不能降低");
            }
            if (lastReturn != null && lv.getMaxReturnRate().compareTo(lastReturn) > 0) {
                throw new BusinessException("等级越高退货率上限不能提高");
            }
            lastFee = lv.getFeeRate();
            lastGmv = lv.getMinGmv();
            lastSat = lv.getMinSatisfaction();
            lastOrders = lv.getMinOrders();
            lastReturn = lv.getMaxReturnRate();
        }
        for (MerchantLevel lv : sorted) {
            merchantLevelMapper.updateById(lv);
        }
    }

    /**全局评估配置（窗⼝天数、样本量等**/

    @Override
    public CommissionConfig getConfig() {
        CommissionConfig config = commissionConfigMapper.selectById(1);
        if (config == null) {
            config = defaultConfig();
        }
        return config;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateConfig(CommissionConfig config) {
        if (config == null) {
            throw new BusinessException("配置不能为空");
        }
        if (config.getWindowDays() == null || config.getWindowDays() < 1 || config.getWindowDays() > 366) {
            throw new BusinessException("统计窗口需在1-366天之间");
        }
        if (config.getMinOrders() == null || config.getMinOrders() < 1) {
            throw new BusinessException("最少成交单数至少为1");
        }
        if (config.getMinReviews() == null || config.getMinReviews() < 1) {
            throw new BusinessException("最少评价数至少为1");
        }
        if (config.getAutoApply() == null || (config.getAutoApply() != 0 && config.getAutoApply() != 1)) {
            throw new BusinessException("自动生效开关只能为0或1");
        }
        if (config.getMaxStep() == null || config.getMaxStep() < 1 || config.getMaxStep() > 3) {
            throw new BusinessException("单次调整级数需在1-3之间");
        }
        if (config.getDowngradeProtectDays() == null || config.getDowngradeProtectDays() < 0) {
            throw new BusinessException("降级保护天数不能为负");
        }
        if (config.getDowngradeConfirmTimes() == null || config.getDowngradeConfirmTimes() < 1) {
            throw new BusinessException("降级确认次数至少为1");
        }
        config.setId(1);
        config.setUpdateTime(LocalDateTime.now());
        if (commissionConfigMapper.selectById(1) == null) {
            commissionConfigMapper.insert(config);
        } else {
            commissionConfigMapper.updateById(config);
        }
    }

    /**管理端：商家 + 近 90 天指标 + 待确认建议**/
    @Override
    public List<Map<String, Object>> adminOverview() {
        CommissionConfig config = getConfig();
        List<MerchantLevel> levels = listLevels();
        List<Merchant> merchants = merchantMapper.selectList(new LambdaQueryWrapper<Merchant>()
                .eq(Merchant::getStatus, STATUS_PASSED)
                .eq(Merchant::getDeleted, 0)
                .orderByAsc(Merchant::getId));
        List<Map<String, Object>> result = new ArrayList<>();
        for (Merchant merchant : merchants) {
            Metrics metrics = computeMetrics(merchant.getId(), config.getWindowDays());
            int eligible = determineEligible(levels, metrics);
            Map<String, Object> row = new HashMap<>();
            row.put("id", merchant.getId());
            row.put("username", merchant.getUsername());
            row.put("shopName", merchant.getShopName());
            row.put("level", merchant.getLevel());
            row.put("levelSource", merchant.getLevelSource());
            row.put("levelUpdateTime", merchant.getLevelUpdateTime());
            row.put("levelLockUntil", merchant.getLevelLockUntil());
            row.put("levelFailStreak", merchant.getLevelFailStreak());
            row.put("feeRate", feeRateOf(levels, merchant.getLevel()));
            row.put("gmv", metrics.gmv);
            row.put("orderCount", metrics.orderCount);
            row.put("reviewCount", metrics.reviewCount);
            row.put("satisfaction", metrics.satisfaction);
            row.put("returnRate", metrics.returnRate);
            row.put("eligibleLevel", eligible);
            row.put("pendingEval", latestPendingEval(merchant.getId()));
            result.add(row);
        }
        return result;
    }

    /**全量评估⼀次（定时任务调⽤），返回评估商家数**/
    @Override
    @Transactional(rollbackFor = Exception.class)
    public int evaluateAll(String handler) {
        CommissionConfig config = getConfig();
        List<MerchantLevel> levels = listLevels();
        List<Merchant> merchants = merchantMapper.selectList(new LambdaQueryWrapper<Merchant>()
                .eq(Merchant::getStatus, STATUS_PASSED)
                .eq(Merchant::getDeleted, 0));
        LocalDateTime now = LocalDateTime.now();
        for (Merchant merchant : merchants) {
            try {
                evaluateOne(merchant, levels, config, now, handler);
            } catch (Exception e) {
                log.error("商家 {} 等级评估失败", merchant.getId(), e);
            }
        }
        log.info("商家等级评估完成，共 {} 家，操作人 {}", merchants.size(), handler);
        return merchants.size();
    }

    /**评估记录查询、管理员确认/忽略**/

    @Override
    public List<MerchantLevelEval> listEvals(Integer status) {
        LambdaQueryWrapper<MerchantLevelEval> wrapper = new LambdaQueryWrapper<MerchantLevelEval>()
                .orderByDesc(MerchantLevelEval::getEvalTime)
                .orderByDesc(MerchantLevelEval::getId)
                .last("LIMIT 200");
        if (status != null) {
            wrapper.eq(MerchantLevelEval::getStatus, status);
        }
        return merchantLevelEvalMapper.selectList(wrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void confirmEval(Long evalId, boolean approve, Long adminId) {
        MerchantLevelEval eval = merchantLevelEvalMapper.selectById(evalId);
        if (eval == null) {
            throw new BusinessException("评估建议不存在");
        }
        if (eval.getStatus() == null || eval.getStatus() != 0) {
            throw new BusinessException("该建议已处理，不能重复操作");
        }
        Merchant merchant = merchantMapper.selectById(eval.getMerchantId());
        if (merchant == null) {
            throw new BusinessException("商家不存在");
        }
        LocalDateTime now = LocalDateTime.now();
        if (approve) {
            if (eval.getSuggestLevel() == null) {
                throw new BusinessException("建议等级为空");
            }
            applyLevel(merchant, eval.getSuggestLevel(), now);
            eval.setFinalLevel(eval.getSuggestLevel());
            eval.setStatus(1);
        } else {
            eval.setStatus(2);
        }
        eval.setHandleTime(now);
        eval.setHandler("A" + adminId);
        merchantLevelEvalMapper.updateById(eval);
        // 同商家其他待确认建议作废，避免基于旧指标重复确认
        merchantLevelEvalMapper.update(null, new LambdaUpdateWrapper<MerchantLevelEval>()
                .eq(MerchantLevelEval::getMerchantId, eval.getMerchantId())
                .eq(MerchantLevelEval::getStatus, 0)
                .ne(MerchantLevelEval::getId, evalId)
                .set(MerchantLevelEval::getStatus, 2)
                .set(MerchantLevelEval::getHandleTime, now)
                .set(MerchantLevelEval::getHandler, "system"));
    }

    /**商家端：当前等级费率、窗⼝指标、升级差距**/
    @Override
    public Map<String, Object> merchantDetail(Long merchantId) {
        Merchant merchant = merchantMapper.selectById(merchantId);
        if (merchant == null) {
            throw new BusinessException("商家不存在");
        }
        CommissionConfig config = getConfig();
        List<MerchantLevel> levels = listLevels();
        Metrics metrics = computeMetrics(merchantId, config.getWindowDays());
        int current = merchant.getLevel() == null ? 1 : merchant.getLevel();
        int eligible = determineEligible(levels, metrics);
        int nextLevel = Math.min(5, current + 1);
        MerchantLevel next = levels.stream().filter(l -> l.getLevel() == nextLevel).findFirst().orElse(null);
        BigDecimal satisfaction = metrics.satisfaction == null ? BigDecimal.ZERO : metrics.satisfaction;

        Map<String, Object> result = new HashMap<>();
        result.put("merchantId", merchant.getId());
        result.put("shopName", merchant.getShopName());
        result.put("level", current);
        result.put("feeRate", feeRateOf(levels, current));
        result.put("levelSource", merchant.getLevelSource());
        result.put("levelUpdateTime", merchant.getLevelUpdateTime());
        result.put("levelLockUntil", merchant.getLevelLockUntil());
        result.put("levelFailStreak", merchant.getLevelFailStreak());
        result.put("windowDays", config.getWindowDays());
        result.put("gmv", metrics.gmv);
        result.put("orderCount", metrics.orderCount);
        result.put("reviewCount", metrics.reviewCount);
        result.put("satisfaction", metrics.satisfaction);
        result.put("returnRate", metrics.returnRate);
        result.put("eligibleLevel", eligible);
        result.put("sampleEnough", metrics.orderCount >= config.getMinOrders()
                && metrics.reviewCount >= config.getMinReviews());
        result.put("minOrders", config.getMinOrders());
        result.put("minReviews", config.getMinReviews());
        result.put("pendingEval", latestPendingEval(merchantId));
        if (next != null) {
            Map<String, Object> gap = new HashMap<>();
            gap.put("level", next.getLevel());
            gap.put("feeRate", next.getFeeRate());
            gap.put("gmvNeed", maxZero(next.getMinGmv().subtract(metrics.gmv)));
            gap.put("satisfactionNeed", maxZero(next.getMinSatisfaction().subtract(satisfaction)));
            gap.put("orderNeed", Math.max(0, next.getMinOrders() - metrics.orderCount));
            gap.put("returnRateExcess", maxZero(metrics.returnRate.subtract(next.getMaxReturnRate())));
            result.put("nextLevelGap", gap);
        }
        return result;
    }

    /**商家⼿续费明细（含退款冲正说明）**/
    @Override
    public List<Map<String, Object>> merchantFeeRecords(Long merchantId) {
        List<Map<String, Object>> records = escrowAccountMapper.merchantFeeRecords(merchantId);
        for (Map<String, Object> row : records) {
            int escrowStatus = toInt(row.get("status"));
            int orderStatus = toInt(row.get("orderStatus"));
            String note;
            if (escrowStatus == 1) {
                note = "已结算，手续费已扣除";
            } else if (orderStatus == 6) {
                note = "整单退货，手续费已冲正";
            } else {
                note = "部分退货，手续费不退";
            }
            row.put("feeNote", note);
        }
        return records;
    }

    // ==================== 内部实现 ====================

    private void evaluateOne(Merchant merchant, List<MerchantLevel> levels,
                             CommissionConfig config, LocalDateTime now, String handler) {
        int current = merchant.getLevel() == null ? 1 : merchant.getLevel();
        Metrics metrics = computeMetrics(merchant.getId(), config.getWindowDays());
        LocalDateTime lockUntil = merchant.getLevelLockUntil();
        if (lockUntil != null && lockUntil.isAfter(now)) {
            saveEval(merchant, current, current, metrics, 2, null,
                    "人工调整保护期内（至 " + lockUntil.toLocalDate() + "），本次不评估", now, handler);
            return;
        }
        boolean sampleEnough = metrics.orderCount >= config.getMinOrders()
                && metrics.reviewCount >= config.getMinReviews();
        if (!sampleEnough) {
            saveEval(merchant, current, current, metrics, 2, null,
                    "样本不足：已结算 " + metrics.orderCount + " 单（需≥" + config.getMinOrders()
                            + "）、评价 " + metrics.reviewCount + " 条（需≥" + config.getMinReviews()
                            + "），暂不调整", now, handler);
            return;
        }

        int eligible = determineEligible(levels, metrics);
        int target = eligible;
        int maxStep = config.getMaxStep() == null ? 1 : config.getMaxStep();
        if (target > current + maxStep) {
            target = current + maxStep;
        }
        if (target < current - maxStep) {
            target = current - maxStep;
        }

        int oldStreak = merchant.getLevelFailStreak() == null ? 0 : merchant.getLevelFailStreak();
        boolean below = eligible < current;
        int newStreak = below ? oldStreak + 1 : 0;
        String reason;

        if (target < current) {
            LocalDateTime lastUpdate = merchant.getLevelUpdateTime();
            int protectDays = config.getDowngradeProtectDays() == null ? 60 : config.getDowngradeProtectDays();
            int confirmTimes = config.getDowngradeConfirmTimes() == null ? 2 : config.getDowngradeConfirmTimes();
            if (lastUpdate != null && lastUpdate.plusDays(protectDays).isAfter(now)) {
                target = current;
                reason = "升级后降级保护期内（至 " + lastUpdate.plusDays(protectDays).toLocalDate() + "），本次不降级";
            } else if (newStreak < confirmTimes) {
                target = current;
                reason = "首次未达标（" + newStreak + "/" + confirmTimes + "），进入观察期，暂不降级";
            } else {
                reason = "连续 " + newStreak + " 次未达标，建议降级至 L" + target;
            }
        } else if (target > current) {
            reason = "指标满足 L" + target + " 门槛，建议升级";
        } else {
            reason = "指标与当前等级匹配，维持 L" + current;
        }

        boolean applied = false;
        if (target != current && Integer.valueOf(1).equals(config.getAutoApply())) {
            applyLevel(merchant, target, now);
            applied = true;
            reason = "指标满足 L" + target + " 门槛，已自动调整";
        }
        if (!applied) {
            int streakToSave = below ? newStreak : 0;
            if (!Objects.equals(streakToSave, oldStreak)) {
                merchant.setLevelFailStreak(streakToSave);
                merchantMapper.updateById(merchant);
            }
        }

        if (target == current) {
            saveEval(merchant, current, current, metrics, 2, null, reason, now, handler);
        } else if (applied) {
            saveEval(merchant, current, target, metrics, 1, target, reason, now, handler);
        } else {
            saveEval(merchant, current, target, metrics, 0, null, reason, now, handler);
        }
    }

    private void saveEval(Merchant merchant, int oldLevel, int suggestLevel, Metrics metrics,
                          int status, Integer finalLevel, String reason,
                          LocalDateTime now, String handler) {
        MerchantLevelEval eval = new MerchantLevelEval();
        eval.setMerchantId(merchant.getId());
        eval.setOldLevel(oldLevel);
        eval.setSuggestLevel(suggestLevel);
        eval.setFinalLevel(finalLevel);
        eval.setSatisfaction(metrics.satisfaction);
        eval.setGmv(metrics.gmv);
        eval.setOrderCount(metrics.orderCount);
        eval.setReviewCount(metrics.reviewCount);
        eval.setReturnRate(metrics.returnRate);
        eval.setReason(reason);
        eval.setStatus(status);
        eval.setEvalTime(now);
        if (status != 0) {
            eval.setHandleTime(now);
            eval.setHandler(handler);
        }
        merchantLevelEvalMapper.insert(eval);
    }

    private void applyLevel(Merchant merchant, int target, LocalDateTime now) {
        merchant.setLevel(target);
        merchant.setLevelSource(1);
        merchant.setLevelUpdateTime(now);
        merchant.setLevelFailStreak(0);
        merchantMapper.updateById(merchant);
    }

    private Metrics computeMetrics(Long merchantId, Integer windowDays) {
        LocalDateTime since = LocalDateTime.now().minusDays(windowDays == null ? 90 : windowDays);
        Metrics metrics = new Metrics();
        Map<String, Object> gmvRow = escrowAccountMapper.merchantGmv(merchantId, since);
        metrics.gmv = toDecimal(gmvRow == null ? null : gmvRow.get("gmv"));
        metrics.orderCount = toInt(gmvRow == null ? null : gmvRow.get("orderCount"));
        metrics.refundCount = escrowAccountMapper.merchantRefundCount(merchantId, since);
        int total = metrics.orderCount + metrics.refundCount;
        metrics.returnRate = total == 0 ? BigDecimal.ZERO
                : new BigDecimal(metrics.refundCount)
                .multiply(new BigDecimal("100"))
                .divide(new BigDecimal(total), 2, RoundingMode.HALF_UP);

        Map<String, Object> productRow = productReviewMapper.statByMerchant(merchantId, since);
        Map<String, Object> merchantRow = merchantReviewMapper.statByMerchant(merchantId, since);
        int productCount = toInt(productRow == null ? null : productRow.get("cnt"));
        int merchantCount = toInt(merchantRow == null ? null : merchantRow.get("cnt"));
        BigDecimal stars = toDecimal(productRow == null ? null : productRow.get("total"))
                .add(toDecimal(merchantRow == null ? null : merchantRow.get("total")));
        metrics.reviewCount = productCount + merchantCount;
        metrics.satisfaction = metrics.reviewCount == 0 ? null
                : stars.divide(new BigDecimal(metrics.reviewCount), 2, RoundingMode.HALF_UP);
        return metrics;
    }

    private int determineEligible(List<MerchantLevel> levels, Metrics metrics) {
        int eligible = 1;
        BigDecimal satisfaction = metrics.satisfaction == null ? BigDecimal.ZERO : metrics.satisfaction;
        for (MerchantLevel level : levels) {
            if (level.getLevel() == null || level.getLevel() <= 1) {
                continue;
            }
            boolean match = metrics.gmv.compareTo(level.getMinGmv()) >= 0
                    && satisfaction.compareTo(level.getMinSatisfaction()) >= 0
                    && metrics.orderCount >= level.getMinOrders()
                    && metrics.returnRate.compareTo(level.getMaxReturnRate()) <= 0;
            if (match) {
                eligible = Math.max(eligible, level.getLevel());
            }
        }
        return eligible;
    }

    private MerchantLevelEval latestPendingEval(Long merchantId) {
        List<MerchantLevelEval> list = merchantLevelEvalMapper.selectList(
                new LambdaQueryWrapper<MerchantLevelEval>()
                        .eq(MerchantLevelEval::getMerchantId, merchantId)
                        .eq(MerchantLevelEval::getStatus, 0)
                        .orderByDesc(MerchantLevelEval::getEvalTime)
                        .orderByDesc(MerchantLevelEval::getId)
                        .last("LIMIT 1"));
        return list.isEmpty() ? null : list.get(0);
    }

    private BigDecimal feeRateOf(List<MerchantLevel> levels, Integer level) {
        if (level == null) {
            return BigDecimal.ZERO;
        }
        return levels.stream().filter(l -> Objects.equals(l.getLevel(), level))
                .map(MerchantLevel::getFeeRate).findFirst().orElse(BigDecimal.ZERO);
    }

    private CommissionConfig defaultConfig() {
        CommissionConfig config = new CommissionConfig();
        config.setId(1);
        config.setWindowDays(90);
        config.setMinOrders(5);
        config.setMinReviews(3);
        config.setAutoApply(0);
        config.setMaxStep(1);
        config.setDowngradeProtectDays(60);
        config.setDowngradeConfirmTimes(2);
        return config;
    }

    private static BigDecimal maxZero(BigDecimal value) {
        return value.compareTo(BigDecimal.ZERO) < 0 ? BigDecimal.ZERO : value;
    }

    private static BigDecimal toDecimal(Object value) {
        return value == null ? BigDecimal.ZERO : new BigDecimal(value.toString());
    }

    private static int toInt(Object value) {
        return value == null ? 0 : Integer.parseInt(value.toString());
    }

    /** 指标快照 */
    private static class Metrics {
        BigDecimal gmv = BigDecimal.ZERO;
        int orderCount;
        int refundCount;
        BigDecimal returnRate = BigDecimal.ZERO;
        int reviewCount;
        BigDecimal satisfaction;
    }
}
