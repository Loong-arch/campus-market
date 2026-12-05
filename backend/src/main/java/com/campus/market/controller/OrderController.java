package com.campus.market.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.campus.market.common.BusinessException;
import com.campus.market.common.Result;
import com.campus.market.common.ResultCode;
import com.campus.market.dto.AppointmentDTO;
import com.campus.market.dto.OrderAppointmentVO;
import com.campus.market.dto.OrderCreateDTO;
import com.campus.market.dto.OrderVO;
import com.campus.market.entity.Order;
import com.campus.market.service.OrderAppointmentService;
import com.campus.market.service.OrderService;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.validation.Valid;
import java.util.List;

/**
 * 订单接口（买家）
 * 一键下单、订单列表、订单详情、确认收货
 */
@RestController
@RequestMapping("/api/orders")
public class OrderController {

    @Resource
    private OrderService orderService;

    @Resource
    private OrderAppointmentService orderAppointmentService;

    /**
     * 一键下单：购物车多个商品生成主订单+明细，扣钱包，货款入托管
     * body: { "usePoints": 100 }  usePoints 为积分数（100积分=1元），可省略
     */
    @PostMapping
    public Result<Long> place(@RequestAttribute("userId") Long userId,
                              @RequestAttribute("role") String role,
                              @Valid @RequestBody OrderCreateDTO dto) {
        checkRole(role, "user");
        return Result.success("下单成功", orderService.placeOrder(userId, dto.getUsePoints()));
    }

    /**
     * 我的订单列表（分页，可按状态筛选）
     */
    @GetMapping
    public Result<IPage<OrderVO>> list(@RequestAttribute("userId") Long userId,
                                     @RequestAttribute("role") String role,
                                     @RequestParam(required = false) Integer status,
                                     @RequestParam(defaultValue = "1") Integer page,
                                     @RequestParam(defaultValue = "10") Integer size) {
        checkRole(role, "user");
        return Result.success(orderService.listOrders(userId, status, page, size));
    }

    /**
     * 订单详情（含明细列表）
     */
    @GetMapping("/{id}")
    public Result<OrderVO> detail(@RequestAttribute("userId") Long userId,
                                  @RequestAttribute("role") String role,
                                  @PathVariable("id") Long orderId) {
        checkRole(role, "user");
        return Result.success(orderService.orderDetail(userId, orderId));
    }

    /**
     * 确认收货：按商家等级结算手续费，托管金额转入商家钱包
     */
    @PutMapping("/{id}/confirm")
    public Result<Void> confirm(@RequestAttribute("userId") Long userId,
                                @RequestAttribute("role") String role,
                                @PathVariable("id") Long orderId) {
        checkRole(role, "user");
        // 先校验订单归属（非本人订单会抛异常），再确认收货
        orderService.orderDetail(userId, orderId);
        orderService.confirmReceipt(orderId);
        return Result.success("确认收货成功", null);
    }

    /**
     * 查看订单下各商家的交易约定
     */
    @GetMapping("/{id}/appointments")
    public Result<List<OrderAppointmentVO>> listAppointments(@RequestAttribute("userId") Long userId,
                                                             @RequestAttribute("role") String role,
                                                             @PathVariable("id") Long orderId) {
        checkRole(role, "user");
        return Result.success(orderAppointmentService.listByOrder(userId, orderId));
    }

    /**
     * 买家发起/改约（body.merchantId 指定商家，一店一约）
     */
    @PostMapping("/{id}/appointments")
    public Result<Void> saveAppointment(@RequestAttribute("userId") Long userId,
                                        @RequestAttribute("role") String role,
                                        @PathVariable("id") Long orderId,
                                        @Valid @RequestBody AppointmentDTO dto) {
        checkRole(role, "user");
        orderAppointmentService.saveByBuyer(userId, orderId, dto);
        return Result.success("约定已提交", null);
    }

    /**
     * 买家确认商家改约
     */
    @PutMapping("/appointments/{appointmentId}/confirm")
    public Result<Void> confirmAppointment(@RequestAttribute("userId") Long userId,
                                           @RequestAttribute("role") String role,
                                           @PathVariable("appointmentId") Long appointmentId) {
        checkRole(role, "user");
        orderAppointmentService.confirmByBuyer(userId, appointmentId);
        return Result.success("已确认约定", null);
    }

    /**
     * 买家拒绝商家改约
     */
    @PutMapping("/appointments/{appointmentId}/reject")
    public Result<Void> rejectAppointment(@RequestAttribute("userId") Long userId,
                                          @RequestAttribute("role") String role,
                                          @PathVariable("appointmentId") Long appointmentId,
                                          @RequestParam(required = false) String reason) {
        checkRole(role, "user");
        orderAppointmentService.rejectByBuyer(userId, appointmentId, reason);
        return Result.success("已拒绝约定", null);
    }

    /**
     * 买家取消约定
     */
    @PutMapping("/appointments/{appointmentId}/cancel")
    public Result<Void> cancelAppointment(@RequestAttribute("userId") Long userId,
                                          @RequestAttribute("role") String role,
                                          @PathVariable("appointmentId") Long appointmentId) {
        checkRole(role, "user");
        orderAppointmentService.cancelByBuyer(userId, appointmentId);
        return Result.success("已取消约定", null);
    }

    /** 角色校验：仅允许指定角色访问 */
    private void checkRole(String role, String expected) {
        if (!expected.equals(role)) {
            throw new BusinessException(ResultCode.FORBIDDEN);
        }
    }
}
