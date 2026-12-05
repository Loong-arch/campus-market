package com.campus.market.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.campus.market.common.BusinessException;
import com.campus.market.common.Result;
import com.campus.market.common.ResultCode;
import com.campus.market.dto.BargainCreateDTO;
import com.campus.market.dto.BargainVO;
import com.campus.market.service.BargainService;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.validation.Valid;

/**
 * 议价接口（买家）
 * 对可议价商品出价、查看我的议价、按成交价下单
 */
@RestController
@RequestMapping("/api/bargains")
public class BargainController {

    @Resource
    private BargainService bargainService;

    /**
     * 买家对商品出价
     * body: { "productId": 1, "offerPrice": 88.00, "buyerMessage": "能否便宜点" }
     */
    @PostMapping
    public Result<Long> create(@RequestAttribute("userId") Long userId,
                               @RequestAttribute("role") String role,
                               @Valid @RequestBody BargainCreateDTO dto) {
        checkRole(role, "user");
        return Result.success("出价成功，等待商家回应", bargainService.create(userId, dto));
    }

    /**
     * 我的议价列表（分页，可按状态筛选）
     * GET /api/bargains/mine?status=0&page=1&size=10
     */
    @GetMapping("/mine")
    public Result<IPage<BargainVO>> mine(@RequestAttribute("userId") Long userId,
                                         @RequestAttribute("role") String role,
                                         @RequestParam(value = "status", required = false) Integer status,
                                         @RequestParam(value = "page", defaultValue = "1") Integer page,
                                         @RequestParam(value = "size", defaultValue = "10") Integer size) {
        checkRole(role, "user");
        return Result.success(bargainService.listMine(userId, status, page, size));
    }

    /**
     * 按已接受的成交价下单（一次只买 1 件，复用订单扣款/托管/积分）
     * POST /api/bargains/{id}/order
     */
    @PostMapping("/{id}/order")
    public Result<Long> placeOrder(@RequestAttribute("userId") Long userId,
                                   @RequestAttribute("role") String role,
                                   @PathVariable("id") Long id) {
        checkRole(role, "user");
        return Result.success("下单成功", bargainService.placeOrder(userId, id));
    }

    /** 角色校验：仅允许指定角色访问 */
    private void checkRole(String role, String expected) {
        if (!expected.equals(role)) {
            throw new BusinessException(ResultCode.FORBIDDEN);
        }
    }
}
