package com.campus.market.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.campus.market.common.BusinessException;
import com.campus.market.common.Result;
import com.campus.market.common.ResultCode;
import com.campus.market.dto.AppointmentDTO;
import com.campus.market.dto.BuyerReviewGroupVO;
import com.campus.market.dto.BuyerReviewPendingVO;
import com.campus.market.dto.BuyerReviewStatsVO;
import com.campus.market.dto.MerchantDashboardVO;
import com.campus.market.dto.MerchantOrderVO;
import com.campus.market.dto.MerchantPunishmentStatusVO;
import com.campus.market.dto.ShipDTO;
import com.campus.market.entity.Product;
import com.campus.market.entity.ReturnRequest;
import com.campus.market.service.MerchantPunishmentService;
import com.campus.market.service.OrderAppointmentService;
import com.campus.market.service.OrderService;
import com.campus.market.service.ProductService;
import com.campus.market.service.ReviewService;
import com.campus.market.service.ShopService;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.validation.Valid;

/**
 * 商家后台接口
 * 查看自己店铺的商品、订单、退货申请（均需商家登录）
 */
@RestController
@RequestMapping("/api/merchant")
public class MerchantController {

    @Resource
    private ProductService productService;

    @Resource
    private OrderService orderService;

    @Resource
    private ShopService shopService;

    @Resource
    private ReviewService reviewService;

    @Resource
    private MerchantPunishmentService punishmentService;

    @Resource
    private OrderAppointmentService orderAppointmentService;

    /**
     * 商家当前处罚状态：封禁截止时间、店铺是否暂停营业（商家端顶部提示用）
     */
    @GetMapping("/punishment-status")
    public Result<MerchantPunishmentStatusVO> punishmentStatus(@RequestAttribute("userId") Long merchantId,
                                                               @RequestAttribute("role") String role) {
        checkRole(role, "merchant");
        return Result.success(punishmentService.status(merchantId));
    }

    /**
     * 买家评价统计：待评购买、待评退货、已评条数、平均星级
     */
    @GetMapping("/buyer-reviews/stats")
    public Result<BuyerReviewStatsVO> buyerReviewStats(@RequestAttribute("userId") Long merchantId,
                                                       @RequestAttribute("role") String role) {
        checkRole(role, "merchant");
        return Result.success(reviewService.buyerReviewStats(merchantId));
    }

    /**
     * 待评价买家：已完成的购买明细 + 已退款的退货明细
     */
    @GetMapping("/buyer-reviews/pending")
    public Result<IPage<BuyerReviewPendingVO>> pendingBuyerReviews(@RequestAttribute("userId") Long merchantId,
                                                                    @RequestAttribute("role") String role,
                                                                    @RequestParam(required = false) Integer type,
                                                                    @RequestParam(defaultValue = "1") Integer page,
                                                                    @RequestParam(defaultValue = "10") Integer size) {
        checkRole(role, "merchant");
        return Result.success(reviewService.listPendingBuyerReviews(merchantId, type, page, size));
    }

    /**
     * 已评价买家：按订单或按买家分组
     */
    @GetMapping("/buyer-reviews")
    public Result<IPage<BuyerReviewGroupVO>> buyerReviewGroups(@RequestAttribute("userId") Long merchantId,
                                                               @RequestAttribute("role") String role,
                                                               @RequestParam(defaultValue = "order") String groupBy,
                                                               @RequestParam(required = false) Integer type,
                                                               @RequestParam(required = false) String keyword,
                                                               @RequestParam(defaultValue = "1") Integer page,
                                                               @RequestParam(defaultValue = "10") Integer size) {
        checkRole(role, "merchant");
        return Result.success(reviewService.listMerchantBuyerReviewGroups(merchantId, groupBy, type, keyword, page, size));
    }

    /**
     * 商家店铺工作台：店铺指标 + 商品库存/销量/评价 + 最近两类评价
     */
    @GetMapping("/dashboard")
    public Result<MerchantDashboardVO> dashboard(@RequestAttribute("userId") Long merchantId,
                                                 @RequestAttribute("role") String role) {
        checkRole(role, "merchant");
        return Result.success(shopService.merchantDashboard(merchantId));
    }

    /**
     * 商家查看自己店铺的商品列表（分页）
     */
    @GetMapping("/products")
    public Result<IPage<Product>> products(@RequestAttribute("userId") Long merchantId,
                                           @RequestAttribute("role") String role,
                                           @RequestParam(defaultValue = "1") Integer page,
                                           @RequestParam(defaultValue = "10") Integer size) {
        checkRole(role, "merchant");
        return Result.success(productService.listMerchantProducts(merchantId, page, size));
    }

    /**
     * 商家查看自己店铺的订单明细（分页）
     * 返回明细 + 订单主表 + 买家信息
     */
    @GetMapping("/orders")
    public Result<IPage<MerchantOrderVO>> orders(@RequestAttribute("userId") Long merchantId,
                                                 @RequestAttribute("role") String role,
                                                 @RequestParam(defaultValue = "1") Integer page,
                                                 @RequestParam(defaultValue = "10") Integer size) {
        checkRole(role, "merchant");
        return Result.success(orderService.listMerchantOrders(merchantId, page, size));
    }

    /**
     * 商家发货：一次性把本店在该订单下的全部待发货明细置为待收货
     */
    @PutMapping("/orders/{orderId}/ship")
    public Result<Void> ship(@RequestAttribute("userId") Long merchantId,
                             @RequestAttribute("role") String role,
                             @PathVariable("orderId") Long orderId,
                             @RequestBody(required = false) ShipDTO dto) {
        checkRole(role, "merchant");
        orderService.ship(merchantId, orderId, dto == null ? null : dto.getRemark());
        return Result.success("已发货", null);
    }

    /**
     * 商家发起/改约交易约定（可主动发起，一店一约）
     */
    @PostMapping("/orders/{orderId}/appointments")
    public Result<Void> saveAppointment(@RequestAttribute("userId") Long merchantId,
                                        @RequestAttribute("role") String role,
                                        @PathVariable("orderId") Long orderId,
                                        @Valid @RequestBody AppointmentDTO dto) {
        checkRole(role, "merchant");
        orderAppointmentService.saveByMerchant(merchantId, orderId, dto);
        return Result.success("约定已提交", null);
    }

    /**
     * 商家确认买家发起/改约的约定
     */
    @PutMapping("/appointments/{appointmentId}/confirm")
    public Result<Void> confirmAppointment(@RequestAttribute("userId") Long merchantId,
                                           @RequestAttribute("role") String role,
                                           @PathVariable("appointmentId") Long appointmentId) {
        checkRole(role, "merchant");
        orderAppointmentService.confirmByMerchant(merchantId, appointmentId);
        return Result.success("已确认约定", null);
    }

    /**
     * 商家拒绝买家约定
     */
    @PutMapping("/appointments/{appointmentId}/reject")
    public Result<Void> rejectAppointment(@RequestAttribute("userId") Long merchantId,
                                          @RequestAttribute("role") String role,
                                          @PathVariable("appointmentId") Long appointmentId,
                                          @RequestParam(required = false) String reason) {
        checkRole(role, "merchant");
        orderAppointmentService.rejectByMerchant(merchantId, appointmentId, reason);
        return Result.success("已拒绝约定", null);
    }

    /**
     * 商家查看退货申请列表（分页）
     */
    @GetMapping("/returns")
    public Result<IPage<ReturnRequest>> returns(@RequestAttribute("userId") Long merchantId,
                                                @RequestAttribute("role") String role,
                                                @RequestParam(defaultValue = "1") Integer page,
                                                @RequestParam(defaultValue = "10") Integer size) {
        checkRole(role, "merchant");
        return Result.success(orderService.listMerchantReturns(merchantId, page, size));
    }

    /** 角色校验：仅允许商家访问 */
    private void checkRole(String role, String expected) {
        if (!expected.equals(role)) {
            throw new BusinessException(ResultCode.FORBIDDEN);
        }
    }
}
