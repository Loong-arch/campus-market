<template>
  <div>
    <!-- 发表评价 -->
    <el-card shadow="never">
      <template #header>发表评价</template>

      <div class="type-row">
        <span class="type-label">评价对象</span>
        <el-radio-group v-model="reviewType">
          <el-radio-button label="product">商品评价</el-radio-button>
          <el-radio-button label="merchant">商家评价</el-radio-button>
        </el-radio-group>
      </div>

      <!-- 商品评价：只展示未评价明细，按订单分组；已评价记录由下方“我的评价”承担 -->
      <template v-if="reviewType === 'product'">
        <div v-if="orderGroups.length > 0" class="pending-tip">
          共 {{ pendingTotal }} 件待评价，按订单分组展示。
        </div>
        <el-empty v-if="orderGroups.length === 0" description="暂无待评价商品" />
        <div v-for="g in orderGroups" :key="g.id" class="order-group">
          <div class="order-head">
            <span class="order-no">订单号：{{ g.orderNo }}</span>
            <span class="order-meta">下单时间：{{ formatTime(g.orderTime) }}</span>
            <span class="order-meta">{{ g.shopText }}</span>
            <el-tag size="small" type="warning">待评价 {{ g.items.length }} 件</el-tag>
          </div>
          <el-table :data="g.items" size="small">
            <el-table-column label="商品" min-width="240">
              <template #default="{ row }">
                <div class="product-cell">
                  <el-image v-if="row.productImage" :src="row.productImage" fit="cover" class="product-thumb">
                    <template #error>
                      <div class="thumb-placeholder"><el-icon><Goods /></el-icon></div>
                    </template>
                  </el-image>
                  <div v-else class="product-thumb thumb-placeholder"><el-icon><Goods /></el-icon></div>
                  <div>
                    <div class="product-name">{{ row.productName }}</div>
                    <div class="product-sub">商品ID {{ row.productId }}</div>
                    <div class="product-sub">
                      {{ merchantShopName(row.shopName, row.merchantName) }}（{{ formatMerchantId(row.merchantId) }}）
                    </div>
                  </div>
                </div>
              </template>
            </el-table-column>
            <el-table-column label="单价" width="100">
              <template #default="{ row }">￥{{ row.price }}</template>
            </el-table-column>
            <el-table-column label="数量" width="70">
              <template #default="{ row }">×{{ row.quantity }}</template>
            </el-table-column>
            <el-table-column label="小计" width="100">
              <template #default="{ row }">￥{{ row.subtotal }}</template>
            </el-table-column>
            <el-table-column label="操作" width="100">
              <template #default="{ row }">
                <el-button type="primary" size="small" @click="openProductReview(row, g)">评价</el-button>
              </template>
            </el-table-column>
          </el-table>
        </div>
      </template>

      <!-- 商家评价：按店铺 + 订单选择，订单只列该店铺的实际订单 -->
      <template v-else>
        <el-empty v-if="purchasedMerchants.length === 0" description="暂无可评价的商家" />
        <el-form v-else :model="reviewForm" label-width="90px">
        <el-form-item label="评价商家">
          <el-select
            v-model="reviewForm.merchantId"
            filterable
            placeholder="选择已购买过的商家"
            style="width: 100%"
            @change="handleMerchantChange"
          >
            <el-option
              v-for="m in purchasedMerchants"
              :key="m.merchantId"
              :value="m.merchantId"
              :label="`${merchantShopName(m.shopName, m.merchantName)}（${formatMerchantId(m.merchantId)}）`"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="关联订单">
          <el-select
            v-model="reviewForm.orderId"
            filterable
            placeholder="选择该店铺的订单"
            style="width: 100%"
            :disabled="!reviewForm.merchantId"
          >
            <el-option
              v-for="o in merchantOrders"
              :key="o.id"
              :value="o.id"
              :label="`${o.orderNo}（${formatTime(o.orderTime)}）· 实付 ￥${o.actualAmount}`"
            />
          </el-select>
        </el-form-item>
        <el-form-item v-if="reviewForm.merchantId && merchantOrders.length === 0" label="可关联订单">
          <span class="pick-info">该店铺暂无可关联订单</span>
        </el-form-item>
        <el-form-item v-if="selectedOrder" label="订单确认">
          <span class="pick-info">
            订单号 {{ selectedOrder.orderNo }} · 下单时间 {{ formatTime(selectedOrder.orderTime) }} ·
            {{ merchantShopName(selectedOrder.shopName, selectedOrder.merchantName) }}
            （{{ formatMerchantId(selectedOrder.merchantId) }}）· 实付 ￥{{ selectedOrder.actualAmount }}
          </span>
        </el-form-item>

        <el-form-item label="星级评分">
          <el-rate v-model="reviewForm.rating" :max="5" />
        </el-form-item>
        <el-form-item label="文字评价">
          <el-input
            v-model="reviewForm.content"
            type="textarea"
            :rows="3"
            maxlength="500"
            show-word-limit
            placeholder="请输入评价内容"
          />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="submitting" @click="submitMerchantReview">提交评价</el-button>
        </el-form-item>
        </el-form>
      </template>
    </el-card>

    <!-- 商品评价弹窗：固化展示该件商品与所属订单，避免评错 -->
    <el-dialog v-model="productReviewVisible" title="评价商品" width="520px">
      <div v-if="reviewingItem" class="review-target">
        <el-image v-if="reviewingItem.productImage" :src="reviewingItem.productImage" fit="cover" class="target-img">
          <template #error>
            <div class="thumb-placeholder"><el-icon><Goods /></el-icon></div>
          </template>
        </el-image>
        <div v-else class="target-img thumb-placeholder"><el-icon><Goods /></el-icon></div>
        <div class="target-info">
          <div class="product-name">{{ reviewingItem.productName }}（商品ID {{ reviewingItem.productId }}）</div>
          <div class="product-sub">订单号 {{ reviewingOrderNo }}</div>
          <div class="product-sub">
            {{ merchantShopName(reviewingItem.shopName, reviewingItem.merchantName) }}
            （{{ formatMerchantId(reviewingItem.merchantId) }}）
          </div>
          <div class="product-sub">
            单价 ￥{{ reviewingItem.price }} · 数量 ×{{ reviewingItem.quantity }} · 小计 ￥{{ reviewingItem.subtotal }}
          </div>
        </div>
      </div>
      <el-form label-width="80px">
        <el-form-item label="星级评分">
          <el-rate v-model="productReviewForm.rating" :max="5" />
        </el-form-item>
        <el-form-item label="文字评价">
          <el-input
            v-model="productReviewForm.content"
            type="textarea"
            :rows="3"
            maxlength="500"
            show-word-limit
            placeholder="请输入评价内容"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="productReviewVisible = false">取消</el-button>
        <el-button type="primary" :loading="productSubmitting" @click="submitProductReview">提交评价</el-button>
      </template>
    </el-dialog>

    <!-- 买家信用：商家对买家购买/退货行为的评价汇总 -->
    <el-card shadow="never" class="buyer-credit">
      <template #header>买家信用（商家对我的评价）</template>
      <div class="credit-row">
        <div class="credit-rate-box">
          <span class="credit-rate">{{ buyerSummary?.reviewCount ? buyerSummary.buyerGoodRate : '暂无' }}</span>
          <span v-if="buyerSummary?.reviewCount" class="credit-unit">%</span>
        </div>
        <div class="credit-meta">
          <span>好评率（按星级折算）</span>
          <span>收到评价 {{ buyerSummary?.reviewCount || 0 }} 条</span>
          <span>其中好评 {{ buyerSummary?.goodCount || 0 }} 条</span>
          <el-tag v-if="buyerSummary?.lowSample" size="small" type="warning" effect="plain">样本较少</el-tag>
        </div>
      </div>
    </el-card>

    <!-- 我的评价列表：按商品评价 / 商家评价两类页签 -->
    <el-card shadow="never" class="review-list">
      <template #header>我的评价</template>
      <el-tabs v-model="activeTab">
        <el-tab-pane label="商品评价" name="product">
          <el-empty v-if="reviews.length === 0" description="暂无商品评价" />
          <div v-for="r in reviews" :key="r.id" class="review-item">
            <div class="review-head">
              <div class="review-product-cell">
                <el-image v-if="r.productImage" :src="r.productImage" fit="cover" class="review-thumb">
                  <template #error>
                    <div class="review-thumb thumb-placeholder"><el-icon><Goods /></el-icon></div>
                  </template>
                </el-image>
                <div v-else class="review-thumb thumb-placeholder"><el-icon><Goods /></el-icon></div>
                <div>
                  <div class="review-product">{{ r.productName }}（商品ID {{ r.productId }}）</div>
                  <div class="review-sub">
                    <span v-if="r.orderNo">订单号 {{ r.orderNo }}</span>
                    <span v-else-if="r.orderId">订单ID {{ r.orderId }}</span>
                    <span v-if="r.merchantId">
                      · 商家 {{ merchantShopName(r.shopName, r.merchantName) }}（{{ formatMerchantId(r.merchantId) }}）
                    </span>
                  </div>
                </div>
              </div>
              <el-button link type="primary" size="small" class="review-edit" @click="openEdit(r, 'product')">编辑</el-button>
            </div>
            <el-rate :model-value="r.rating" disabled />
            <p class="review-content">{{ r.content || '该用户未填写评价内容' }}</p>
            <span class="review-time">{{ formatTime(r.createTime) }}</span>
          </div>
        </el-tab-pane>

        <el-tab-pane label="商家评价" name="merchant">
          <el-empty v-if="merchantReviews.length === 0" description="暂无商家评价" />
          <div v-for="r in merchantReviews" :key="r.id" class="review-item">
            <div class="review-head">
              <div class="review-product-cell">
                <div>
                  <div class="review-product">
                    商家 {{ merchantShopName(r.shopName, r.merchantName) }}（{{ formatMerchantId(r.merchantId) }}）
                  </div>
                  <div class="review-sub">
                    <span v-if="r.orderNo">订单号 {{ r.orderNo }}</span>
                    <span v-else-if="r.orderId">订单ID {{ r.orderId }}</span>
                  </div>
                </div>
              </div>
              <el-button link type="primary" size="small" class="review-edit" @click="openEdit(r, 'merchant')">编辑</el-button>
            </div>
            <el-rate :model-value="r.rating" disabled />
            <p class="review-content">{{ r.content || '该用户未填写评价内容' }}</p>
            <span class="review-time">{{ formatTime(r.createTime) }}</span>
          </div>
        </el-tab-pane>

        <el-tab-pane label="商家对我的评价" name="received">
          <el-empty v-if="receivedReviews.length === 0" description="暂无商家对我的评价" />
          <div v-for="r in receivedReviews" :key="r.id" class="review-item">
            <div class="review-head">
              <div class="review-product-cell">
                <div>
                  <div class="review-product">
                    商家 {{ merchantShopName(r.shopName, r.merchantName) }}（{{ formatMerchantId(r.merchantId) }}）
                    <el-tag size="small" :type="r.type === 2 ? 'warning' : 'primary'" effect="plain">
                      {{ r.type === 2 ? '退货评价' : '购买评价' }}
                    </el-tag>
                  </div>
                  <div class="review-sub">
                    <span v-if="r.orderNo">订单号 {{ r.orderNo }}</span>
                    <span v-if="r.productName"> · 商品 {{ r.productName }}</span>
                  </div>
                </div>
              </div>
            </div>
            <el-rate :model-value="r.rating" disabled />
            <p class="review-content">{{ r.content || '商家未填写评价内容' }}</p>
            <span class="review-time">{{ formatTime(r.createTime) }}</span>
          </div>
        </el-tab-pane>
      </el-tabs>
    </el-card>

    <!-- 编辑评价弹窗：回填原有评分与内容，评价对象不可改 -->
    <el-dialog
      v-model="editVisible"
      :title="editingType === 'merchant' ? '编辑商家评价' : '编辑商品评价'"
      width="480px"
    >
      <el-form label-width="80px">
        <el-form-item v-if="editingType === 'merchant'" label="商家">
          {{ merchantShopName(editing?.shopName, editing?.merchantName) }}（{{ formatMerchantId(editing?.merchantId) }}）
        </el-form-item>
        <el-form-item v-else label="商品">
          {{ editing?.productName }}（商品ID {{ editing?.productId }}）
        </el-form-item>
        <el-form-item label="星级评分">
          <el-rate v-model="editForm.rating" :max="5" />
        </el-form-item>
        <el-form-item label="文字评价">
          <el-input
            v-model="editForm.content"
            type="textarea"
            :rows="3"
            maxlength="500"
            show-word-limit
            placeholder="请输入评价内容"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveEdit">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import {
  reviewProduct,
  reviewMerchant,
  listMyReviews,
  updateProductReview,
  listMyMerchantReviews,
  updateMerchantReview,
  listMyReceivedBuyerReviews,
  getBuyerReviewSummary
} from '@/api/review'
import { listOrders } from '@/api/order'
import { formatMerchantId, merchantShopName } from '@/utils/identity'
import { triggerBadgeRefresh } from '@/utils/refresh'

const reviewType = ref('product')
const submitting = ref(false)
const activeTab = ref('product')
const reviews = ref([])
const merchantReviews = ref([])
const orders = ref([])
// 商家对我的评价与买家信用
const receivedReviews = ref([])
const buyerSummary = ref(null)

// 商家评价表单（商品评价改为按明细逐件弹窗提交）
const reviewForm = reactive({ merchantId: null, orderId: null, rating: 5, content: '' })

// 我已购买的商品明细（含商家信息与所属订单），供分组展示
const purchasedItems = computed(() =>
  orders.value.flatMap(o => (o.items || []).map(it => ({ ...it, orderId: o.id, orderNo: o.orderNo })))
)

// 已评价判定：只有后端明确返回 reviewed === true 才视为已评价；
// 字段缺失/undefined/不存在的旧后端数据一律按“未评价”处理，避免整片明细被过滤
function isReviewed(item) {
  return item.reviewed === true
}

// 待评价件数（已评价的明细不计入）
const pendingTotal = computed(() => purchasedItems.value.filter(it => !isReviewed(it)).length)

// 按订单分组：先剔除已评价明细并丢掉空订单，再组装组头，避免对空数组取 items[0] 报错
// 过滤依据为后端返回的 reviewed（同一口径来自 product_review 表），前端不自行推断
const orderGroups = computed(() =>
  orders.value
    .map(o => ({ order: o, items: (o.items || []).filter(it => !isReviewed(it)) }))
    .filter(g => g.items.length > 0)
    .map(g => {
      const first = g.items[0]
      const merchantIds = [...new Set(g.items.map(it => it.merchantId))]
      const shopText = merchantIds.length > 1
        ? `跨 ${merchantIds.length} 家店铺`
        : `${merchantShopName(first.shopName, first.merchantName)}（${formatMerchantId(first.merchantId)}）`
      return { ...g.order, items: g.items, shopText }
    })
)

// 我买过的商家（按商家去重），用于商家评价选择
const purchasedMerchants = computed(() => {
  const map = new Map()
  for (const it of purchasedItems.value) {
    if (!map.has(it.merchantId)) {
      map.set(it.merchantId, { merchantId: it.merchantId, shopName: it.shopName, merchantName: it.merchantName })
    }
  }
  return [...map.values()]
})

// 商家评价可选的订单：只列包含该店铺商品的订单，避免选错订单
const merchantOrders = computed(() =>
  orders.value.filter(o => (o.items || []).some(it => it.merchantId === reviewForm.merchantId))
)

// 已选关联订单（补店铺信息，用于确认提示）
const selectedOrder = computed(() => {
  const order = merchantOrders.value.find(o => o.id === reviewForm.orderId)
  if (!order) return null
  const item = (order.items || []).find(it => it.merchantId === reviewForm.merchantId)
  return { ...order, shopName: item?.shopName, merchantName: item?.merchantName, merchantId: item?.merchantId }
})

async function loadOrders() {
  const data = await listOrders({ page: 1, size: 50 })
  orders.value = data.records || []
}

// 加载我写过的评价（后端批量带出商品名与商家信息）
async function loadReviews() {
  const data = await listMyReviews({ page: 1, size: 20 })
  reviews.value = data.records || []
}

// 加载我写过的商家评价（后端批量带出商家店名）
async function loadMerchantReviews() {
  const data = await listMyMerchantReviews({ page: 1, size: 20 })
  merchantReviews.value = data.records || []
}

// 商家对我的评价（用户端查看自己的买家评价）
async function loadReceivedReviews() {
  const data = await listMyReceivedBuyerReviews({ page: 1, size: 20 })
  receivedReviews.value = data.records || []
}

// 买家信用汇总：商家给出的好评率
async function loadBuyerSummary() {
  buyerSummary.value = await getBuyerReviewSummary()
}

// 时间展示：2026-11-19T20:00:00 -> 2026-11-19 20:00:00
function formatTime(time) {
  return time ? String(time).replace('T', ' ').slice(0, 19) : ''
}

// 选中商家后自动关联最近一笔该店铺的订单
function handleMerchantChange(merchantId) {
  const order = orders.value.find(o => (o.items || []).some(it => it.merchantId === merchantId))
  reviewForm.orderId = order ? order.id : null
}

// 商品评价弹窗：固化当前明细（商品图/名称/订单号/店铺），提交字段仍为 productId + orderItemId
const productReviewVisible = ref(false)
const productSubmitting = ref(false)
const reviewingItem = ref(null)
const reviewingOrderNo = ref('')
const productReviewForm = reactive({ rating: 5, content: '' })

function openProductReview(item, group) {
  reviewingItem.value = item
  reviewingOrderNo.value = group.orderNo
  productReviewForm.rating = 5
  productReviewForm.content = ''
  productReviewVisible.value = true
}

async function submitProductReview() {
  if (!productReviewForm.content || !productReviewForm.content.trim()) {
    ElMessage.warning('评价内容不能为空')
    return
  }
  productSubmitting.value = true
  try {
    await reviewProduct({
      productId: reviewingItem.value.productId,
      orderItemId: reviewingItem.value.id,
      content: productReviewForm.content,
      rating: productReviewForm.rating
    })
    ElMessage.success('评价成功')
    productReviewVisible.value = false
    triggerBadgeRefresh()
    // 重拉订单以更新“已评价”标记，同时刷新我的评价列表
    await Promise.all([loadOrders(), loadReviews()])
  } finally {
    productSubmitting.value = false
  }
}

// 提交商家评价：沿用原参数 merchantId + orderId
async function submitMerchantReview() {
  if (!reviewForm.merchantId) {
    ElMessage.warning('请选择要评价的商家')
    return
  }
  if (!reviewForm.orderId) {
    ElMessage.warning('请选择关联订单')
    return
  }
  if (!reviewForm.content || !reviewForm.content.trim()) {
    ElMessage.warning('评价内容不能为空')
    return
  }
  submitting.value = true
  try {
    await reviewMerchant({
      merchantId: reviewForm.merchantId,
      orderId: reviewForm.orderId,
      content: reviewForm.content,
      rating: reviewForm.rating
    })
    ElMessage.success('评价成功')
    reviewForm.content = ''
    triggerBadgeRefresh()
    await loadMerchantReviews()
  } finally {
    submitting.value = false
  }
}

onMounted(() => {
  loadOrders()
  loadReviews()
  loadMerchantReviews()
  loadReceivedReviews()
  loadBuyerSummary()
})

// 编辑评价：只回填评分与内容，评价对象（商品/商家）不可改
const editVisible = ref(false)
const saving = ref(false)
const editing = ref(null)
const editingType = ref('product')
const editForm = reactive({ rating: 5, content: '' })

function openEdit(review, type) {
  editing.value = review
  editingType.value = type
  editForm.rating = review.rating
  editForm.content = review.content || ''
  editVisible.value = true
}

// 保存修改：按类型调用对应接口，成功后重拉对应列表
async function saveEdit() {
  if (!editForm.content || !editForm.content.trim()) {
    ElMessage.warning('评价内容不能为空')
    return
  }
  saving.value = true
  try {
    if (editingType.value === 'merchant') {
      await updateMerchantReview(editing.value.id, {
        content: editForm.content,
        rating: editForm.rating
      })
    } else {
      await updateProductReview(editing.value.id, {
        content: editForm.content,
        rating: editForm.rating
      })
    }
    ElMessage.success('修改成功')
    editVisible.value = false
    if (editingType.value === 'merchant') {
      await loadMerchantReviews()
    } else {
      await loadReviews()
    }
  } finally {
    saving.value = false
  }
}
</script>

<style scoped>
.buyer-credit {
  margin-top: 16px;
}
.credit-row {
  display: flex;
  align-items: center;
  gap: 24px;
}
.credit-rate-box {
  display: flex;
  align-items: baseline;
  color: #e6a23c;
}
.credit-rate {
  font-size: 34px;
  font-weight: 600;
}
.credit-unit {
  font-size: 16px;
  margin-left: 2px;
}
.credit-meta {
  display: flex;
  align-items: center;
  gap: 14px;
  font-size: 13px;
  color: #606266;
  flex-wrap: wrap;
}
.review-list {
  margin-top: 16px;
}
.review-item {
  padding: 10px 0;
  border-bottom: 1px solid #f0f2f5;
}
.review-content {
  margin: 6px 0;
  color: #303133;
}
.review-time {
  font-size: 12px;
  color: #c0c4cc;
}
.review-head {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  margin-bottom: 4px;
  font-size: 13px;
}
.review-product {
  color: #303133;
}
.review-shop {
  font-size: 12px;
  color: #909399;
}
.review-edit {
  margin-left: auto;
}
.pick-info {
  font-size: 12px;
  color: #909399;
}
.type-row {
  display: flex;
  align-items: center;
  gap: 16px;
  margin-bottom: 12px;
}
.type-label {
  font-size: 14px;
  color: #606266;
}
.pending-tip {
  margin-bottom: 12px;
  font-size: 12px;
  color: #909399;
}
.order-group {
  border: 1px solid #ebeef5;
  border-radius: 4px;
  margin-bottom: 12px;
  overflow: hidden;
}
.order-head {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 12px;
  padding: 8px 12px;
  background: #f5f7fa;
  font-size: 13px;
}
.order-no {
  color: #303133;
  font-weight: 500;
}
.order-meta {
  color: #909399;
  font-size: 12px;
}
.product-cell {
  display: flex;
  align-items: center;
  gap: 8px;
}
.product-thumb {
  width: 44px;
  height: 44px;
  border-radius: 4px;
  flex: 0 0 auto;
}
.thumb-placeholder {
  width: 44px;
  height: 44px;
  display: flex;
  align-items: center;
  justify-content: center;
  background: #f5f7fa;
  color: #c0c4cc;
  border-radius: 4px;
}
.product-name {
  font-size: 13px;
  color: #303133;
}
.product-sub {
  font-size: 12px;
  color: #909399;
}
.muted {
  color: #c0c4cc;
  font-size: 12px;
}
.review-target {
  display: flex;
  gap: 12px;
  padding: 10px;
  margin-bottom: 12px;
  background: #f5f7fa;
  border-radius: 4px;
}
.target-img {
  width: 72px;
  height: 72px;
  border-radius: 4px;
  flex: 0 0 auto;
}
.target-info {
  display: flex;
  flex-direction: column;
  gap: 4px;
}
.review-product-cell {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}
.review-thumb {
  width: 48px;
  height: 48px;
  border-radius: 4px;
  flex: 0 0 auto;
}
.review-sub {
  font-size: 12px;
  color: #909399;
  margin-top: 2px;
}
</style>
