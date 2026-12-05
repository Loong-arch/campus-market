package com.campus.market.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campus.market.common.BusinessException;
import com.campus.market.common.ResultCode;
import com.campus.market.entity.PointsRecord;
import com.campus.market.entity.RechargeOrder;
import com.campus.market.entity.Wallet;
import com.campus.market.entity.WalletRecord;
import com.campus.market.mapper.PointsRecordMapper;
import com.campus.market.mapper.RechargeOrderMapper;
import com.campus.market.mapper.WalletMapper;
import com.campus.market.mapper.WalletRecordMapper;
import com.campus.market.service.WalletService;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 钱包服务实现
 * 所有余额/积分变动都通过原子 SQL + 流水记录完成，保证金额准确、可追溯
 */
@Service
public class WalletServiceImpl implements WalletService {

    /** 钱包账户类型：普通用户（1商家，2平台钱包见 WalletService 约定） */
    private static final int OWNER_TYPE_USER = 0;

    /** 流水类型：充值 */
    private static final int RECORD_TYPE_RECHARGE = 1;

    /** 单笔充值上限（元） */
    private static final BigDecimal MAX_RECHARGE_AMOUNT = new BigDecimal("5000.00");

    /** 单日累计充值上限（元） */
    private static final BigDecimal MAX_DAILY_RECHARGE_AMOUNT = new BigDecimal("20000.00");

    @Resource
    private WalletMapper walletMapper;

    @Resource
    private WalletRecordMapper walletRecordMapper;

    @Resource
    private PointsRecordMapper pointsRecordMapper;

    @Resource
    private RechargeOrderMapper rechargeOrderMapper;

    /**取钱包，不存在则⾃动创建（⾸次访问/审核通过时开⼾）**/
    @Override
    public Wallet getWallet(Integer ownerType, Long ownerId) {
        Wallet wallet = walletMapper.selectOne(new LambdaQueryWrapper<Wallet>()
                .eq(Wallet::getOwnerType, ownerType)
                .eq(Wallet::getOwnerId, ownerId));
        if (wallet == null) {
            // 首次使用自动开户
            wallet = new Wallet();
            wallet.setOwnerType(ownerType);
            wallet.setOwnerId(ownerId);
            wallet.setBalance(BigDecimal.ZERO);
            wallet.setPoints(0);
            try {
                walletMapper.insert(wallet);
            } catch (DuplicateKeyException e) {
                // 并发情况下已被其他线程创建，重新查询（唯一索引 uk_owner 兜底）
                wallet = walletMapper.selectOne(new LambdaQueryWrapper<Wallet>()
                        .eq(Wallet::getOwnerType, ownerType)
                        .eq(Wallet::getOwnerId, ownerId));
            }
        }
        return wallet;
    }

    /**扣余额，条件更新 WHERE balance >= ?，不⾜抛 2002**/
    @Override
    public void deductBalance(Integer ownerType, Long ownerId, BigDecimal amount,
                              Integer recordType, Long orderId, String remark) {
        // 确保钱包存在（不存在则开户，余额为0）
        getWallet(ownerType, ownerId);
        // 原子扣款：余额不足时影响行数为0
        int rows = walletMapper.deductBalance(ownerType, ownerId, amount);
        if (rows == 0) {
            throw new BusinessException(ResultCode.BALANCE_NOT_ENOUGH);
        }
        // 查询最新余额并记录扣款流水（金额记为负数）
        Wallet wallet = getWallet(ownerType, ownerId);
        WalletRecord record = new WalletRecord();
        record.setWalletId(wallet.getId());
        record.setType(recordType);
        record.setAmount(amount.negate());
        record.setBalanceAfter(wallet.getBalance());
        record.setOrderId(orderId);
        record.setRemark(remark);
        walletRecordMapper.insert(record);
    }

    /**加余额，同时写 wallet_record**/
    @Override
    public void addBalance(Integer ownerType, Long ownerId, BigDecimal amount,
                           Integer recordType, Long orderId, String remark) {
        // 确保钱包存在
        getWallet(ownerType, ownerId);
        walletMapper.addBalance(ownerType, ownerId, amount);
        Wallet wallet = getWallet(ownerType, ownerId);
        WalletRecord record = new WalletRecord();
        record.setWalletId(wallet.getId());
        record.setType(recordType);
        record.setAmount(amount);
        record.setBalanceAfter(wallet.getBalance());
        record.setOrderId(orderId);
        record.setRemark(remark);
        walletRecordMapper.insert(record);
    }

    /**积分加减 + points_record**/
    @Override
    public void deductPoints(Integer ownerType, Long ownerId, Integer points, Long orderId, String remark) {
        getWallet(ownerType, ownerId);
        // 原子扣积分：积分不足时影响行数为0
        int rows = walletMapper.deductPoints(ownerType, ownerId, points);
        if (rows == 0) {
            throw new BusinessException(ResultCode.ERROR.getCode(), "积分不足");
        }
        Wallet wallet = getWallet(ownerType, ownerId);
        PointsRecord record = new PointsRecord();
        record.setWalletId(wallet.getId());
        record.setType(2); // 2=抵扣
        record.setPoints(-points);
        record.setPointsAfter(wallet.getPoints());
        record.setOrderId(orderId);
        record.setRemark(remark);
        pointsRecordMapper.insert(record);
    }

    /**管理员充值**/
    @Override
    public void addPoints(Integer ownerType, Long ownerId, Integer points, Long orderId, String remark) {
        getWallet(ownerType, ownerId);
        walletMapper.addPoints(ownerType, ownerId, points);
        Wallet wallet = getWallet(ownerType, ownerId);
        PointsRecord record = new PointsRecord();
        record.setWalletId(wallet.getId());
        record.setType(1); // 1=获取
        record.setPoints(points);
        record.setPointsAfter(wallet.getPoints());
        record.setOrderId(orderId);
        record.setRemark(remark);
        pointsRecordMapper.insert(record);
    }

    @Override
    public void recharge(Long userId, BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("充值金额必须大于0");
        }
        // 管理员给普通用户充值，类型1=充值
        addBalance(0, userId, amount, 1, null, "管理员充值");
    }

    /**⽤⼾⾃助充值，requestNo 做幂等，服务端校验单笔/单⽇限额**/
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Wallet rechargeByUser(Long userId, BigDecimal amount, String requestNo) {
        // 金额兜底校验（Controller 注解已校验，这里保证 Service 被直接调用时同样安全）
        if (amount == null || amount.compareTo(new BigDecimal("0.01")) < 0
                || amount.compareTo(MAX_RECHARGE_AMOUNT) > 0) {
            throw new BusinessException("单笔充值金额需在 0.01 ~ 5000 元之间");
        }
        if (amount.stripTrailingZeros().scale() > 2) {
            throw new BusinessException("充值金额最多保留两位小数");
        }

        // 锁定该用户钱包行，使同一用户的幂等判断与单日限额判断串行执行
        getWallet(OWNER_TYPE_USER, userId);
        walletMapper.selectForUpdate(OWNER_TYPE_USER, userId);

        // 幂等：同一请求号已处理过，直接返回当前钱包，不再加钱
        RechargeOrder exists = rechargeOrderMapper.selectOne(new LambdaQueryWrapper<RechargeOrder>()
                .eq(RechargeOrder::getUserId, userId)
                .eq(RechargeOrder::getRequestNo, requestNo));
        if (exists != null) {
            return getWallet(OWNER_TYPE_USER, userId);
        }

        // 单日累计限额
        LocalDateTime todayStart = LocalDate.now().atStartOfDay();
        List<RechargeOrder> todayOrders = rechargeOrderMapper.selectList(new LambdaQueryWrapper<RechargeOrder>()
                .eq(RechargeOrder::getUserId, userId)
                .ge(RechargeOrder::getCreateTime, todayStart));
        BigDecimal todayAmount = todayOrders.stream()
                .map(RechargeOrder::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (todayAmount.add(amount).compareTo(MAX_DAILY_RECHARGE_AMOUNT) > 0) {
            throw new BusinessException("单日累计充值不能超过 20000 元");
        }

        // 先落充值单，(user_id, request_no) 唯一索引兜底并发重复提交
        RechargeOrder rechargeOrder = new RechargeOrder();
        rechargeOrder.setRequestNo(requestNo);
        rechargeOrder.setUserId(userId);
        rechargeOrder.setAmount(amount);
        try {
            rechargeOrderMapper.insert(rechargeOrder);
        } catch (DuplicateKeyException e) {
            // 并发请求已用同一请求号充值成功，本次不再加钱
            return getWallet(OWNER_TYPE_USER, userId);
        }

        // 加余额并记录充值流水（type=1，金额为正，备注带幂等号便于对账）
        addBalance(OWNER_TYPE_USER, userId, amount, RECORD_TYPE_RECHARGE, null,
                "用户充值(模拟支付)#" + requestNo.substring(0, 8));
        return getWallet(OWNER_TYPE_USER, userId);
    }

    /**流⽔查询**/

    @Override
    public List<WalletRecord> listWalletRecords(Integer ownerType, Long ownerId) {
        Wallet wallet = getWallet(ownerType, ownerId);
        return walletRecordMapper.selectList(new LambdaQueryWrapper<WalletRecord>()
                .eq(WalletRecord::getWalletId, wallet.getId())
                .orderByDesc(WalletRecord::getCreateTime));
    }

    @Override
    public List<PointsRecord> listPointsRecords(Integer ownerType, Long ownerId) {
        Wallet wallet = getWallet(ownerType, ownerId);
        return pointsRecordMapper.selectList(new LambdaQueryWrapper<PointsRecord>()
                .eq(PointsRecord::getWalletId, wallet.getId())
                .orderByDesc(PointsRecord::getCreateTime));
    }
}
