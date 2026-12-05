<template>
  <div>
    <el-card shadow="never">
      <template #header>
        <div class="header-row">
          <span>议价处理</span>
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
              <div>
                <div class="product-name">{{ row.productName }}</div>
                <div class="product-sub">商品ID {{ row.productId }}</div>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="买家" width="130">
          <template #default="{ row }">{{ row.buyerNickname || '匿名用户' }}</template>
        </el-table-column>
        <el-table-column label="原售价 / 出价" width="130">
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
        <el-table-column label="状态" width="160">
          <template #default="{ row }">
            <el-tag :type="statusType(row.status)">{{ statusText(row.status) }}</el-tag>
            <div v-if="row.status === 0" class="expire-tip">回应截止 {{ formatTime(row.expireTime) }}</div>
            <div v-if="row.status === 1" class="expire-tip">买家下单截止 {{ formatTime(row.expireTime) }}</div>
          </template>
        </el-table-column>
        <el-table-column label="买家留言 / 我的回应" min-width="180">
          <template #default="{ row }">
            <div v-if="row.buyerMessage" class="msg">买家：{{ row.buyerMessage }}</div>
            <div v-if="row.replyMessage" class="msg">我：{{ row.replyMessage }}</div>
            <span v-if="!row.buyerMessage && !row.replyMessage" class="muted">-</span>
          </template>
        </el-table-column>
        <el-table-column label="出价时间" width="170">
          <template #default="{ row }">{{ formatTime(row.createTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="150" fixed="right">
          <template #default="{ row }">
            <template v-if="row.status === 0">
              <el-button type="success" size="small" @click="openReply(row, true)">接受</el-button>
              <el-button type="danger" size="small" @click="openReply(row, false)">拒绝</el-button>
            </template>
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

    <!-- 接受/拒绝弹窗：可填响应备注 -->
    <el-dialog v-model="replyVisible" :title="replyApprove ? '接受报价' : '拒绝报价'" width="420px">
      <p class="reply-tip">
        {{ replyApprove
          ? `接受后按成交价 ￥${current?.offerPrice} 成交，买家需在 24 小时内下单`
          : '拒绝后买家可重新出价' }}
      </p>
      <el-input
        v-model="replyMessage"
        type="textarea"
        :rows="3"
        maxlength="200"
        show-word-limit
        placeholder="回应备注（可选）"
      />
      <template #footer>
        <el-button @click="replyVisible = false">取消</el-button>
        <el-button :type="replyApprove ? 'success' : 'danger'" :loading="submitting" @click="confirmReply">
          确认{{ replyApprove ? '接受' : '拒绝' }}
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { listMerchantBargains, acceptBargain, rejectBargain } from '@/api/bargain'
import { triggerBadgeRefresh } from '@/utils/refresh'

const list = ref([])
const loading = ref(false)
const status = ref('')
const page = ref(1)
const size = 10
const total = ref(0)

const replyVisible = ref(false)
const replyApprove = ref(true)
const replyMessage = ref('')
const submitting = ref(false)
const current = ref(null)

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
    const data = await listMerchantBargains(params)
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

function openReply(row, approve) {
  current.value = row
  replyApprove.value = approve
  replyMessage.value = ''
  replyVisible.value = true
}

async function confirmReply() {
  submitting.value = true
  try {
    if (replyApprove.value) {
      await acceptBargain(current.value.id, { replyMessage: replyMessage.value || undefined })
      ElMessage.success('已接受该报价')
    } else {
      await rejectBargain(current.value.id, { replyMessage: replyMessage.value || undefined })
      ElMessage.success('已拒绝该报价')
    }
    replyVisible.value = false
    // 待回应红点数量变化，刷新后重拉列表
    triggerBadgeRefresh()
    await loadList()
  } finally {
    submitting.value = false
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
.reply-tip {
  margin: 0 0 8px;
  font-size: 13px;
  color: #606266;
}
.pager {
  display: flex;
  justify-content: center;
  margin-top: 16px;
}
</style>
