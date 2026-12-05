<template>
  <el-card shadow="never">
    <template #header>订单管理</template>

    <el-empty v-if="orders.length === 0" description="暂无订单" />

    <div v-for="order in orders" :key="order.id" class="order-card">
      <!-- 订单头部：订单号 / 下单时间 / 订单状态 -->
      <div class="order-head">
        <span>订单号：{{ order.orderNo || '-' }}</span>
        <span>下单时间：{{ order.orderTime || '-' }}</span>
        <el-tag :type="orderStatusType(order.orderStatus)">{{ orderStatusText(order.orderStatus) }}</el-tag>
      </div>

      <!-- 商品：图片 + 名称 + 单价/数量/小计 -->
      <div class="order-body">
        <el-image v-if="order.productImage" :src="order.productImage" fit="cover" class="product-img">
          <template #error>
            <div class="img-placeholder">无图</div>
          </template>
        </el-image>
        <div v-else class="product-img img-placeholder">无图</div>

        <div class="product-info">
          <div class="product-name">{{ order.productName || '-' }}</div>
          <div class="product-meta">
            <span>单价：￥{{ formatAmount(order.price) }}</span>
            <span>数量：{{ order.quantity }}</span>
            <span>小计：￥{{ formatAmount(order.subtotal) }}</span>
          </div>
          <div class="product-meta">
            <el-tag size="small" :type="itemStatusType(order.status)">{{ itemStatusText(order.status) }}</el-tag>
            <span v-if="order.shipTime">
              发货：{{ formatMeetTime(order.shipTime) }}<template v-if="order.shipRemark">（{{ order.shipRemark }}）</template>
            </span>
            <el-button
              v-if="order.status === 0 && (order.orderStatus === 1 || order.orderStatus === 2)"
              type="primary"
              size="small"
              @click="handleShip(order)"
            >
              发货
            </el-button>
            <span v-if="order.confirmTime">确认收货：{{ order.confirmTime }}</span>
          </div>
          <!-- 交易约定：一店一约，商家可主动发起/改约 -->
          <div v-if="order.appointment" class="appointment">
            <el-tag size="small" :type="appointmentTagType(order.appointment)">
              {{ appointmentText(order.appointment) }}
            </el-tag>
            <span>时间：{{ formatMeetTime(order.appointment.meetTime) }}</span>
            <span>地点：{{ order.appointment.meetPlace }}</span>
            <span v-if="order.appointment.contactName">
              联系人：{{ order.appointment.contactName }}
            </span>
            <span v-if="order.appointment.contactPhone">电话：{{ order.appointment.contactPhone }}</span>
            <span v-if="order.appointment.remark" class="remark">买家留言：{{ order.appointment.remark }}</span>
            <span v-if="order.appointment.reply" class="reply">回应：{{ order.appointment.reply }}</span>
            <span class="revise">改约 {{ order.appointment.revisionCount || 0 }}/5</span>
            <div class="appointment-actions">
              <el-button
                v-if="order.appointment.status === 0"
                type="primary"
                size="small"
                @click="handleConfirmAppointment(order)"
              >
                确认约定
              </el-button>
              <el-button
                v-if="order.appointment.status === 0"
                size="small"
                @click="handleRejectAppointment(order)"
              >
                拒绝
              </el-button>
              <el-button
                v-if="canEditAppointment(order.appointment)"
                size="small"
                @click="openAppointment(order)"
              >
                改约
              </el-button>
              <el-button
                v-if="order.appointment.status === 3 || order.appointment.status === 4"
                type="primary"
                size="small"
                plain
                @click="openAppointment(order)"
              >
                重新发起
              </el-button>
              <el-button v-if="order.appointment.status === 5" size="small" disabled>已完成</el-button>
            </div>
          </div>
          <div
            v-else-if="(order.orderStatus === 1 || order.orderStatus === 2) && (order.status === 0 || order.status === 2)"
            class="appointment-actions"
          >
            <el-button type="primary" size="small" @click="openAppointment(order)">发起交易约定</el-button>
          </div>
        </div>
      </div>

      <!-- 底部：买家信息 + 金额 -->
      <div class="order-foot">
        <span class="buyer">
          买家：{{ order.buyerName || order.buyerUsername || '-' }}
          <template v-if="order.buyerPhone">（{{ order.buyerPhone }}）</template>
          <span class="buyer-id">用户ID（U）：{{ formatUserId(order.userId) }}</span>
          <span class="buyer-rate">好评率：{{ order.buyerGoodRate ?? '-' }}%</span>
          <el-tag v-if="order.status === 3 && order.buyerReviewed" size="small" type="info" effect="plain">已评买家</el-tag>
          <el-button
            v-else-if="order.status === 3"
            type="primary"
            size="small"
            @click="openReview(order, 1)"
          >评价买家</el-button>
          <el-tag v-if="order.status === 5 && order.returnReviewed" size="small" type="info" effect="plain">已评退货</el-tag>
          <el-button
            v-else-if="order.status === 5"
            type="warning"
            size="small"
            @click="openReview(order, 2)"
          >退货评价</el-button>
        </span>
        <span class="amount">
          <template v-if="Number(order.pointsDeduct) > 0">积分抵扣：￥{{ formatAmount(order.pointsDeduct) }}　</template>
          实付：￥{{ formatAmount(order.actualAmount) }}
        </span>
      </div>
    </div>

    <!-- 交易约定弹窗：商家发起/改约，时间不超过当前时间7天 -->
    <el-dialog v-model="appointmentVisible" :title="appointmentTitle" width="480px">
      <el-form label-width="90px">
        <el-form-item label="约定时间">
          <el-date-picker
            v-model="appointmentForm.meetTime"
            type="datetime"
            value-format="YYYY-MM-DDTHH:mm:ss"
            placeholder="选择交易时间"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="交易地点">
          <el-input v-model="appointmentForm.meetPlace" maxlength="200" placeholder="如：三食堂门口" />
        </el-form-item>
        <el-form-item label="留言">
          <el-input v-model="appointmentForm.remark" type="textarea" :rows="2" maxlength="255" placeholder="选填" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="appointmentVisible = false">取消</el-button>
        <el-button type="primary" :loading="savingAppointment" @click="submitAppointment">提交</el-button>
      </template>
    </el-dialog>

    <!-- 评价买家（购买/退货共用弹窗） -->
    <BuyerReviewDialog
      v-model="reviewVisible"
      :item="reviewItem"
      mode="create"
      @success="loadOrders"
    />
  </el-card>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '@/api/request'
import { formatUserId } from '@/utils/identity'
import { triggerBadgeRefresh } from '@/utils/refresh'
import { shipOrder } from '@/api/order'
import {
  saveMerchantAppointment,
  confirmMerchantAppointment,
  rejectMerchantAppointment
} from '@/api/appointment'
import BuyerReviewDialog from '@/components/BuyerReviewDialog.vue'

const orders = ref([])
const reviewVisible = ref(false)
const reviewItem = ref(null)

// 订单状态（orders.status）
const ORDER_STATUS = { 0: '待付款', 1: '待发货', 2: '待收货', 3: '已完成', 4: '已取消', 5: '部分退款', 6: '已退款' }
// 订单明细状态（order_item.status）
const ITEM_STATUS = { 0: '待发货', 1: '已发货', 2: '待收货', 3: '已完成', 4: '退款中', 5: '已退款' }

function orderStatusText(s) { return ORDER_STATUS[s] || '未知' }
function orderStatusType(s) {
  return { 1: 'warning', 2: 'warning', 3: 'success', 4: 'info', 5: 'danger', 6: 'danger' }[s] || 'primary'
}
function itemStatusText(s) { return ITEM_STATUS[s] || '未知' }
function itemStatusType(s) {
  return { 2: 'warning', 3: 'success', 4: 'danger', 5: 'danger' }[s] || 'info'
}
function formatAmount(v) {
  if (v === null || v === undefined || v === '') return '-'
  return Number(v).toFixed(2)
}

// 商家查看自己店铺的订单明细：接口返回明细 + 订单主表 + 买家信息
async function loadOrders() {
  const data = await request({ url: '/merchant/orders', method: 'get', params: { page: 1, size: 50 } })
  orders.value = data.records || []
}

// 打开评价买家弹窗：type=1 购买评价，type=2 退货评价
function openReview(order, type) {
  reviewItem.value = {
    orderId: order.orderId,
    orderItemId: order.id,
    userId: order.userId,
    userNickname: order.buyerName || order.buyerUsername,
    orderNo: order.orderNo,
    productName: order.productName,
    type
  }
  reviewVisible.value = true
}

// ---------- 交易约定 ----------
const appointmentVisible = ref(false)
const savingAppointment = ref(false)
const appointmentTitle = ref('发起交易约定')
const appointmentForm = reactive({ orderId: null, meetTime: '', meetPlace: '', remark: '' })

const APPOINTMENT_STATUS = {
  0: '待你确认（买家发起）', 1: '已改约，待买家确认', 2: '已确认', 3: '已拒绝', 4: '已取消', 5: '已完成'
}
function appointmentText(a) { return APPOINTMENT_STATUS[a.status] || '未知' }
function appointmentTagType(a) {
  return { 0: 'warning', 1: 'warning', 2: 'success', 3: 'danger', 4: 'info', 5: 'info' }[a.status] || 'info'
}
function formatMeetTime(t) { return t ? String(t).replace('T', ' ') : '-' }
function canEditAppointment(a) {
  return (a.status === 1 || a.status === 2) && (a.revisionCount || 0) < 5
}

function openAppointment(order) {
  appointmentTitle.value = order.appointment ? '修改交易约定' : '发起交易约定'
  appointmentForm.orderId = order.orderId
  appointmentForm.meetTime = order.appointment ? order.appointment.meetTime : ''
  appointmentForm.meetPlace = order.appointment ? order.appointment.meetPlace : ''
  appointmentForm.remark = order.appointment ? order.appointment.remark : ''
  appointmentVisible.value = true
}

async function submitAppointment() {
  if (!appointmentForm.meetTime) {
    ElMessage.warning('请选择约定时间')
    return
  }
  if (!appointmentForm.meetPlace) {
    ElMessage.warning('请填写交易地点')
    return
  }
  savingAppointment.value = true
  try {
    await saveMerchantAppointment(appointmentForm.orderId, {
      meetTime: appointmentForm.meetTime,
      meetPlace: appointmentForm.meetPlace,
      remark: appointmentForm.remark || null
    })
    ElMessage.success('约定已提交，等待买家确认')
    appointmentVisible.value = false
    triggerBadgeRefresh()
    loadOrders()
  } finally {
    savingAppointment.value = false
  }
}

async function handleConfirmAppointment(order) {
  await ElMessageBox.confirm('确认接受买家提出的交易时间与地点吗？', '确认约定', { type: 'warning' })
  await confirmMerchantAppointment(order.appointment.id)
  ElMessage.success('已确认约定')
  triggerBadgeRefresh()
  loadOrders()
}

async function handleRejectAppointment(order) {
  let reason = ''
  try {
    const res = await ElMessageBox.prompt('请填写拒绝原因（可选）', '拒绝约定', {
      inputPlaceholder: '拒绝原因',
      confirmButtonText: '确认拒绝',
      cancelButtonText: '取消'
    })
    reason = res.value || ''
  } catch (e) {
    return
  }
  await rejectMerchantAppointment(order.appointment.id, reason)
  ElMessage.success('已拒绝约定')
  triggerBadgeRefresh()
  loadOrders()
}

// ---------- 发货 ----------
async function handleShip(order) {
  let remark = ''
  try {
    const res = await ElMessageBox.prompt('确认发货？可填写发货备注（可选）', '发货', {
      inputPlaceholder: '如：已放在宿舍楼下',
      confirmButtonText: '确认发货',
      cancelButtonText: '取消'
    })
    remark = res.value || ''
  } catch (e) {
    return
  }
  await shipOrder(order.orderId, remark)
  ElMessage.success('已发货')
  triggerBadgeRefresh()
  loadOrders()
}

onMounted(loadOrders)
</script>

<style scoped>
.order-card {
  border: 1px solid #ebeef5;
  border-radius: 6px;
  padding: 12px;
  margin-bottom: 12px;
}
.order-head {
  display: flex;
  gap: 16px;
  align-items: center;
  padding-bottom: 8px;
  border-bottom: 1px solid #f0f2f5;
  font-size: 13px;
  color: #606266;
}
.order-body {
  display: flex;
  gap: 12px;
  padding: 12px 0;
}
.product-img {
  width: 80px;
  height: 80px;
  border-radius: 4px;
  flex-shrink: 0;
  background: #f5f7fa;
}
.img-placeholder {
  width: 80px;
  height: 80px;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #c0c4cc;
  font-size: 12px;
}
.product-info {
  display: flex;
  flex-direction: column;
  gap: 8px;
  justify-content: center;
}
.product-name {
  font-size: 14px;
  color: #303133;
  font-weight: 500;
}
.product-meta {
  display: flex;
  gap: 16px;
  align-items: center;
  font-size: 13px;
  color: #909399;
}
.order-foot {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding-top: 8px;
  border-top: 1px solid #f0f2f5;
}
.amount {
  color: #f56c6c;
  font-weight: bold;
}
.buyer {
  font-size: 13px;
  color: #606266;
}
.buyer-id {
  margin-left: 8px;
  color: #909399;
}
.buyer-rate {
  margin: 0 8px;
  color: #e6a23c;
}
.appointment {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  align-items: center;
  width: 100%;
  padding: 6px 8px;
  background: #f7f9fc;
  border-radius: 4px;
  font-size: 12px;
  color: #606266;
}
.appointment .remark {
  color: #409eff;
}
.appointment .reply {
  color: #e6a23c;
}
.appointment .revise {
  color: #c0c4cc;
}
.appointment-actions {
  display: flex;
  gap: 8px;
  margin-top: 4px;
}
</style>
