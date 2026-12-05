<template>
  <div class="buyer-reviews">
    <!-- 经营概览：待评购买、待评退货、已评条数、平均星级 -->
    <el-row :gutter="12" class="stats">
      <el-col :xs="12" :sm="6">
        <el-card shadow="never"><div class="stat-label">待评购买</div><div class="stat-value">{{ stats.pendingPurchase || 0 }}</div></el-card>
      </el-col>
      <el-col :xs="12" :sm="6">
        <el-card shadow="never"><div class="stat-label">待评退货</div><div class="stat-value warning">{{ stats.pendingReturn || 0 }}</div></el-card>
      </el-col>
      <el-col :xs="12" :sm="6">
        <el-card shadow="never"><div class="stat-label">已评价</div><div class="stat-value">{{ stats.reviewedCount || 0 }}</div></el-card>
      </el-col>
      <el-col :xs="12" :sm="6">
        <el-card shadow="never"><div class="stat-label">我给买家的平均分</div><div class="stat-value">{{ stats.avgRating || '-' }}</div></el-card>
      </el-col>
    </el-row>

    <el-card shadow="never" class="main-card">
      <el-tabs v-model="activeTab" @tab-change="handleTabChange">
        <!-- 待评价 -->
        <el-tab-pane label="待评价" name="pending">
          <div class="toolbar">
            <el-radio-group v-model="pendingType" @change="loadPending(1)">
              <el-radio-button label="">全部</el-radio-button>
              <el-radio-button :label="1">购买评价</el-radio-button>
              <el-radio-button :label="2">退货评价</el-radio-button>
            </el-radio-group>
            <span class="tip">完成交易的购买商品、退货已完成的商品可各评价一次</span>
          </div>

          <el-empty v-if="!pendingLoading && pendingList.length === 0" description="暂无待评价的买家" />
          <el-table :data="pendingList" v-loading="pendingLoading" border>
            <el-table-column label="商品" min-width="220">
              <template #default="{ row }">
                <div class="product-cell">
                  <el-image v-if="row.productImage" :src="row.productImage" fit="cover" class="thumb">
                    <template #error><div class="thumb-ph"><el-icon><Goods /></el-icon></div></template>
                  </el-image>
                  <div v-else class="thumb thumb-ph"><el-icon><Goods /></el-icon></div>
                  <div>
                    <div class="product-name">{{ row.productName || '-' }}</div>
                    <div class="muted">￥{{ row.price }} × {{ row.quantity }}</div>
                  </div>
                </div>
              </template>
            </el-table-column>
            <el-table-column label="买家" min-width="170">
              <template #default="{ row }">
                <div>
                  {{ row.userNickname || ('用户 #' + row.userId) }}
                  <el-tag v-if="isBlacklisted(row.userId)" type="danger" size="small" effect="plain" class="ml6">已拉黑</el-tag>
                </div>
                <div class="muted">好评率 {{ row.buyerGoodRate ?? '-' }}%</div>
              </template>
            </el-table-column>
            <el-table-column prop="orderNo" label="订单号" min-width="170" />
            <el-table-column label="类型" width="100">
              <template #default="{ row }">
                <el-tag size="small" :type="row.type === 2 ? 'warning' : 'primary'" effect="plain">
                  {{ row.type === 2 ? '退货评价' : '购买评价' }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="下单时间" min-width="160">
              <template #default="{ row }">{{ formatTime(row.orderTime) }}</template>
            </el-table-column>
            <el-table-column label="操作" width="170" fixed="right">
              <template #default="{ row }">
                <el-button type="primary" size="small" @click="openCreate(row)">评价买家</el-button>
                <el-button
                  v-if="!isBlacklisted(row.userId)"
                  type="danger"
                  size="small"
                  plain
                  @click="handleBlacklist(row.userId, row.userNickname)"
                >
                  拉黑
                </el-button>
              </template>
            </el-table-column>
          </el-table>

          <div class="pager" v-if="pendingTotal > 0">
            <el-pagination
              background
              layout="prev, pager, next, total"
              :total="pendingTotal"
              :page-size="pendingSize"
              :current-page="pendingPage"
              @current-change="handlePendingPage"
            />
          </div>
        </el-tab-pane>

        <!-- 已评价：按订单 / 按买家分组 -->
        <el-tab-pane label="已评价" name="reviewed">
          <div class="toolbar wrap">
            <el-radio-group v-model="groupBy" @change="loadGroups(1)">
              <el-radio-button label="order">按订单</el-radio-button>
              <el-radio-button label="buyer">按买家</el-radio-button>
            </el-radio-group>
            <el-select v-model="reviewedType" clearable placeholder="全部类型" style="width: 130px" @change="loadGroups(1)">
              <el-option label="购买评价" :value="1" />
              <el-option label="退货评价" :value="2" />
            </el-select>
            <el-input
              v-model="keyword"
              placeholder="订单号 / 买家昵称 / 商品名"
              clearable
              style="width: 240px"
              @keyup.enter="loadGroups(1)"
              @clear="loadGroups(1)"
            >
              <template #append>
                <el-button @click="loadGroups(1)"><el-icon><Search /></el-icon></el-button>
              </template>
            </el-input>
          </div>

          <el-empty v-if="!groupLoading && groups.length === 0" description="暂无已评价记录" />
          <el-table :data="groups" v-loading="groupLoading" row-key="groupId" border>
            <el-table-column type="expand">
              <template #default="{ row }">
                <div class="expand">
                  <div v-for="it in row.items" :key="it.id" class="expand-row">
                    <div class="expand-main">
                      <div class="expand-title">
                        <span class="order-no">{{ it.orderNo }}</span>
                        <el-tag size="small" :type="it.type === 2 ? 'warning' : 'primary'" effect="plain">
                          {{ it.type === 2 ? '退货评价' : '购买评价' }}
                        </el-tag>
                        <span class="muted">{{ it.productName || '-' }}</span>
                      </div>
                      <div class="expand-content">
                        <el-rate :model-value="it.rating" disabled size="small" />
                        <span class="review-text">{{ it.content || '未填写评价内容' }}</span>
                      </div>
                      <div class="muted">{{ formatTime(it.createTime) }}</div>
                    </div>
                    <el-button size="small" @click="openEdit(it)">修改</el-button>
                  </div>
                </div>
              </template>
            </el-table-column>

            <template v-if="groupBy === 'order'">
              <el-table-column prop="orderNo" label="订单号" min-width="180" />
              <el-table-column label="下单时间" min-width="160">
                <template #default="{ row }">{{ formatTime(row.orderTime) }}</template>
              </el-table-column>
              <el-table-column label="买家" min-width="170">
                <template #default="{ row }">
                  <div>
                    {{ row.userNickname || ('用户 #' + row.userId) }}
                    <el-tag v-if="isBlacklisted(row.userId)" type="danger" size="small" effect="plain" class="ml6">已拉黑</el-tag>
                  </div>
                  <div class="muted">好评率 {{ row.buyerGoodRate ?? '-' }}%</div>
                </template>
              </el-table-column>
              <el-table-column prop="reviewCount" label="评价条数" width="100" />
              <el-table-column label="平均星级" width="150">
                <template #default="{ row }">
                  <el-rate :model-value="Number(row.avgRating)" disabled size="small" />
                </template>
              </el-table-column>
              <el-table-column label="最近评价" min-width="160">
                <template #default="{ row }">{{ formatTime(row.lastTime) }}</template>
              </el-table-column>
            </template>

            <template v-else>
              <el-table-column label="买家" min-width="170">
                <template #default="{ row }">
                  <div>
                    {{ row.userNickname || ('用户 #' + row.userId) }}
                    <el-tag v-if="isBlacklisted(row.userId)" type="danger" size="small" effect="plain" class="ml6">已拉黑</el-tag>
                  </div>
                  <div class="muted">买家ID {{ row.userId }}</div>
                </template>
              </el-table-column>
              <el-table-column label="买家好评率" width="120">
                <template #default="{ row }">{{ row.buyerGoodRate ?? '-' }}%</template>
              </el-table-column>
              <el-table-column prop="reviewCount" label="我评价条数" width="110" />
              <el-table-column prop="orderCount" label="涉及订单" width="100" />
              <el-table-column label="平均星级" width="150">
                <template #default="{ row }">
                  <el-rate :model-value="Number(row.avgRating)" disabled size="small" />
                </template>
              </el-table-column>
              <el-table-column label="最近评价" min-width="160">
                <template #default="{ row }">{{ formatTime(row.lastTime) }}</template>
              </el-table-column>
              <el-table-column label="操作" width="100" fixed="right">
                <template #default="{ row }">
                  <el-button
                    v-if="!isBlacklisted(row.userId)"
                    type="danger"
                    size="small"
                    plain
                    @click="handleBlacklist(row.userId, row.userNickname)"
                  >
                    拉黑
                  </el-button>
                  <span v-else class="muted">已拉黑</span>
                </template>
              </el-table-column>
            </template>
          </el-table>

          <div class="pager" v-if="reviewedTotal > 0">
            <el-pagination
              background
              layout="prev, pager, next, total"
              :total="reviewedTotal"
              :page-size="reviewedSize"
              :current-page="reviewedPage"
              @current-change="handleReviewedPage"
            />
          </div>
        </el-tab-pane>
      </el-tabs>
    </el-card>

    <BuyerReviewDialog
      v-model="dialogVisible"
      :item="dialogItem"
      :mode="dialogMode"
      @success="handleSuccess"
    />
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search, Goods } from '@element-plus/icons-vue'
import {
  listPendingBuyerReviews,
  listMerchantBuyerReviewGroups,
  getBuyerReviewStats
} from '@/api/review'
import { blacklistBuyer, listMerchantBlacklistIds } from '@/api/shop'
import BuyerReviewDialog from '@/components/BuyerReviewDialog.vue'

const stats = ref({})
const activeTab = ref('pending')

const pendingList = ref([])
const pendingTotal = ref(0)
const pendingPage = ref(1)
const pendingSize = 10
const pendingType = ref('')
const pendingLoading = ref(false)

const groups = ref([])
const reviewedTotal = ref(0)
const reviewedPage = ref(1)
const reviewedSize = 10
const groupBy = ref('order')
const reviewedType = ref('')
const keyword = ref('')
const groupLoading = ref(false)

const dialogVisible = ref(false)
const dialogItem = ref(null)
const dialogMode = ref('create')

// 本店生效中的被拉黑买家ID，用于在评价列表标记与禁止重复拉黑
const blacklistedIds = ref([])

function isBlacklisted(userId) {
  return blacklistedIds.value.includes(Number(userId))
}

async function loadBlacklisted() {
  try {
    const ids = await listMerchantBlacklistIds()
    blacklistedIds.value = (ids || []).map(Number)
  } catch (e) {
    blacklistedIds.value = []
  }
}

async function handleBlacklist(userId, nickname) {
  if (!userId) return
  let value = ''
  try {
    const res = await ElMessageBox.prompt(
      `确定拉黑买家「${nickname || ('用户 #' + userId)}」吗？拉黑后该买家不能向本店加购、议价或下单（默认永久，可在买家黑名单页解除）。`,
      '拉黑买家',
      {
        confirmButtonText: '确认拉黑',
        cancelButtonText: '取消',
        inputType: 'textarea',
        inputPlaceholder: '拉黑原因（可选）'
      }
    )
    value = res.value || ''
  } catch (e) {
    return
  }
  await blacklistBuyer({ userId: Number(userId), reason: value || null, days: null })
  ElMessage.success('已拉黑该买家')
  await loadBlacklisted()
}

function formatTime(t) {
  return t ? String(t).replace('T', ' ').slice(0, 19) : '-'
}

async function loadStats() {
  stats.value = await getBuyerReviewStats()
}

async function loadPending(page) {
  pendingPage.value = page || pendingPage.value
  pendingLoading.value = true
  try {
    const data = await listPendingBuyerReviews({
      type: pendingType.value === '' ? undefined : pendingType.value,
      page: pendingPage.value,
      size: pendingSize
    })
    pendingList.value = data.records || []
    pendingTotal.value = data.total || 0
  } finally {
    pendingLoading.value = false
  }
}

async function loadGroups(page) {
  reviewedPage.value = page || reviewedPage.value
  groupLoading.value = true
  try {
    const data = await listMerchantBuyerReviewGroups({
      groupBy: groupBy.value,
      type: reviewedType.value === '' ? undefined : reviewedType.value,
      keyword: keyword.value || undefined,
      page: reviewedPage.value,
      size: reviewedSize
    })
    groups.value = data.records || []
    reviewedTotal.value = data.total || 0
  } finally {
    groupLoading.value = false
  }
}

function handlePendingPage(page) {
  loadPending(page)
}

function handleReviewedPage(page) {
  loadGroups(page)
}

function handleTabChange(name) {
  if (name === 'reviewed' && groups.value.length === 0) {
    loadGroups(1)
  }
}

function openCreate(row) {
  dialogMode.value = 'create'
  dialogItem.value = row
  dialogVisible.value = true
}

function openEdit(item) {
  dialogMode.value = 'edit'
  dialogItem.value = item
  dialogVisible.value = true
}

function handleSuccess() {
  loadStats()
  if (activeTab.value === 'pending') {
    loadPending(pendingPage.value)
  } else {
    loadGroups(reviewedPage.value)
  }
}

onMounted(() => {
  loadStats()
  loadPending(1)
  loadBlacklisted()
})
</script>

<style scoped>
.stats {
  margin-bottom: 12px;
}
.stat-label {
  font-size: 13px;
  color: #909399;
}
.stat-value {
  font-size: 24px;
  font-weight: 600;
  color: #303133;
  margin-top: 4px;
}
.stat-value.warning {
  color: #e6a23c;
}
.main-card {
  margin-bottom: 16px;
}
.toolbar {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 12px;
}
.toolbar.wrap {
  flex-wrap: wrap;
}
.tip {
  font-size: 12px;
  color: #909399;
}
.product-cell {
  display: flex;
  align-items: center;
  gap: 8px;
}
.thumb {
  width: 44px;
  height: 44px;
  border-radius: 4px;
  flex: none;
}
.thumb-ph {
  display: flex;
  align-items: center;
  justify-content: center;
  background: #f5f7fa;
  color: #c0c4cc;
}
.product-name {
  font-size: 13px;
  color: #303133;
}
.muted {
  font-size: 12px;
  color: #909399;
}
.ml6 {
  margin-left: 6px;
}
.pager {
  display: flex;
  justify-content: center;
  margin-top: 16px;
}
.expand {
  padding: 4px 16px;
}
.expand-row {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  padding: 8px 0;
  border-bottom: 1px dashed #ebeef5;
}
.expand-row:last-child {
  border-bottom: none;
}
.expand-title {
  display: flex;
  align-items: center;
  gap: 8px;
}
.order-no {
  font-size: 13px;
  color: #303133;
}
.expand-content {
  display: flex;
  align-items: center;
  gap: 8px;
  margin: 4px 0;
}
.review-text {
  font-size: 13px;
  color: #606266;
}
</style>
