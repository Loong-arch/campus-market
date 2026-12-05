<template>
  <div>
    <el-card shadow="never">
      <template #header>我的订单</template>

      <el-empty v-if="orders.length === 0" description="暂无订单" />

      <div v-for="order in orders" :key="order.id" class="order-card">
        <div class="order-head">
          <span>订单号：{{ order.orderNo }}</span>
          <span>下单时间：{{ order.orderTime }}</span>
          <el-tag :type="statusType(order.status)">{{ statusText(order.status) }}</el-tag>
        </div>

        <!-- 商品条：标明商品与所属商家，避免分不清买的是哪家店的哪件商品 -->
        <div v-if="order.items && order.items.length" class="order-items">
          <div v-for="item in order.items" :key="item.id" class="order-item">
            <span class="item-name">{{ item.productName }} ×{{ item.quantity }}</span>
            <el-tag v-if="item.status === 4" size="small" type="warning">退款中</el-tag>
            <el-tag v-else-if="item.status === 5" size="small" type="danger">已退款</el-tag>
            <span class="item-meta">商品ID {{ item.productId }}</span>
            <span class="item-meta">
              商家 {{ merchantShopName(item.shopName, item.merchantName) }}（{{ formatMerchantId(item.merchantId) }}）
            </span>
            <span v-if="item.shipTime" class="item-meta">
              已发货：{{ formatMeetTime(item.shipTime) }}<template v-if="item.shipRemark">（{{ item.shipRemark }}）</template>
            </span>
            <span v-else-if="item.status === 0" class="item-meta">商家待发货</span>
            <!-- 交易约定：一店一约 -->
            <div v-if="item.appointment" class="appointment">
              <el-tag size="small" :type="appointmentTagType(item.appointment)">
                {{ appointmentText(item.appointment) }}
              </el-tag>
              <span>时间：{{ formatMeetTime(item.appointment.meetTime) }}</span>
              <span>地点：{{ item.appointment.meetPlace }}</span>
              <span v-if="item.appointment.merchantPhone">商家电话：{{ item.appointment.merchantPhone }}</span>
              <span v-if="item.appointment.reply" class="reply">商家回复：{{ item.appointment.reply }}</span>
              <span class="revise">改约 {{ item.appointment.revisionCount || 0 }}/5</span>
              <el-tag
                v-if="item.appointment.merchantUnavailable && item.appointment.status !== 5"
                size="small"
                type="danger"
                effect="plain"
              >
                商家暂停营业/已封禁，可取消约定
              </el-tag>
              <div class="appointment-actions">
                <el-button
                  v-if="item.appointment.status === 1"
                  type="primary"
                  size="small"
                  @click="handleConfirmAppointment(item.appointment)"
                >
                  确认约定
                </el-button>
                <el-button
                  v-if="item.appointment.status === 1"
                  size="small"
                  @click="handleRejectAppointment(item.appointment)"
                >
                  拒绝
                </el-button>
                <el-button
                  v-if="canEditAppointment(item.appointment)"
                  size="small"
                  @click="openAppointment(order, item)"
                >
                  修改约定
                </el-button>
                <el-button
                  v-if="canCancelAppointment(item.appointment)"
                  type="warning"
                  size="small"
                  plain
                  @click="handleCancelAppointment(item.appointment)"
                >
                  取消约定
                </el-button>
                <el-button
                  v-if="item.appointment.status === 3 || item.appointment.status === 4"
                  type="primary"
                  size="small"
                  plain
                  @click="openAppointment(order, item)"
                >
                  重新约定
                </el-button>
                <el-button v-if="item.appointment.status === 5" size="small" disabled>交易已完成</el-button>
              </div>
            </div>
            <div
              v-else-if="(order.status === 1 || order.status === 2) && (item.status === 0 || item.status === 2)"
              class="appointment-actions"
            >
              <el-button type="primary" size="small" @click="openAppointment(order, item)">
                约定交易时间地点
              </el-button>
            </div>
          </div>
        </div>

        <div class="order-body">
          <span class="amount">实付：￥{{ order.actualAmount }}</span>
          <span v-if="order.confirmTime" class="confirm-time">确认收货：{{ order.confirmTime }}</span>
          <div class="order-actions">
            <!-- 待发货/待收货显示确认收货；未发货或约定未确认时置灰并提示原因 -->
            <el-tooltip
              v-if="order.status === 1 || order.status === 2"
              :disabled="!confirmBlockReason(order)"
              :content="confirmBlockReason(order)"
              placement="top"
            >
              <span>
                <el-button
                  type="primary"
                  size="small"
                  :disabled="!!confirmBlockReason(order)"
                  @click="handleConfirm(order)"
                >
                  确认收货
                </el-button>
              </span>
            </el-tooltip>
            <span v-if="order.status === 1 && hasShipment(order)" class="ship-hint">部分商家已发货</span>
            <span v-if="confirmBlockReason(order)" class="confirm-hint">{{ confirmBlockReason(order) }}</span>
            <!-- 已完成(3)/部分退款(5)且仍在24小时窗口内、还有可退明细时可申请退货 -->
            <el-button
              v-if="canApplyReturn(order)"
              type="warning"
              size="small"
              @click="openReturn(order)"
            >
              申请退货
            </el-button>
            <span v-if="isReturnableStatus(order.status) && !canReturn(order) && hasReturnableItem(order)" class="return-expired">
              已超24小时退货时限
            </span>
          </div>
        </div>
      </div>
    </el-card>

    <!-- 申请退货弹窗 -->
    <el-dialog v-model="returnVisible" title="申请退货" width="480px">
      <el-form label-width="90px">
        <el-form-item label="退货明细">
          <el-select v-model="returnForm.orderItemId" placeholder="选择要退货的商品" style="width: 100%">
            <el-option
              v-for="item in currentOrderItems"
              :key="item.id"
              :label="`${item.productName} x${item.quantity} · ${merchantShopName(item.shopName, item.merchantName)}（${formatMerchantId(item.merchantId)}）`"
              :value="item.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="退货原因">
          <el-input v-model="returnForm.reason" type="textarea" :rows="3" placeholder="请填写退货原因" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="returnVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitReturn">提交申请</el-button>
      </template>
    </el-dialog>

    <!-- 交易约定弹窗：一店一约，时间需在支付后7天内 -->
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
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { listOrders, confirmReceipt } from '@/api/order'
import { applyReturn } from '@/api/return'
import {
  saveBuyerAppointment,
  confirmBuyerAppointment,
  rejectBuyerAppointment,
  cancelBuyerAppointment
} from '@/api/appointment'
import { formatMerchantId, merchantShopName } from '@/utils/identity'
import { triggerBadgeRefresh } from '@/utils/refresh'

const orders = ref([])
const submitting = ref(false)
const returnVisible = ref(false)
const currentOrderItems = ref([])
const returnForm = reactive({ orderItemId: null, reason: '' })

// 加载我的订单列表
async function loadOrders() {
  const data = await listOrders({ page: 1, size: 50 })
  orders.value = data.records || []
}

// 订单状态映射
const STATUS = {
  0: '待付款', 1: '待发货', 2: '待收货', 3: '已完成', 4: '已取消', 5: '部分退款', 6: '已退款'
}
function statusText(s) { return STATUS[s] || '未知' }
function statusType(s) {
  return { 1: 'warning', 2: 'warning', 3: 'success', 4: 'info', 5: 'danger', 6: 'danger' }[s] || 'primary'
}

// 存量在途订单：全部明细无发货时间且无约定，免追溯放行
function isLegacyOrder(order) {
  const items = order.items || []
  return order.status === 2 && items.length > 0 && items.every(i => !i.shipTime && !i.appointment)
}

// 确认收货前置条件：全部发货 + 每个商家约定已确认（与后端一致）
function confirmBlockReason(order) {
  if (order.status !== 1 && order.status !== 2) return ''
  if (isLegacyOrder(order)) return ''
  const items = (order.items || []).filter(i => i.status !== 4 && i.status !== 5)
  const unshipped = items.some(i => i.status === 0)
  const unconfirmed = items.some(i => !i.appointment || i.appointment.status !== 2)
  if (unshipped && unconfirmed) return '商家未发货，且请先完成交易约定'
  if (unshipped) return '商家未发货'
  if (unconfirmed) return '请先完成交易约定'
  return ''
}

function hasShipment(order) {
  return (order.items || []).some(i => i.status === 2)
}

// 仅「已完成(3)」「部分退款(5)」的订单还在成交流程内；整单退款(6)不可再申请
function isReturnableStatus(status) {
  return status === 3 || status === 5
}

// 是否还有未申请退货的已完成明细（退款中4/已退款5 不允许重复申请）
function hasReturnableItem(order) {
  return (order.items || []).some((item) => item.status === 3)
}

// 判断是否在确认收货后24小时退货窗口内（前端预判断，后端仍会二次校验）
function canReturn(order) {
  if (!order.confirmTime) return false
  const confirm = new Date(order.confirmTime).getTime()
  const now = Date.now()
  return now - confirm <= 24 * 60 * 60 * 1000
}

// 可申请退货：订单状态可退 + 仍在窗口期 + 还有可退明细
function canApplyReturn(order) {
  return isReturnableStatus(order.status) && canReturn(order) && hasReturnableItem(order)
}

// 确认收货
async function handleConfirm(order) {
  await ElMessageBox.confirm('确认已收到商品？确认后货款将结算给商家', '提示', { type: 'warning' })
  await confirmReceipt(order.id)
  ElMessage.success('确认收货成功')
  // 待收货数量减少、同时产生待评价，一并刷新红点
  triggerBadgeRefresh()
  loadOrders()
}

// 打开退货申请弹窗：只列出仍可退的明细，已退款/退款中的不再出现
function openReturn(order) {
  currentOrderItems.value = (order.items || []).filter((item) => item.status === 3)
  returnForm.orderItemId = null
  returnForm.reason = ''
  returnVisible.value = true
}

// 提交退货申请
async function submitReturn() {
  if (!returnForm.orderItemId) {
    ElMessage.warning('请选择退货商品')
    return
  }
  submitting.value = true
  try {
    await applyReturn({ orderItemId: returnForm.orderItemId, reason: returnForm.reason })
    ElMessage.success('退货申请已提交，等待商家审核')
    returnVisible.value = false
    // 明细进入退款中后不再计入待评价，刷新红点并同步列表
    triggerBadgeRefresh()
    loadOrders()
  } finally {
    submitting.value = false
  }
}

// ---------- 交易约定 ----------
const appointmentVisible = ref(false)
const savingAppointment = ref(false)
const appointmentTitle = ref('约定交易')
const appointmentForm = reactive({ orderId: null, merchantId: null, meetTime: '', meetPlace: '', remark: '' })

const APPOINTMENT_STATUS = {
  0: '待商家确认', 1: '商家已改约，待你确认', 2: '已确认', 3: '已拒绝', 4: '已取消', 5: '已完成'
}
function appointmentText(a) { return APPOINTMENT_STATUS[a.status] || '未知' }
function appointmentTagType(a) {
  return { 0: 'warning', 1: 'warning', 2: 'success', 3: 'danger', 4: 'info', 5: 'info' }[a.status] || 'info'
}
function formatMeetTime(t) { return t ? String(t).replace('T', ' ') : '-' }
// 改约：待商家确认/待买家确认/已确认均可改约，总次数上限 5 次由后端兜底校验
function canEditAppointment(a) {
  return (a.status === 0 || a.status === 1 || a.status === 2) && (a.revisionCount || 0) < 5
}
function canCancelAppointment(a) { return a.status === 0 || a.status === 1 || a.status === 2 }

// 打开约定弹窗（item 为订单明细，约定按订单+商家唯一）
function openAppointment(order, item) {
  appointmentTitle.value = item.appointment ? '修改交易约定' : '约定交易时间地点'
  appointmentForm.orderId = order.id
  appointmentForm.merchantId = item.merchantId
  appointmentForm.meetTime = item.appointment ? item.appointment.meetTime : ''
  appointmentForm.meetPlace = item.appointment ? item.appointment.meetPlace : ''
  appointmentForm.remark = item.appointment ? item.appointment.remark : ''
  appointmentVisible.value = true
}

// 提交约定：买家发起/改约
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
    await saveBuyerAppointment(appointmentForm.orderId, {
      merchantId: appointmentForm.merchantId,
      meetTime: appointmentForm.meetTime,
      meetPlace: appointmentForm.meetPlace,
      remark: appointmentForm.remark || null
    })
    ElMessage.success('约定已提交，等待商家确认')
    appointmentVisible.value = false
    loadOrders()
  } finally {
    savingAppointment.value = false
  }
}

async function handleConfirmAppointment(a) {
  await ElMessageBox.confirm('确认接受商家的交易时间与地点吗？', '确认约定', { type: 'warning' })
  await confirmBuyerAppointment(a.id)
  ElMessage.success('已确认约定')
  loadOrders()
}

async function handleRejectAppointment(a) {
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
  await rejectBuyerAppointment(a.id, reason)
  ElMessage.success('已拒绝约定')
  loadOrders()
}

async function handleCancelAppointment(a) {
  await ElMessageBox.confirm('确定取消该交易约定吗？', '提示', { type: 'warning' })
  await cancelBuyerAppointment(a.id)
  ElMessage.success('已取消约定')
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
  align-items: center;
  justify-content: space-between;
  padding-top: 8px;
}
.order-items {
  padding: 8px 0 0;
  font-size: 12px;
  color: #909399;
}
.order-item {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  padding: 4px 0;
  border-bottom: 1px dashed #f0f2f5;
}
.order-item:last-child {
  border-bottom: none;
}
.item-name {
  color: #606266;
}
.amount {
  color: #f56c6c;
  font-weight: bold;
}
.confirm-time {
  font-size: 13px;
  color: #909399;
}
.return-expired {
  font-size: 12px;
  color: #c0c4cc;
}
.appointment {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  align-items: center;
  width: 100%;
  padding: 6px 8px;
  margin-top: 4px;
  background: #f7f9fc;
  border-radius: 4px;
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
  width: 100%;
  margin-top: 4px;
}
.ship-hint {
  font-size: 12px;
  color: #e6a23c;
}
.confirm-hint {
  font-size: 12px;
  color: #909399;
}
</style>
