package com.campus.market.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.campus.market.common.BusinessException;
import com.campus.market.common.Result;
import com.campus.market.common.ResultCode;
import com.campus.market.dto.*;
import com.campus.market.entity.Merchant;
import com.campus.market.entity.Product;
import com.campus.market.entity.WalletRecord;
import com.campus.market.service.AdminUserService;
import com.campus.market.service.AuthService;
import com.campus.market.service.CommissionService;
import com.campus.market.service.ProductService;
import com.campus.market.service.WalletService;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.validation.Valid;
import java.util.List;
import java.util.Map;

/**
 * 管理员接口
 * 审核用户/商家/商品、给用户钱包充值、用户列表、封禁用户、商家列表、调整商家等级、商品列表
 * 全部需要管理员 token
 */
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    @Resource
    private AuthService authService;

    @Resource
    private ProductService productService;

    @Resource
    private WalletService walletService;

    @Resource
    private CommissionService commissionService;

    @Resource
    private AdminUserService adminUserService;

    /**
     * 审核普通用户
     */
    @PostMapping("/user/audit/{id}")
    public Result<Void> auditUser(@RequestAttribute("role") String role,
                                  @PathVariable("id") Long userId,
                                  @Valid @RequestBody AuditDTO dto) {
        checkAdmin(role);
        authService.auditUser(userId, dto.getPass(), dto.getRemark());
        return Result.success(dto.getPass() ? "审核通过" : "已驳回", null);
    }

    /**
     * 审核商家
     */
    @PostMapping("/merchant/audit/{id}")
    public Result<Void> auditMerchant(@RequestAttribute("role") String role,
                                      @PathVariable("id") Long merchantId,
                                      @Valid @RequestBody AuditDTO dto) {
        checkAdmin(role);
        authService.auditMerchant(merchantId, dto.getPass(), dto.getRemark());
        return Result.success(dto.getPass() ? "审核通过" : "已驳回", null);
    }

    /**
     * 审核商品
     */
    @PostMapping("/product/audit/{id}")
    public Result<Void> auditProduct(@RequestAttribute("role") String role,
                                     @PathVariable("id") Long productId,
                                     @Valid @RequestBody AuditDTO dto) {
        checkAdmin(role);
        productService.auditProduct(productId, dto.getPass(), dto.getRemark());
        return Result.success(dto.getPass() ? "审核通过" : "已驳回", null);
    }

    /**
     * 给用户钱包充值
     * body: { "userId": 1, "amount": 100.00 }
     */
    @PostMapping("/wallet/recharge")
    public Result<Void> recharge(@RequestAttribute("role") String role,
                                 @Valid @RequestBody RechargeDTO dto) {
        checkAdmin(role);
        walletService.recharge(dto.getUserId(), dto.getAmount());
        return Result.success("充值成功", null);
    }

    /**
     * 用户列表（分页，支持关键字与状态筛选）
     * status 可选：0待审核/1通过/2拒绝/3封禁，不传查全量
     * keyword 匹配账号/姓名/手机号；返回脱敏 VO，不含密码
     */
    @GetMapping("/users")
    public Result<IPage<UserAdminVO>> listUsers(@RequestAttribute("role") String role,
                                                @RequestParam(required = false) String keyword,
                                                @RequestParam(required = false) Integer status,
                                                @RequestParam(defaultValue = "1") Integer page,
                                                @RequestParam(defaultValue = "10") Integer size) {
        checkAdmin(role);
        return Result.success(adminUserService.pageUsers(keyword, status, page, size));
    }

    /**
     * 用户详情（手机号/银行卡脱敏，附钱包余额、积分、订单数、评价数、平台拉黑状态）
     */
    @GetMapping("/users/{id}")
    public Result<UserAdminVO> userDetail(@RequestAttribute("role") String role,
                                          @PathVariable("id") Long userId) {
        checkAdmin(role);
        return Result.success(adminUserService.detail(userId));
    }

    /**
     * 修改用户资料（仅姓名/手机号/邮箱/城市/性别）
     */
    @PutMapping("/users/{id}")
    public Result<Void> updateUser(@RequestAttribute("role") String role,
                                   @PathVariable("id") Long userId,
                                   @Valid @RequestBody UserUpdateDTO dto) {
        checkAdmin(role);
        adminUserService.updateProfile(userId, dto);
        return Result.success("资料已更新", null);
    }

    /**
     * 注销用户：逻辑删除 + 匿名化，保留历史订单与评价
     * reason 为注销原因（可选）
     */
    @DeleteMapping("/users/{id}")
    public Result<Void> deleteUser(@RequestAttribute("role") String role,
                                   @RequestAttribute("userId") Long operatorId,
                                   @PathVariable("id") Long userId,
                                   @RequestParam(required = false) String reason) {
        checkAdmin(role);
        adminUserService.deleteUser(userId, operatorId, reason);
        return Result.success("用户已注销", null);
    }

    /**
     * 商家列表（分页，可按状态筛选）
     */
    @GetMapping("/merchants")
    public Result<IPage<Merchant>> listMerchants(@RequestAttribute("role") String role,
                                                 @RequestParam(required = false) Integer status,
                                                 @RequestParam(defaultValue = "1") Integer page,
                                                 @RequestParam(defaultValue = "10") Integer size) {
        checkAdmin(role);
        return Result.success(authService.listMerchants(status, page, size));
    }

    /**
     * 商品列表（分页，可按状态筛选）
     */
    @GetMapping("/products")
    public Result<IPage<Product>> listProducts(@RequestAttribute("role") String role,
                                               @RequestParam(required = false) Integer status,
                                               @RequestParam(defaultValue = "1") Integer page,
                                               @RequestParam(defaultValue = "10") Integer size) {
        checkAdmin(role);
        return Result.success(productService.listAllProducts(status, page, size));
    }

    /**
     * 封禁/解封用户
     * body: { "banned": true }
     */
    @PutMapping("/user/{id}/ban")
    public Result<Void> banUser(@RequestAttribute("role") String role,
                                @PathVariable("id") Long userId,
                                @Valid @RequestBody BanDTO dto) {
        checkAdmin(role);
        authService.banUser(userId, dto.getBanned());
        return Result.success(dto.getBanned() ? "已封禁" : "已解封", null);
    }

    /**
     * 调整商家等级（1-5）
     * body: { "level": 3 }
     */
    @PutMapping("/merchant/{id}/level")
    public Result<Void> updateLevel(@RequestAttribute("role") String role,
                                    @PathVariable("id") Long merchantId,
                                    @Valid @RequestBody MerchantLevelDTO dto) {
        checkAdmin(role);
        authService.updateMerchantLevel(merchantId, dto.getLevel());
        return Result.success("等级调整成功", null);
    }

    /**
     * 平台手续费汇总：平台钱包余额、手续费总额、按商家、按时间
     */
    @GetMapping("/commission/summary")
    public Result<Map<String, Object>> commissionSummary(@RequestAttribute("role") String role) {
        checkAdmin(role);
        return Result.success(commissionService.adminSummary());
    }

    /**
     * 平台手续费流水明细（type=5，含整单退货冲正负数记录）
     */
    @GetMapping("/commission/records")
    public Result<List<WalletRecord>> commissionRecords(@RequestAttribute("role") String role) {
        checkAdmin(role);
        return Result.success(commissionService.platformFeeRecords());
    }

    /** 校验管理员角色 */
    private void checkAdmin(String role) {
        if (!"admin".equals(role)) {
            throw new BusinessException(ResultCode.FORBIDDEN);
        }
    }
}
