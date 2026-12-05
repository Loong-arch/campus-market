package com.campus.market.controller;

import com.campus.market.common.BusinessException;
import com.campus.market.common.Result;
import com.campus.market.common.ResultCode;
import com.campus.market.dto.WalletRechargeDTO;
import com.campus.market.entity.PointsRecord;
import com.campus.market.entity.Wallet;
import com.campus.market.entity.WalletRecord;
import com.campus.market.service.WalletService;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.validation.Valid;
import java.util.List;

/**
 * 钱包接口
 * 查询钱包余额、收支流水、积分记录
 * 普通用户与商家共用，通过登录角色区分账户类型
 */
@RestController
@RequestMapping("/api/wallet")
public class WalletController {

    @Resource
    private WalletService walletService;

    /**
     * 查询我的钱包（余额 + 积分）
     */
    @GetMapping
    public Result<Wallet> wallet(@RequestAttribute("userId") Long ownerId,
                                 @RequestAttribute("role") String role) {
        return Result.success(walletService.getWallet(ownerType(role), ownerId));
    }

    /**
     * 查询我的钱包收支流水（按时间倒序）
     */
    @GetMapping("/records")
    public Result<List<WalletRecord>> records(@RequestAttribute("userId") Long ownerId,
                                              @RequestAttribute("role") String role) {
        return Result.success(walletService.listWalletRecords(ownerType(role), ownerId));
    }

    /**
     * 查询我的积分记录（按时间倒序）
     */
    @GetMapping("/points")
    public Result<List<PointsRecord>> points(@RequestAttribute("userId") Long ownerId,
                                             @RequestAttribute("role") String role) {
        return Result.success(walletService.listPointsRecords(ownerType(role), ownerId));
    }

    /**
     * 用户自助充值（模拟支付）
     * 仅普通用户可用；同一 requestNo 重复提交只处理一次
     */
    @PostMapping("/recharge")
    public Result<Wallet> recharge(@RequestBody @Valid WalletRechargeDTO dto,
                                   @RequestAttribute("userId") Long userId,
                                   @RequestAttribute("role") String role) {
        if (!"user".equals(role)) {
            throw new BusinessException(ResultCode.FORBIDDEN);
        }
        return Result.success(walletService.rechargeByUser(userId, dto.getAmount(), dto.getRequestNo()));
    }

    /** 根据登录角色映射账户类型：商家=1，普通用户=0 */
    private int ownerType(String role) {
        return "merchant".equals(role) ? 1 : 0;
    }
}
