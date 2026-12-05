<template>
  <div class="dashboard" v-loading="loading">
    <!-- 处罚状态提示：封禁到期时间 / 暂停营业 -->
    <el-alert
      v-if="punishment.banned"
      class="punish-alert"
      type="error"
      :closable="false"
      show-icon
      :title="`账号处于封禁期（至 ${formatTime(punishment.banUntil)}），期间可登录处理订单与退货，但不能发布新商品${punishment.banReason ? '；原因：' + punishment.banReason : ''}`"
    />
    <el-alert
      v-if="punishment.shopClosed"
      class="punish-alert"
      type="warning"
      :closable="false"
      show-icon
      :title="`店铺已暂停营业，前台店铺与商品暂不可见，期间可处理订单与退货${punishment.closeReason ? '；原因：' + punishment.closeReason : ''}`"
    />

    <el-card v-if="data.shop" shadow="never" class="shop-head">
      <div class="head-row">
        <div>
          <div class="shop-title">
            {{ shopName }}
            <el-tag size="small" type="success" effect="plain">L{{ data.shop?.level }}</el-tag>
          </div>
          <div class="shop-sub">
            商家ID {{ formatMerchantId(userStore.userId) }}
            <span v-if="data.feeRate !== null && data.feeRate !== undefined"> · 当前费率 {{ percent(data.feeRate) }}</span>
            <span v-if="data.shop?.createTime"> · 开店于 {{ formatDate(data.shop.createTime) }}</span>
          </div>
        </div>
        <el-button @click="$router.push('/merchant/products')">管理商品</el-button>
      </div>

      <el-row :gutter="12" class="stat-row">
        <el-col :xs="12" :sm="8" :md="3">
          <div class="stat"><div class="label">在售商品</div><div class="value">{{ data.shop?.productCount || 0 }}</div></div>
        </el-col>
        <el-col :xs="12" :sm="8" :md="3">
          <div class="stat"><div class="label">总库存</div><div class="value">{{ data.shop?.totalStock || 0 }}</div></div>
        </el-col>
        <el-col :xs="12" :sm="8" :md="3">
          <div class="stat"><div class="label">累计销量</div><div class="value">{{ data.shop?.totalSales || 0 }}</div></div>
        </el-col>
        <el-col :xs="12" :sm="8" :md="3">
          <div class="stat">
            <div class="label">商品评价</div>
            <div class="value">
              {{ data.shop?.productReviewCount || 0 }} 条
              <span v-if="data.productAvgRating" class="sub">{{ data.productAvgRating }} 分</span>
            </div>
          </div>
        </el-col>
        <el-col :xs="12" :sm="8" :md="3">
          <div class="stat">
            <div class="label">店铺评价</div>
            <div class="value">
              {{ data.shop?.reviewCount || 0 }} 条
              <span v-if="data.shopAvgRating" class="sub">{{ data.shopAvgRating }} 分</span>
            </div>
          </div>
        </el-col>
        <el-col :xs="12" :sm="8" :md="3">
          <div class="stat"><div class="label">待审核 / 已下架</div><div class="value">{{ data.pendingCount || 0 }} / {{ data.offShelfCount || 0 }}</div></div>
        </el-col>
        <el-col :xs="12" :sm="8" :md="3">
          <div class="stat">
            <div class="label">店铺好评率</div>
            <div class="value">{{ data.shop?.goodRate !== null && data.shop?.goodRate !== undefined ? data.shop.goodRate + '%' : '暂无' }}</div>
          </div>
        </el-col>
      </el-row>
    </el-card>

    <el-card v-if="data.shop" shadow="never" class="section">
      <template #header>
        <div class="section-head">
          <span>商品经营明细（{{ data.products?.length || 0 }}）</span>
          <span class="muted">库存、历史销量与买家评价一表掌握</span>
        </div>
      </template>
      <el-empty v-if="!data.products || data.products.length === 0" description="还没有商品，先去发布吧" />
      <el-table v-else :data="data.products" border>
        <el-table-column label="商品" min-width="220">
          <template #default="{ row }">
            <div class="product-cell">
              <el-image v-if="row.coverImage" :src="row.coverImage" fit="cover" class="thumb" />
              <div v-else class="thumb thumb-empty"><el-icon><Goods /></el-icon></div>
              <div>
                <div class="pname">{{ row.name }}</div>
                <div class="muted">商品ID {{ row.id }}</div>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="售价" width="110">
          <template #default="{ row }">￥{{ row.price }}</template>
        </el-table-column>
        <el-table-column prop="stock" label="库存" width="90" />
        <el-table-column prop="salesCount" label="历史销量" width="100" />
        <el-table-column label="商品评价" width="150">
          <template #default="{ row }">
            <span v-if="row.reviewCount > 0">{{ row.reviewCount }} 条 · {{ row.avgRating }} 分</span>
            <span v-else class="muted">暂无</span>
          </template>
        </el-table-column>
        <el-table-column label="好评率" width="100">
          <template #default="{ row }">{{ row.reviewCount > 0 ? row.goodRate + '%' : '-' }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag size="small" :type="statusType(row.status)">{{ statusText(row.status) }}</el-tag>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-card v-if="data.shop" shadow="never" class="section">
      <template #header>买家评价</template>
      <el-tabs v-model="reviewTab">
        <el-tab-pane :label="`商品评价（${data.shop?.productReviewCount || 0}）`" name="product">
          <el-empty v-if="!data.productReviews || data.productReviews.length === 0" description="暂无商品评价" :image-size="60" />
          <div v-for="r in data.productReviews" :key="r.id" class="review-row">
            <div class="review-head">
              <el-avatar :size="22" :src="r.userAvatar || undefined">{{ (r.userNickname || '匿').slice(0, 1) }}</el-avatar>
              <span class="review-user">{{ r.userNickname || '匿名用户' }}</span>
              <el-tag size="small" effect="plain">{{ r.productName || '商品' }}</el-tag>
              <el-rate :model-value="r.rating" disabled size="small" />
              <span class="review-time">{{ formatTime(r.createTime) }}</span>
            </div>
            <p class="review-text">{{ r.content || '该用户未填写评价内容' }}</p>
          </div>
        </el-tab-pane>
        <el-tab-pane :label="`店铺评价（${data.shop?.reviewCount || 0}）`" name="shop">
          <el-empty v-if="!data.shopReviews || data.shopReviews.length === 0" description="暂无店铺评价" :image-size="60" />
          <div v-for="r in data.shopReviews" :key="r.id" class="review-row">
            <div class="review-head">
              <el-avatar :size="22" :src="r.userAvatar || undefined">{{ (r.userNickname || '匿').slice(0, 1) }}</el-avatar>
              <span class="review-user">{{ r.userNickname || '匿名用户' }}</span>
              <el-rate :model-value="r.rating" disabled size="small" />
              <span class="review-time">{{ formatTime(r.createTime) }}</span>
            </div>
            <p class="review-text">{{ r.content || '该用户未填写评价内容' }}</p>
          </div>
        </el-tab-pane>
      </el-tabs>
    </el-card>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { getMerchantDashboard, getMerchantPunishmentStatus } from '@/api/shop'
import { useUserStore } from '@/store/user'
import { formatMerchantId, merchantShopName } from '@/utils/identity'

const userStore = useUserStore()
const data = ref({ shop: null, products: [], productReviews: [], shopReviews: [] })
const loading = ref(false)
const punishment = ref({ banned: false, banUntil: null, banReason: null, shopClosed: false, closeReason: null })
const reviewTab = ref('product')
const shopName = computed(() => data.value.shop
  ? merchantShopName(data.value.shop.shopName, data.value.shop.merchantName)
  : '我的店铺')

const STATUS = { 0: '创建', 1: '待审核', 2: '已发布', 3: '锁定', 4: '已售出', 5: '已下架' }
function statusText(s) { return STATUS[s] || '未知' }
function statusType(s) {
  if (s === 2) return 'success'
  if (s === 1) return 'warning'
  if (s === 5) return 'info'
  return 'info'
}

function percent(rate) {
  return (Number(rate) * 100).toFixed(2) + '%'
}

function formatTime(time) {
  return time ? String(time).replace('T', ' ').slice(0, 19) : ''
}

function formatDate(time) {
  return time ? String(time).replace('T', ' ').slice(0, 10) : ''
}

onMounted(async () => {
  loading.value = true
  loadPunishmentStatus()
  try {
    data.value = await getMerchantDashboard()
  } catch (e) {
    ElMessage.error('加载店铺数据失败')
  } finally {
    loading.value = false
  }
})

// 处罚状态失败静默，不影响工作台主体数据
async function loadPunishmentStatus() {
  try {
    punishment.value = (await getMerchantPunishmentStatus()) || punishment.value
  } catch (e) {
    // 忽略
  }
}
</script>

<style scoped>
.dashboard {
  max-width: 1200px;
  margin: 0 auto;
}
.shop-head {
  margin-bottom: 16px;
}
.punish-alert {
  margin-bottom: 12px;
}
.head-row {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
}
.shop-title {
  font-size: 20px;
  font-weight: bold;
  display: flex;
  align-items: center;
  gap: 8px;
}
.shop-sub {
  margin-top: 6px;
  font-size: 12px;
  color: #909399;
}
.stat-row {
  margin-top: 16px;
}
.stat {
  background: #f7f8fa;
  border-radius: 6px;
  padding: 10px 12px;
  text-align: center;
}
.stat .label {
  font-size: 12px;
  color: #909399;
}
.stat .value {
  margin-top: 4px;
  font-size: 16px;
  font-weight: bold;
  color: #303133;
}
.stat .sub {
  font-size: 12px;
  font-weight: normal;
  color: #909399;
}
.section {
  margin-bottom: 16px;
}
.section-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.product-cell {
  display: flex;
  align-items: center;
  gap: 10px;
}
.thumb {
  width: 44px;
  height: 44px;
  border-radius: 4px;
  flex-shrink: 0;
}
.thumb-empty {
  display: flex;
  align-items: center;
  justify-content: center;
  background: #f5f7fa;
  color: #c0c4cc;
}
.pname {
  font-size: 13px;
}
.review-row {
  padding: 8px 0;
  border-top: 1px solid #f0f2f5;
}
.review-head {
  display: flex;
  align-items: center;
  gap: 8px;
}
.review-user {
  font-size: 13px;
  color: #303133;
}
.review-time {
  margin-left: auto;
  font-size: 12px;
  color: #c0c4cc;
}
.review-text {
  margin: 6px 0 0;
  font-size: 13px;
  color: #606266;
}
.muted {
  font-size: 12px;
  color: #909399;
}
</style>
