<template>
  <el-card shadow="never">
    <template #header>
      <div class="page-head">
        <span>商家管理</span>
        <div class="filters">
          <el-input v-model="keyword" placeholder="店铺名 / 账号 / 商家ID" clearable style="width: 220px" />
          <el-select v-model="statusFilter" style="width: 150px">
            <el-option label="全部商家" value="" />
            <el-option label="正常营业" value="normal" />
            <el-option label="暂停营业" value="closed" />
            <el-option label="封禁中" value="banned" />
          </el-select>
          <el-button @click="loadMerchants">刷新</el-button>
        </div>
      </div>
    </template>

    <el-empty v-if="!loading && filtered.length === 0" description="暂无符合条件的商家" />

    <el-table v-else :data="filtered" border v-loading="loading">
      <el-table-column label="商家ID（M）" width="110">
        <template #default="{ row }">{{ formatMerchantId(row.id) }}</template>
      </el-table-column>
      <el-table-column prop="shopName" label="店铺名" min-width="140" />
      <el-table-column prop="username" label="账号" width="120" />
      <el-table-column prop="name" label="姓名" width="90" />
      <el-table-column prop="level" label="等级" width="70">
        <template #default="{ row }">L{{ row.level }}</template>
      </el-table-column>
      <el-table-column label="店铺状态" width="110">
        <template #default="{ row }">
          <el-tag v-if="row.status !== 1" type="info">{{ merchantStatusText(row.status) }}</el-tag>
          <el-tag v-else-if="row.shopClosed === 1" type="warning">暂停营业</el-tag>
          <el-tag v-else type="success">正常营业</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="限时封禁" width="180">
        <template #default="{ row }">
          <el-tag v-if="isBanned(row)" type="danger">封禁至 {{ formatTime(row.banUntil) }}</el-tag>
          <span v-else class="muted">未封禁</span>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="300">
        <template #default="{ row }">
          <el-button
            size="small"
            type="danger"
            :disabled="row.status !== 1"
            @click="openPunish(row, 1)"
          >限时封禁</el-button>
          <el-button
            size="small"
            type="warning"
            :disabled="row.status !== 1 || row.shopClosed === 1"
            @click="openPunish(row, 2)"
          >关店下架</el-button>
          <el-button
            v-if="isBanned(row)"
            size="small"
            type="success"
            @click="handleRevoke(row, 1)"
          >解除封禁</el-button>
          <el-button
            v-if="row.shopClosed === 1"
            size="small"
            type="success"
            @click="handleRevoke(row, 2)"
          >恢复营业</el-button>
          <el-button size="small" @click="openHistory(row)">处罚记录</el-button>
        </template>
      </el-table-column>
    </el-table>

    <div class="pager" v-if="total > 0">
      <el-pagination
        background
        layout="prev, pager, next, total"
        :total="total"
        :page-size="pageSize"
        :current-page="page"
        @current-change="handlePageChange"
      />
    </div>

    <!-- 处罚弹窗 -->
    <el-dialog v-model="punishVisible" title="处罚商家" width="480px">
      <el-form label-width="90px">
        <el-form-item label="商家">
          {{ current?.shopName }}（{{ formatMerchantId(current?.id) }}）
        </el-form-item>
        <el-form-item label="处罚类型">
          <el-radio-group v-model="form.type">
            <el-radio :label="1">限时封禁</el-radio>
            <el-radio :label="2">关店下架</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item v-if="form.type === 1" label="封禁天数">
          <el-input-number v-model="form.days" :min="1" :max="365" />
          <span class="tip">封禁期内再罚会在原截止时间上顺延</span>
        </el-form-item>
        <el-form-item label="处罚原因">
          <el-input
            v-model="form.reason"
            type="textarea"
            :rows="3"
            maxlength="200"
            show-word-limit
            placeholder="如：多次发布违规商品"
          />
        </el-form-item>
        <el-alert
          v-if="form.type === 2"
          type="warning"
          :closable="false"
          show-icon
          title="关店后前台店铺与商品不可见，已发布商品会被下架；解除后商品需商家手动重新上架"
        />
        <el-alert
          v-else
          type="info"
          :closable="false"
          show-icon
          title="封禁期间商家仍可登录处理订单与退货，仅不能发布新商品"
        />
      </el-form>
      <template #footer>
        <el-button @click="punishVisible = false">取消</el-button>
        <el-button type="danger" :loading="submitting" @click="submitPunish">确认处罚</el-button>
      </template>
    </el-dialog>

    <!-- 处罚记录 -->
    <el-dialog v-model="historyVisible" title="处罚记录" width="760px">
      <el-empty v-if="!historyLoading && history.length === 0" description="暂无处罚记录" :image-size="60" />
      <el-table v-else :data="history" border v-loading="historyLoading" size="small">
        <el-table-column label="类型" width="100">
          <template #default="{ row }">
            <el-tag :type="row.type === 1 ? 'danger' : 'warning'" size="small">
              {{ row.type === 1 ? '限时封禁' : '关店下架' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="reason" label="原因" min-width="150" show-overflow-tooltip />
        <el-table-column label="开始时间" width="160">
          <template #default="{ row }">{{ formatTime(row.startTime) }}</template>
        </el-table-column>
        <el-table-column label="结束时间" width="160">
          <template #default="{ row }">{{ formatTime(row.endTime) || '—' }}</template>
        </el-table-column>
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="punishStatusType(row.status)" size="small">{{ punishStatusText(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="operatorName" label="操作人" width="110" />
      </el-table>
    </el-dialog>
  </el-card>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { listMerchants, punishMerchant, revokeMerchantPunishment, listMerchantPunishments } from '@/api/admin'
import { formatMerchantId } from '@/utils/identity'

const merchants = ref([])
const loading = ref(false)
const keyword = ref('')
const statusFilter = ref('')
const page = ref(1)
const pageSize = 10
const total = ref(0)

const punishVisible = ref(false)
const submitting = ref(false)
const current = ref(null)
const form = reactive({ type: 1, days: 7, reason: '' })

const historyVisible = ref(false)
const historyLoading = ref(false)
const history = ref([])

function formatTime(time) {
  return time ? String(time).replace('T', ' ').slice(0, 19) : ''
}

function isBanned(row) {
  if (!row || !row.banUntil) return false
  return new Date(String(row.banUntil).replace(' ', 'T')) > new Date()
}

function merchantStatusText(s) {
  return { 0: '待审核', 2: '已拒绝', 3: '已封禁' }[s] || '未知'
}

function punishStatusText(s) {
  return { 1: '生效中', 0: '已解除', 2: '已到期' }[s] || '未知'
}

function punishStatusType(s) {
  return { 1: 'danger', 0: 'info', 2: 'info' }[s] || 'info'
}

const filtered = computed(() => {
  const kw = keyword.value.trim().toLowerCase()
  return merchants.value.filter((m) => {
    if (statusFilter.value === 'normal' && (m.shopClosed === 1 || isBanned(m) || m.status !== 1)) return false
    if (statusFilter.value === 'closed' && m.shopClosed !== 1) return false
    if (statusFilter.value === 'banned' && !isBanned(m)) return false
    if (!kw) return true
    return String(m.id || '').includes(kw)
      || String(m.shopName || '').toLowerCase().includes(kw)
      || String(m.username || '').toLowerCase().includes(kw)
      || String(m.name || '').toLowerCase().includes(kw)
  })
})

async function loadMerchants() {
  loading.value = true
  try {
    const data = await listMerchants({ page: page.value, size: pageSize })
    merchants.value = data.records || []
    total.value = data.total || 0
  } finally {
    loading.value = false
  }
}

function handlePageChange(p) {
  page.value = p
  loadMerchants()
}

function openPunish(row, type) {
  current.value = row
  form.type = type
  form.days = 7
  form.reason = ''
  punishVisible.value = true
}

async function submitPunish() {
  if (form.type === 1 && (!form.days || form.days < 1)) {
    ElMessage.warning('请填写封禁天数')
    return
  }
  submitting.value = true
  try {
    await punishMerchant(current.value.id, {
      type: form.type,
      days: form.type === 1 ? form.days : null,
      reason: form.reason || null
    })
    ElMessage.success(form.type === 1 ? '已执行限时封禁' : '已执行关店下架')
    punishVisible.value = false
    await loadMerchants()
  } finally {
    submitting.value = false
  }
}

async function handleRevoke(row, type) {
  await ElMessageBox.confirm(
    type === 1
      ? `确定提前解除商家「${row.shopName}」的封禁吗？`
      : `确定恢复商家「${row.shopName}」营业吗？已下架商品不会自动上架。`,
    '提示',
    { type: 'warning' }
  )
  await revokeMerchantPunishment(row.id, { type })
  ElMessage.success(type === 1 ? '已解除封禁' : '已恢复营业')
  await loadMerchants()
}

async function openHistory(row) {
  current.value = row
  history.value = []
  historyVisible.value = true
  historyLoading.value = true
  try {
    history.value = (await listMerchantPunishments(row.id)) || []
  } finally {
    historyLoading.value = false
  }
}

onMounted(loadMerchants)
</script>

<style scoped>
.page-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
}
.filters {
  display: flex;
  align-items: center;
  gap: 8px;
}
.muted {
  font-size: 12px;
  color: #909399;
}
.tip {
  margin-left: 8px;
  font-size: 12px;
  color: #909399;
}
.pager {
  display: flex;
  justify-content: center;
  margin-top: 12px;
}
</style>
