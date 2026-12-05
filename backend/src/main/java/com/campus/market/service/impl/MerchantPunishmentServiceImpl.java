package com.campus.market.service.impl;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.campus.market.common.BusinessException;
import com.campus.market.common.ResultCode;
import com.campus.market.dto.MerchantPunishmentStatusVO;
import com.campus.market.dto.PunishDTO;
import com.campus.market.entity.Admin;
import com.campus.market.entity.Merchant;
import com.campus.market.entity.MerchantPunishment;
import com.campus.market.entity.Product;
import com.campus.market.mapper.AdminMapper;
import com.campus.market.mapper.MerchantMapper;
import com.campus.market.mapper.MerchantPunishmentMapper;
import com.campus.market.mapper.ProductMapper;
import com.campus.market.service.MerchantPunishmentService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 商家处罚服务实现
 * 1. 处罚/解除均在事务内先对 merchant 行加锁（SELECT ... FOR UPDATE），
 *    并发下不会重复叠加封禁天数、也不会重复下架商品。
 * 2. 限时封禁不复用 status=3，商家仍可登录，仅在发布商品时校验；
 *    到期采用读取时判断，不引入定时任务。
 * 3. 关店只下架 status=2 的商品，解除后保持下架，由商家手动重新上架。
 */
@Slf4j
@Service
public class MerchantPunishmentServiceImpl implements MerchantPunishmentService {

    private static final int TYPE_BAN = 1;
    private static final int TYPE_CLOSE = 2;

    private static final int STATUS_ACTIVE = 1;
    private static final int STATUS_REVOKED = 0;
    private static final int STATUS_EXPIRED = 2;

    /** 商品已发布 / 已下架 */
    private static final int PRODUCT_PUBLISHED = 2;
    private static final int PRODUCT_OFF_SHELF = 5;

    @Resource
    private MerchantMapper merchantMapper;

    @Resource
    private MerchantPunishmentMapper punishmentMapper;

    @Resource
    private ProductMapper productMapper;

    @Resource
    private AdminMapper adminMapper;

    /**执⾏处罚，⾏锁防叠加**/
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long punish(Long merchantId, PunishDTO dto, Long operatorId) {
        Merchant merchant = lockMerchant(merchantId);
        requireApproved(merchant);

        LocalDateTime now = LocalDateTime.now();
        expireLazy(merchantId, now);

        int type = dto.getType();
        MerchantPunishment record = new MerchantPunishment();
        record.setMerchantId(merchantId);
        record.setType(type);
        record.setReason(dto.getReason());
        record.setStartTime(now);
        record.setStatus(STATUS_ACTIVE);
        record.setOperatorId(operatorId);
        record.setOperatorName(operatorName(operatorId));

        if (type == TYPE_BAN) {
            Integer days = dto.getDays();
            if (days == null || days < 1 || days > 365) {
                throw new BusinessException("封禁天数需在1-365天之间");
            }
            // 封禁期内再次处罚：在原截止时间上顺延，而不是从当前时间重新计算
            LocalDateTime base = merchant.getBanUntil() != null && merchant.getBanUntil().isAfter(now)
                    ? merchant.getBanUntil() : now;
            LocalDateTime end = base.plusDays(days);
            merchantMapper.update(null, new LambdaUpdateWrapper<Merchant>()
                    .set(Merchant::getBanUntil, end)
                    .eq(Merchant::getId, merchantId));
            record.setEndTime(end);
        } else if (type == TYPE_CLOSE) {
            if (Integer.valueOf(1).equals(merchant.getShopClosed())) {
                throw new BusinessException("店铺已处于关店状态，请勿重复处罚");
            }
            merchantMapper.update(null, new LambdaUpdateWrapper<Merchant>()
                    .set(Merchant::getShopClosed, 1)
                    .eq(Merchant::getId, merchantId));
            // 关店只下架已发布商品，待审核商品在审核通过时再按关店状态落为下架
            int offCount = productMapper.update(null, new LambdaUpdateWrapper<Product>()
                    .set(Product::getStatus, PRODUCT_OFF_SHELF)
                    .eq(Product::getMerchantId, merchantId)
                    .eq(Product::getStatus, PRODUCT_PUBLISHED));
            log.info("店铺 [{}] 关店，下架已发布商品 {} 件", merchantId, offCount);
        } else {
            throw new BusinessException("处罚类型错误");
        }

        punishmentMapper.insert(record);
        log.info("管理员 [{}] 对商家 [{}] 执行处罚 type={}，记录ID {}", operatorId, merchantId, type, record.getId());
        return record.getId();
    }

    /**提前解除某类处罚**/
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void revoke(Long merchantId, Integer type, Long operatorId) {
        Merchant merchant = lockMerchant(merchantId);
        LocalDateTime now = LocalDateTime.now();
        expireLazy(merchantId, now);

        if (type != null && type == TYPE_BAN) {
            if (merchant.getBanUntil() == null || !merchant.getBanUntil().isAfter(now)) {
                throw new BusinessException("当前没有生效中的封禁");
            }
            merchantMapper.update(null, new LambdaUpdateWrapper<Merchant>()
                    .set(Merchant::getBanUntil, null)
                    .eq(Merchant::getId, merchantId));
        } else if (type != null && type == TYPE_CLOSE) {
            if (!Integer.valueOf(1).equals(merchant.getShopClosed())) {
                throw new BusinessException("店铺当前未被关停");
            }
            // 解除关店只恢复店铺可见性，商品保持已下架，由商家手动重新上架
            merchantMapper.update(null, new LambdaUpdateWrapper<Merchant>()
                    .set(Merchant::getShopClosed, 0)
                    .eq(Merchant::getId, merchantId));
        } else {
            throw new BusinessException("处罚类型错误");
        }

        punishmentMapper.update(null, new LambdaUpdateWrapper<MerchantPunishment>()
                .set(MerchantPunishment::getStatus, STATUS_REVOKED)
                .set(MerchantPunishment::getEndTime, now)
                .eq(MerchantPunishment::getMerchantId, merchantId)
                .eq(MerchantPunishment::getType, type)
                .eq(MerchantPunishment::getStatus, STATUS_ACTIVE));
        log.info("管理员 [{}] 解除商家 [{}] 处罚 type={}", operatorId, merchantId, type);
    }

    /**处罚记录（⽣效/已解除/已到期）**/
    @Override
    public List<MerchantPunishment> list(Long merchantId) {
        Merchant merchant = merchantMapper.selectById(merchantId);
        if (merchant == null || Integer.valueOf(1).equals(merchant.getDeleted())) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        expireLazy(merchantId, LocalDateTime.now());
        return punishmentMapper.selectList(new LambdaQueryWrapper<MerchantPunishment>()
                .eq(MerchantPunishment::getMerchantId, merchantId)
                .orderByDesc(MerchantPunishment::getId));
    }

    /**当前处罚状态，读取时懒判断是否到期**/
    @Override
    public MerchantPunishmentStatusVO status(Long merchantId) {
        Merchant merchant = merchantMapper.selectById(merchantId);
        if (merchant == null || Integer.valueOf(1).equals(merchant.getDeleted())) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        expireLazy(merchantId, LocalDateTime.now());
        // 重新读取，拿到到期清理后的 ban_until
        merchant = merchantMapper.selectById(merchantId);

        MerchantPunishmentStatusVO vo = new MerchantPunishmentStatusVO();
        boolean banned = merchant.getBanUntil() != null && merchant.getBanUntil().isAfter(LocalDateTime.now());
        vo.setBanned(banned);
        vo.setBanUntil(merchant.getBanUntil());
        if (banned) {
            MerchantPunishment ban = latestActive(merchantId, TYPE_BAN);
            vo.setBanReason(ban == null ? null : ban.getReason());
        }
        boolean closed = Integer.valueOf(1).equals(merchant.getShopClosed());
        vo.setShopClosed(closed);
        if (closed) {
            MerchantPunishment close = latestActive(merchantId, TYPE_CLOSE);
            vo.setCloseReason(close == null ? null : close.getReason());
        }
        return vo;
    }

    /** 行锁查询商家 */
    private Merchant lockMerchant(Long merchantId) {
        Merchant merchant = merchantMapper.selectByIdForUpdate(merchantId);
        if (merchant == null || Integer.valueOf(1).equals(merchant.getDeleted())) {
            throw new BusinessException("商家不存在");
        }
        return merchant;
    }

    /** 仅审核通过的商家可处罚 */
    private void requireApproved(Merchant merchant) {
        if (merchant.getStatus() == null || merchant.getStatus() != 1) {
            throw new BusinessException("仅审核通过的商家可执行处罚");
        }
    }

    /** 读取时懒清理：到期的封禁记录置为已到期，并清空商家 ban_until */
    private void expireLazy(Long merchantId, LocalDateTime now) {
        punishmentMapper.update(null, new LambdaUpdateWrapper<MerchantPunishment>()
                .set(MerchantPunishment::getStatus, STATUS_EXPIRED)
                .eq(MerchantPunishment::getMerchantId, merchantId)
                .eq(MerchantPunishment::getType, TYPE_BAN)
                .eq(MerchantPunishment::getStatus, STATUS_ACTIVE)
                .le(MerchantPunishment::getEndTime, now));
        merchantMapper.update(null, new LambdaUpdateWrapper<Merchant>()
                .set(Merchant::getBanUntil, null)
                .eq(Merchant::getId, merchantId)
                .isNotNull(Merchant::getBanUntil)
                .le(Merchant::getBanUntil, now));
    }

    private MerchantPunishment latestActive(Long merchantId, int type) {
        return punishmentMapper.selectOne(new LambdaQueryWrapper<MerchantPunishment>()
                .eq(MerchantPunishment::getMerchantId, merchantId)
                .eq(MerchantPunishment::getType, type)
                .eq(MerchantPunishment::getStatus, STATUS_ACTIVE)
                .orderByDesc(MerchantPunishment::getId)
                .last("LIMIT 1"));
    }

    /** 管理员名称，用于处罚记录展示 */
    private String operatorName(Long operatorId) {
        if (operatorId == null) {
            return "管理员";
        }
        Admin admin = adminMapper.selectById(operatorId);
        if (admin != null && StrUtil.isNotBlank(admin.getName())) {
            return admin.getName();
        }
        return "管理员A" + operatorId;
    }
}
