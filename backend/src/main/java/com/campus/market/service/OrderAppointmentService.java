package com.campus.market.service;

import com.campus.market.dto.AppointmentDTO;
import com.campus.market.dto.OrderAppointmentVO;

import java.util.List;
import java.util.Map;

/**
 * 订单交易约定服务
 * 一店一约：同一订单的同一商家只有一条约定记录，双方改约覆盖原记录并累计次数
 */
public interface OrderAppointmentService {

    /** 买家查看某订单下各商家的约定 */
    List<OrderAppointmentVO> listByOrder(Long userId, Long orderId);

    /** 买家发起/改约 */
    void saveByBuyer(Long userId, Long orderId, AppointmentDTO dto);

    /** 商家发起/改约（可主动发起） */
    void saveByMerchant(Long merchantId, Long orderId, AppointmentDTO dto);

    /** 买家确认商家改约 */
    void confirmByBuyer(Long userId, Long appointmentId);

    /** 买家拒绝商家改约 */
    void rejectByBuyer(Long userId, Long appointmentId, String reason);

    /** 买家取消约定 */
    void cancelByBuyer(Long userId, Long appointmentId);

    /** 商家确认买家约定 */
    void confirmByMerchant(Long merchantId, Long appointmentId);

    /** 商家拒绝买家约定 */
    void rejectByMerchant(Long merchantId, Long appointmentId, String reason);

    /** 批量查询买家端约定，key = orderId_merchantId */
    Map<String, OrderAppointmentVO> mapForBuyer(List<Long> orderIds);

    /** 批量查询商家端约定，key = orderId */
    Map<Long, OrderAppointmentVO> mapForMerchant(Long merchantId, List<Long> orderIds);

    /** 确认收货后关闭该订单下全部未完成约定 */
    void closeByOrder(Long orderId);

    /** 该订单每个有明细的商家是否都已确认约定 */
    boolean allConfirmed(Long orderId);

    /** 该订单是否存在任意约定记录（用于识别上线前的存量订单） */
    boolean hasAppointment(Long orderId);
}
