package com.campus.market.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.campus.market.common.BusinessException;
import com.campus.market.dto.AppointmentDTO;
import com.campus.market.dto.OrderAppointmentVO;
import com.campus.market.entity.Merchant;
import com.campus.market.entity.Order;
import com.campus.market.entity.OrderAppointment;
import com.campus.market.entity.OrderItem;
import com.campus.market.entity.User;
import com.campus.market.mapper.MerchantMapper;
import com.campus.market.mapper.OrderAppointmentMapper;
import com.campus.market.mapper.OrderItemMapper;
import com.campus.market.mapper.OrderMapper;
import com.campus.market.mapper.UserMapper;
import com.campus.market.service.OrderAppointmentService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 订单交易约定服务实现
 * 状态机与议价一致：单条记录 + 条件更新（WHERE status=期望值）防并发
 */
@Slf4j
@Service
public class OrderAppointmentServiceImpl implements OrderAppointmentService {

    /** 待商家确认 */
    private static final int STATUS_WAIT_MERCHANT = 0;
    /** 待买家确认（商家改约） */
    private static final int STATUS_WAIT_BUYER = 1;
    /** 已确认 */
    private static final int STATUS_CONFIRMED = 2;
    /** 已拒绝 */
    private static final int STATUS_REJECTED = 3;
    /** 已取消 */
    private static final int STATUS_CANCELED = 4;
    /** 已完成（确认收货后关闭） */
    private static final int STATUS_FINISHED = 5;

    /** 发起方：买家 */
    private static final int PROPOSER_BUYER = 1;
    /** 发起方：商家 */
    private static final int PROPOSER_MERCHANT = 2;

    /** 订单/明细待交易状态：订单待发货或待收货、明细待发货或待收货 */
    private static final int ORDER_STATUS_WAIT_SHIP = 1;
    private static final int STATUS_PENDING_RECEIVE = 2;
    private static final int ITEM_STATUS_WAIT_SHIP = 0;
    /** 约定时间上限：支付后7天（自动确认收货时点） */
    private static final int MAX_DAYS = 7;
    /** 改约总次数上限 */
    private static final int MAX_TOTAL_REVISE = 5;
    /** 单方改约次数上限 */
    private static final int MAX_SIDE_REVISE = 2;

    @Resource
    private OrderAppointmentMapper appointmentMapper;

    @Resource
    private OrderMapper orderMapper;

    @Resource
    private OrderItemMapper orderItemMapper;

    @Resource
    private MerchantMapper merchantMapper;

    @Resource
    private UserMapper userMapper;

    /** 买家查看某订单下各商家的交易约定 */
    @Override
    public List<OrderAppointmentVO> listByOrder(Long userId, Long orderId) {
        Order order = requireOrder(orderId);
        if (!order.getUserId().equals(userId)) {
            throw new BusinessException("无权查看该订单的约定");
        }
        List<OrderAppointment> list = appointmentMapper.selectList(
                new LambdaQueryWrapper<OrderAppointment>().eq(OrderAppointment::getOrderId, orderId));
        Map<Long, Merchant> merchantMap = loadMerchants(list);
        List<OrderAppointmentVO> result = new ArrayList<>();
        for (OrderAppointment appointment : list) {
            result.add(toVO(appointment, merchantMap.get(appointment.getMerchantId()), true));
        }
        return result;
    }

    /** 买家发起或改约：一店一约，改约次数受上限约束 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveByBuyer(Long userId, Long orderId, AppointmentDTO dto) {
        Order order = requireOrder(orderId);
        if (!order.getUserId().equals(userId)) {
            throw new BusinessException("无权操作该订单");
        }
        assertOrderTradable(order);
        if (dto.getMerchantId() == null) {
            throw new BusinessException("请选择约定商家");
        }
        assertMerchantItemTradable(orderId, dto.getMerchantId());
        LocalDateTime meetTime = validateMeetTime(order, dto);
        String meetPlace = requirePlace(dto);
        User buyer = userMapper.selectById(order.getUserId());
        String contactName = buyer == null || isBlank(buyer.getName())
                ? (buyer == null ? "买家" : buyer.getUsername()) : buyer.getName();
        String contactPhone = buyer == null ? "" : nullToEmpty(buyer.getPhone());

        OrderAppointment existing = findExisting(orderId, dto.getMerchantId());
        if (existing == null) {
            OrderAppointment appointment = new OrderAppointment();
            appointment.setOrderId(orderId);
            appointment.setMerchantId(dto.getMerchantId());
            appointment.setUserId(order.getUserId());
            appointment.setMeetTime(meetTime);
            appointment.setMeetPlace(meetPlace);
            appointment.setContactName(contactName);
            appointment.setContactPhone(contactPhone);
            appointment.setRemark(trimToNull(dto.getRemark()));
            appointment.setProposer(PROPOSER_BUYER);
            appointment.setStatus(STATUS_WAIT_MERCHANT);
            appointment.setRevisionCount(0);
            appointment.setBuyerReviseCount(0);
            appointment.setMerchantReviseCount(0);
            try {
                appointmentMapper.insert(appointment);
            } catch (DuplicateKeyException e) {
                throw new BusinessException("该商家已有约定，请刷新后重试");
            }
            log.info("买家 [{}] 对订单 [{}] 商家 [{}] 发起交易约定", userId, orderId, dto.getMerchantId());
        } else {
            assertNotFinished(existing);
            checkReviseLimit(existing, true);
            int rows = appointmentMapper.update(null, new LambdaUpdateWrapper<OrderAppointment>()
                    .eq(OrderAppointment::getId, existing.getId())
                    .eq(OrderAppointment::getStatus, existing.getStatus())
                    .set(OrderAppointment::getMeetTime, meetTime)
                    .set(OrderAppointment::getMeetPlace, meetPlace)
                    .set(OrderAppointment::getContactName, contactName)
                    .set(OrderAppointment::getContactPhone, contactPhone)
                    .set(OrderAppointment::getRemark, trimToNull(dto.getRemark()))
                    .set(OrderAppointment::getReply, null)
                    .set(OrderAppointment::getProposer, PROPOSER_BUYER)
                    .set(OrderAppointment::getStatus, STATUS_WAIT_MERCHANT)
                    .set(OrderAppointment::getConfirmedTime, null)
                    .set(OrderAppointment::getRevisionCount, nvl(existing.getRevisionCount()) + 1)
                    .set(OrderAppointment::getBuyerReviseCount, nvl(existing.getBuyerReviseCount()) + 1));
            if (rows == 0) {
                throw new BusinessException("该约定已处理，请刷新后重试");
            }
            log.info("买家 [{}] 对订单 [{}] 商家 [{}] 改约", userId, orderId, dto.getMerchantId());
        }
    }

    /** 商家发起或改约（支持商家主动发起） */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveByMerchant(Long merchantId, Long orderId, AppointmentDTO dto) {
        Order order = requireOrder(orderId);
        assertOrderTradable(order);
        assertMerchantItemTradable(orderId, merchantId);
        LocalDateTime meetTime = validateMeetTime(order, dto);
        String meetPlace = requirePlace(dto);
        User buyer = userMapper.selectById(order.getUserId());
        String contactName = buyer == null || isBlank(buyer.getName())
                ? (buyer == null ? "买家" : buyer.getUsername()) : buyer.getName();
        String contactPhone = buyer == null ? "" : nullToEmpty(buyer.getPhone());

        OrderAppointment existing = findExisting(orderId, merchantId);
        if (existing == null) {
            OrderAppointment appointment = new OrderAppointment();
            appointment.setOrderId(orderId);
            appointment.setMerchantId(merchantId);
            appointment.setUserId(order.getUserId());
            appointment.setMeetTime(meetTime);
            appointment.setMeetPlace(meetPlace);
            appointment.setContactName(contactName);
            appointment.setContactPhone(contactPhone);
            appointment.setRemark(trimToNull(dto.getRemark()));
            appointment.setProposer(PROPOSER_MERCHANT);
            appointment.setStatus(STATUS_WAIT_BUYER);
            appointment.setRevisionCount(0);
            appointment.setBuyerReviseCount(0);
            appointment.setMerchantReviseCount(0);
            try {
                appointmentMapper.insert(appointment);
            } catch (DuplicateKeyException e) {
                throw new BusinessException("该订单已有约定，请刷新后重试");
            }
            log.info("商家 [{}] 对订单 [{}] 主动发起交易约定", merchantId, orderId);
        } else {
            assertNotFinished(existing);
            checkReviseLimit(existing, false);
            int rows = appointmentMapper.update(null, new LambdaUpdateWrapper<OrderAppointment>()
                    .eq(OrderAppointment::getId, existing.getId())
                    .eq(OrderAppointment::getStatus, existing.getStatus())
                    .set(OrderAppointment::getMeetTime, meetTime)
                    .set(OrderAppointment::getMeetPlace, meetPlace)
                    .set(OrderAppointment::getContactName, contactName)
                    .set(OrderAppointment::getContactPhone, contactPhone)
                    .set(OrderAppointment::getRemark, trimToNull(dto.getRemark()))
                    .set(OrderAppointment::getReply, null)
                    .set(OrderAppointment::getProposer, PROPOSER_MERCHANT)
                    .set(OrderAppointment::getStatus, STATUS_WAIT_BUYER)
                    .set(OrderAppointment::getConfirmedTime, null)
                    .set(OrderAppointment::getRevisionCount, nvl(existing.getRevisionCount()) + 1)
                    .set(OrderAppointment::getMerchantReviseCount, nvl(existing.getMerchantReviseCount()) + 1));
            if (rows == 0) {
                throw new BusinessException("该约定已处理，请刷新后重试");
            }
            log.info("商家 [{}] 对订单 [{}] 改约", merchantId, orderId);
        }
    }

    /** 买家确认商家改约 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void confirmByBuyer(Long userId, Long appointmentId) {
        OrderAppointment appointment = requireAppointment(appointmentId);
        if (!appointment.getUserId().equals(userId)) {
            throw new BusinessException("无权操作该约定");
        }
        if (!Integer.valueOf(STATUS_WAIT_BUYER).equals(appointment.getStatus())) {
            throw new BusinessException("该约定已处理，请刷新后重试");
        }
        int rows = appointmentMapper.update(null, new LambdaUpdateWrapper<OrderAppointment>()
                .eq(OrderAppointment::getId, appointmentId)
                .eq(OrderAppointment::getStatus, STATUS_WAIT_BUYER)
                .set(OrderAppointment::getStatus, STATUS_CONFIRMED)
                .set(OrderAppointment::getConfirmedTime, LocalDateTime.now()));
        if (rows == 0) {
            throw new BusinessException("该约定已处理，请刷新后重试");
        }
    }

    /** 买家拒绝商家改约 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void rejectByBuyer(Long userId, Long appointmentId, String reason) {
        OrderAppointment appointment = requireAppointment(appointmentId);
        if (!appointment.getUserId().equals(userId)) {
            throw new BusinessException("无权操作该约定");
        }
        reject(appointment, STATUS_WAIT_BUYER, reason);
    }

    /** 买家取消约定（待确认或已确认均可取消） */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancelByBuyer(Long userId, Long appointmentId) {
        OrderAppointment appointment = requireAppointment(appointmentId);
        if (!appointment.getUserId().equals(userId)) {
            throw new BusinessException("无权操作该约定");
        }
        if (appointment.getStatus() != null && appointment.getStatus() == STATUS_FINISHED) {
            throw new BusinessException("约定已完成，无法取消");
        }
        int rows = appointmentMapper.update(null, new LambdaUpdateWrapper<OrderAppointment>()
                .eq(OrderAppointment::getId, appointmentId)
                .in(OrderAppointment::getStatus, STATUS_WAIT_MERCHANT, STATUS_WAIT_BUYER, STATUS_CONFIRMED)
                .set(OrderAppointment::getStatus, STATUS_CANCELED));
        if (rows == 0) {
            throw new BusinessException("该约定已处理，请刷新后重试");
        }
    }

    /** 商家确认买家发起的约定 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void confirmByMerchant(Long merchantId, Long appointmentId) {
        OrderAppointment appointment = requireAppointment(appointmentId);
        if (!appointment.getMerchantId().equals(merchantId)) {
            throw new BusinessException("无权操作该约定");
        }
        if (!Integer.valueOf(STATUS_WAIT_MERCHANT).equals(appointment.getStatus())) {
            throw new BusinessException("该约定已处理，请刷新后重试");
        }
        int rows = appointmentMapper.update(null, new LambdaUpdateWrapper<OrderAppointment>()
                .eq(OrderAppointment::getId, appointmentId)
                .eq(OrderAppointment::getStatus, STATUS_WAIT_MERCHANT)
                .set(OrderAppointment::getStatus, STATUS_CONFIRMED)
                .set(OrderAppointment::getConfirmedTime, LocalDateTime.now()));
        if (rows == 0) {
            throw new BusinessException("该约定已处理，请刷新后重试");
        }
    }

    /** 商家拒绝买家发起的约定 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void rejectByMerchant(Long merchantId, Long appointmentId, String reason) {
        OrderAppointment appointment = requireAppointment(appointmentId);
        if (!appointment.getMerchantId().equals(merchantId)) {
            throw new BusinessException("无权操作该约定");
        }
        reject(appointment, STATUS_WAIT_MERCHANT, reason);
    }

    /** 批量查询买家端约定，key 为 orderId_merchantId */
    @Override
    public Map<String, OrderAppointmentVO> mapForBuyer(List<Long> orderIds) {
        Map<String, OrderAppointmentVO> result = new HashMap<>();
        if (orderIds == null || orderIds.isEmpty()) {
            return result;
        }
        List<OrderAppointment> list = appointmentMapper.selectList(
                new LambdaQueryWrapper<OrderAppointment>().in(OrderAppointment::getOrderId, orderIds));
        Map<Long, Merchant> merchantMap = loadMerchants(list);
        for (OrderAppointment appointment : list) {
            result.put(key(appointment), toVO(appointment, merchantMap.get(appointment.getMerchantId()), true));
        }
        return result;
    }

    /** 批量查询商家端约定，key 为 orderId */
    @Override
    public Map<Long, OrderAppointmentVO> mapForMerchant(Long merchantId, List<Long> orderIds) {
        Map<Long, OrderAppointmentVO> result = new HashMap<>();
        if (orderIds == null || orderIds.isEmpty()) {
            return result;
        }
        List<OrderAppointment> list = appointmentMapper.selectList(new LambdaQueryWrapper<OrderAppointment>()
                .eq(OrderAppointment::getMerchantId, merchantId)
                .in(OrderAppointment::getOrderId, orderIds));
        for (OrderAppointment appointment : list) {
            result.put(appointment.getOrderId(), toVO(appointment, null, false));
        }
        return result;
    }

    /** 确认收货后关闭该订单下未完成的约定 */
    @Override
    public void closeByOrder(Long orderId) {
        appointmentMapper.update(null, new LambdaUpdateWrapper<OrderAppointment>()
                .eq(OrderAppointment::getOrderId, orderId)
                .in(OrderAppointment::getStatus, STATUS_WAIT_MERCHANT, STATUS_WAIT_BUYER, STATUS_CONFIRMED)
                .set(OrderAppointment::getStatus, STATUS_FINISHED));
    }

    /** 该订单每个有明细的商家是否都已确认约定 */
    @Override
    public boolean allConfirmed(Long orderId) {
        List<OrderItem> items = orderItemMapper.selectList(new LambdaQueryWrapper<OrderItem>()
                .eq(OrderItem::getOrderId, orderId));
        Set<Long> merchantIds = new LinkedHashSet<>();
        for (OrderItem item : items) {
            merchantIds.add(item.getMerchantId());
        }
        if (merchantIds.isEmpty()) {
            return false;
        }
        List<OrderAppointment> appointments = appointmentMapper.selectList(
                new LambdaQueryWrapper<OrderAppointment>().eq(OrderAppointment::getOrderId, orderId));
        Set<Long> confirmedMerchantIds = new LinkedHashSet<>();
        for (OrderAppointment appointment : appointments) {
            if (Integer.valueOf(STATUS_CONFIRMED).equals(appointment.getStatus())) {
                confirmedMerchantIds.add(appointment.getMerchantId());
            }
        }
        return confirmedMerchantIds.containsAll(merchantIds);
    }

    /** 该订单是否存在任意约定记录 */
    @Override
    public boolean hasAppointment(Long orderId) {
        Long count = appointmentMapper.selectCount(new LambdaQueryWrapper<OrderAppointment>()
                .eq(OrderAppointment::getOrderId, orderId));
        return count != null && count > 0;
    }

    /** 拒绝：状态由调用方指定，条件更新防并发 */
    private void reject(OrderAppointment appointment, int expectedStatus, String reason) {
        if (!Integer.valueOf(expectedStatus).equals(appointment.getStatus())) {
            throw new BusinessException("该约定已处理，请刷新后重试");
        }
        int rows = appointmentMapper.update(null, new LambdaUpdateWrapper<OrderAppointment>()
                .eq(OrderAppointment::getId, appointment.getId())
                .eq(OrderAppointment::getStatus, expectedStatus)
                .set(OrderAppointment::getStatus, STATUS_REJECTED)
                .set(OrderAppointment::getReply, truncate(reason, 255)));
        if (rows == 0) {
            throw new BusinessException("该约定已处理，请刷新后重试");
        }
    }

    /** 查询订单，不存在时抛业务异常 */
    private Order requireOrder(Long orderId) {
        Order order = orderMapper.selectById(orderId);
        if (order == null) {
            throw new BusinessException("订单不存在");
        }
        return order;
    }

    /** 查询约定，不存在时抛业务异常 */
    private OrderAppointment requireAppointment(Long appointmentId) {
        OrderAppointment appointment = appointmentMapper.selectById(appointmentId);
        if (appointment == null) {
            throw new BusinessException("约定不存在");
        }
        return appointment;
    }

    /** 校验订单处于待发货或待收货状态 */
    private void assertOrderTradable(Order order) {
        if (!Integer.valueOf(ORDER_STATUS_WAIT_SHIP).equals(order.getStatus())
                && !Integer.valueOf(STATUS_PENDING_RECEIVE).equals(order.getStatus())) {
            throw new BusinessException("订单当前状态不可约定交易");
        }
    }

    /** 校验该商家仍有待发货/待收货明细（未退款） */
    private void assertMerchantItemTradable(Long orderId, Long merchantId) {
        Long count = orderItemMapper.selectCount(new LambdaQueryWrapper<OrderItem>()
                .eq(OrderItem::getOrderId, orderId)
                .eq(OrderItem::getMerchantId, merchantId)
                .in(OrderItem::getStatus, ITEM_STATUS_WAIT_SHIP, STATUS_PENDING_RECEIVE));
        if (count == null || count == 0) {
            throw new BusinessException("该商家订单商品已退款或状态不可约定");
        }
    }

    /** 按订单+商家查询已有约定 */
    private OrderAppointment findExisting(Long orderId, Long merchantId) {
        return appointmentMapper.selectOne(new LambdaQueryWrapper<OrderAppointment>()
                .eq(OrderAppointment::getOrderId, orderId)
                .eq(OrderAppointment::getMerchantId, merchantId));
    }

    /** 校验约定未被确认收货关闭 */
    private void assertNotFinished(OrderAppointment appointment) {
        if (Integer.valueOf(STATUS_FINISHED).equals(appointment.getStatus())) {
            throw new BusinessException("订单已完成，无法再约定");
        }
    }

    /** 校验改约次数：双方各限2次、总5次 */
    private void checkReviseLimit(OrderAppointment appointment, boolean buyer) {
        if (nvl(appointment.getRevisionCount()) >= MAX_TOTAL_REVISE) {
            throw new BusinessException("双方改约次数已达上限（5次），请线下沟通");
        }
        if (buyer && nvl(appointment.getBuyerReviseCount()) >= MAX_SIDE_REVISE) {
            throw new BusinessException("你的改约次数已达上限（2次）");
        }
        if (!buyer && nvl(appointment.getMerchantReviseCount()) >= MAX_SIDE_REVISE) {
            throw new BusinessException("商家改约次数已达上限（2次）");
        }
    }

    /** 校验约定时间：晚于当前且不超过当前时间7天 */
    private LocalDateTime validateMeetTime(Order order, AppointmentDTO dto) {
        if (dto.getMeetTime() == null) {
            throw new BusinessException("请选择约定交易时间");
        }
        if (!dto.getMeetTime().isAfter(LocalDateTime.now())) {
            throw new BusinessException("约定时间必须晚于当前时间");
        }
        if (dto.getMeetTime().isAfter(LocalDateTime.now().plusDays(MAX_DAYS))) {
            throw new BusinessException("约定时间不能超过7天");
        }
        return dto.getMeetTime();
    }

    /** 校验并返回交易地点 */
    private String requirePlace(AppointmentDTO dto) {
        if (isBlank(dto.getMeetPlace())) {
            throw new BusinessException("请填写约定交易地点");
        }
        return dto.getMeetPlace().trim();
    }

    /** 批量加载约定涉及的商家信息 */
    private Map<Long, Merchant> loadMerchants(List<OrderAppointment> list) {
        Map<Long, Merchant> result = new HashMap<>();
        if (list == null || list.isEmpty()) {
            return result;
        }
        Set<Long> ids = new LinkedHashSet<>();
        for (OrderAppointment appointment : list) {
            ids.add(appointment.getMerchantId());
        }
        List<Merchant> merchants = merchantMapper.selectBatchIds(ids);
        for (Merchant merchant : merchants) {
            result.put(merchant.getId(), merchant);
        }
        return result;
    }

    /** 转换约定视图对象，按端控制商家电话展示 */
    private OrderAppointmentVO toVO(OrderAppointment appointment, Merchant merchant, boolean buyerSide) {
        OrderAppointmentVO vo = new OrderAppointmentVO();
        vo.setId(appointment.getId());
        vo.setOrderId(appointment.getOrderId());
        vo.setMerchantId(appointment.getMerchantId());
        vo.setMeetTime(appointment.getMeetTime());
        vo.setMeetPlace(appointment.getMeetPlace());
        vo.setContactName(appointment.getContactName());
        vo.setContactPhone(appointment.getContactPhone());
        vo.setRemark(appointment.getRemark());
        vo.setReply(appointment.getReply());
        vo.setProposer(appointment.getProposer());
        vo.setStatus(appointment.getStatus());
        vo.setRevisionCount(appointment.getRevisionCount());
        vo.setConfirmedTime(appointment.getConfirmedTime());
        vo.setCreateTime(appointment.getCreateTime());
        if (merchant != null) {
            vo.setMerchantShopName(merchant.getShopName());
            vo.setMerchantName(merchant.getName());
            boolean unavailable = !Integer.valueOf(1).equals(merchant.getStatus())
                    || Integer.valueOf(1).equals(merchant.getShopClosed());
            vo.setMerchantUnavailable(unavailable);
            // 商家联系电话仅在买家端且约定已确认后展示
            if (buyerSide && Integer.valueOf(STATUS_CONFIRMED).equals(appointment.getStatus())) {
                vo.setMerchantPhone(merchant.getPhone());
            }
        } else {
            vo.setMerchantUnavailable(true);
        }
        return vo;
    }

    /** 约定缓存 key：orderId_merchantId */
    private String key(OrderAppointment appointment) {
        return appointment.getOrderId() + "_" + appointment.getMerchantId();
    }

    /** 空值转 0 */
    private int nvl(Integer value) {
        return value == null ? 0 : value;
    }

    /** null 转空字符串 */
    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    /** 判断字符串是否为空 */
    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    /** 去首尾空格，空串转 null */
    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    /** 截断字符串到指定长度 */
    private String truncate(String value, int maxLength) {
        String trimmed = trimToNull(value);
        if (trimmed == null || trimmed.length() <= maxLength) {
            return trimmed;
        }
        return trimmed.substring(0, maxLength);
    }
}
