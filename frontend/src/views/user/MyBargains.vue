<template>
  <div>
    <el-card shadow="never">
      <template #header>
        <div class="header-row">
          <span>我的议价</span>
          <el-radio-group v-model="status" size="small" @change="handleFilter">
            <el-radio-button :label="''">全部</el-radio-button>
            <el-radio-button :label="0">待回应</el-radio-button>
            <el-radio-button :label="1">已接受</el-radio-button>
            <el-radio-button :label="2">已拒绝</el-radio-button>
            <el-radio-button :label="3">已过期</el-radio-button>
            <el-radio-button :label="4">已下单</el-radio-button>
          </el-radio-group>
        </div>
      </template>

      <el-empty v-if="!loading && list.length === 0" description="暂无议价记录" />

      <el-table :data="list" v-loading="loading">
        <el-table-column label="商品" min-width="200">
          <template #default="{ row }">
            <div class="product-cell">
              <el-image
                v-if="row.productImage"
                :src="row.productImage"
                fit="cover"
                class="product-thumb"
              >
                <template #error>
                  <div class="thumb-placeholder"><el-icon><Goods /></el-icon></div>
                </template>
              </el-image>
              <div v-else class="product-thumb thumb-placeholder"><el-icon><Goods /></el-icon></div>
              <div class="product-info">
                <div class="product-name">{{ row.productName }}</div>
                <div class="product-sub">商品ID {{ row.productId }}</div>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="商家" min-width="140">
          <template #default="{ row }">
            {{ merchantShopName(row.shopName, row.merchantName) }}
          </template>
        </el-table-column>
        <el-table-column label="原售价 / 我的出价" min-width="150">
          <template #default="{ row }">
            <div class="price-old">￥{{ row.originalPrice }}</div>
            <div class="price-offer">￥{{ row.offerPrice }}</div>
          </template>
        </el-table-column>
        <el-table-column label="成交价" width="100">
          <template #default="{ row }">
            <span v-if="row.agreedPrice" class="price-deal">￥{{ row.agreedPrice }}</span>
            <span v-else class="muted">-</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="150">
          <template #default="{ row }">
            <el-tag :type="statusType(row.status)">{{ statusText(row.status) }}</el-tag>
            <div v-if="row.status === 0" class="expire-tip">回应截止 {{ formatTime(row.expireTime) }}</div>
            <div v-if="row.status === 1" class="expire-tip">下单截止 {{ formatTime(row.expireTime) }}</div>
          </template>
        </el-table-column>
        <el-table-column label="留言 / 商家回应" min-width="180">
          <template #default="{ row }">
            <div v-if="row.buyerMessage" class="msg">我：{{ row.buyerMessage }}</div>
            <div v-if="row.replyMessage" class="msg">商家：{{ row.replyMessage }}</div>
            <span v-if="!row.buyerMessage && !row.replyMessage" class="muted">-</span>
          </template>
        </el-table-column>
        <el-table-column label="出价时间" width="170">
          <template #default="{ row }">{{ formatTime(row.createTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="130" fixed="right">
          <template #default="{ row }">
            <el-button
              v-if="row.status === 1"
              type="primary"
              size="small"
              :loading="orderingId === row.id"
              @click="handleOrder(row)"
            >
              按议价下单
            </el-button>
            <span v-else class="muted">-</span>
          </template>
        </el-table-column>
      </el-table>

      <div class="pager" v-if="total > 0">
        <el-pagination
          background
          layout="prev, pager, next, total"
          :total="total"
          :page-size="size"
          :current-page="page"
          @current-change="handlePageChange"
        />
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { listMyBargains, placeBargainOrder } from '@/api/bargain'
import { merchantShopName } from '@/utils/identity'
import { triggerBadgeRefresh } from '@/utils/refresh'

const router = useRouter()
const list = ref([])
const loading = ref(false)
const status = ref('')
const page = ref(1)
const size = 10
const total = ref(0)
const orderingId = ref(null)

const STATUS = { 0: '待回应', 1: '已接受', 2: '已拒绝', 3: '已过期', 4: '已下单' }
function statusText(s) { return STATUS[s] || '未知' }
function statusType(s) {
  return { 0: 'warning', 1: 'success', 2: 'danger', 3: 'info', 4: 'success' }[s] || 'info'
}
function formatTime(time) {
  return time ? String(time).replace('T', ' ').slice(0, 19) : '-'
}

async function loadList() {
  loading.value = true
  try {
    const params = { page: page.value, size }
    if (status.value !== '') params.status = status.value
    const data = await listMyBargains(params)
    list.value = data.records || []
    total.value = data.total || 0
  } finally {
    loading.value = false
  }
}

function handleFilter() {
  page.value = 1
  loadList()
}

function handlePageChange(p) {
  page.value = p
  loadList()
}

// 按已接受的成交价下单：一次只买 1 件，后端会再次校验有效期与报价状态
async function handleOrder(row) {
  await ElMessageBox.confirm(
    `将按成交价 ￥${row.agreedPrice} 购买 1 件「${row.productName}」，确认下单？`,
    '确认下单',
    { type: 'warning' }
  )
  orderingId.value = row.id
  try {
    await placeBargainOrder(row.id)
    ElMessage.success('下单成功')
    triggerBadgeRefresh()
    router.push('/user/orders')
  } finally {
    orderingId.value = null
  }
}

onMounted(loadList)
</script>

<style scoped>
.header-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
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
.price-old {
  color: #c0c4cc;
  font-size: 12px;
  text-decoration: line-through;
}
.price-offer {
  color: #f56c6c;
  font-weight: bold;
}
.price-deal {
  color: #f56c6c;
  font-weight: bold;
}
.expire-tip {
  margin-top: 4px;
  font-size: 12px;
  color: #909399;
}
.msg {
  font-size: 12px;
  color: #606266;
}
.muted {
  color: #c0c4cc;
}
.pager {
  display: flex;
  justify-content: center;
  margin-top: 16px;
}
</style>
