<template>
  <el-card shadow="never">
    <template #header>
      <div class="page-head">
        <span>买家黑名单</span>
        <div class="filters">
          <el-input v-model="keyword" placeholder="买家账号 / 姓名 / 用户ID" clearable style="width: 220px" @keyup.enter="loadList(1)" />
          <el-button @click="loadList(1)">查询</el-button>
          <el-button type="danger" @click="openAdd">拉黑买家</el-button>
        </div>
      </div>
    </template>

    <el-empty v-if="!loading && list.length === 0" description="暂无拉黑记录" />

    <el-table v-else :data="list" border v-loading="loading">
      <el-table-column label="买家" min-width="160">
        <template #default="{ row }">
          <div>{{ row.name || row.username || ('用户 #' + row.userId) }}</div>
          <div class="muted">U{{ row.userId }} · {{ row.username }}</div>
        </template>
      </el-table-column>
      <el-table-column label="买家好评率" width="120">
        <template #default="{ row }">{{ row.buyerGoodRate ?? '-' }}%</template>
      </el-table-column>
      <el-table-column prop="reason" label="拉黑原因" min-width="160" show-overflow-tooltip />
      <el-table-column label="期限" width="170">
        <template #default="{ row }">
          <el-tag v-if="!row.endTime" type="danger" size="small">永久</el-tag>
          <span v-else>至 {{ formatTime(row.endTime) }}</span>
        </template>
      </el-table-column>
      <el-table-column label="拉黑时间" width="170">
        <template #default="{ row }">{{ formatTime(row.startTime) }}</template>
      </el-table-column>
      <el-table-column prop="operatorName" label="操作人" width="120" />
      <el-table-column label="操作" width="100" fixed="right">
        <template #default="{ row }">
          <el-button type="success" size="small" @click="handleRevoke(row)">解除</el-button>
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
        @current-change="loadList"
      />
    </div>

    <el-dialog v-model="addVisible" title="拉黑买家" width="460px">
      <el-form label-width="90px">
        <el-form-item label="买家ID">
          <el-input v-model="form.userId" placeholder="填写买家用户ID（U后面的数字）" />
        </el-form-item>
        <el-form-item label="拉黑原因">
          <el-input v-model="form.reason" type="textarea" :rows="3" maxlength="255" show-word-limit placeholder="如：多次恶意议价" />
        </el-form-item>
        <el-form-item label="期限">
          <el-select v-model="form.days" style="width: 160px">
            <el-option label="永久" :value="0" />
            <el-option label="30 天" :value="30" />
            <el-option label="90 天" :value="90" />
          </el-select>
        </el-form-item>
        <el-alert
          type="info"
          :closable="false"
          show-icon
          title="被拉黑买家仍可浏览商品与处理已有订单，但不能向本店加购、议价或下单"
        />
      </el-form>
      <template #footer>
        <el-button @click="addVisible = false">取消</el-button>
        <el-button type="danger" :loading="submitting" @click="submitAdd">确认拉黑</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { listMerchantBlacklist, blacklistBuyer, revokeBuyerBlacklist } from '@/api/shop'

const list = ref([])
const loading = ref(false)
const keyword = ref('')
const page = ref(1)
const pageSize = 10
const total = ref(0)

const addVisible = ref(false)
const submitting = ref(false)
const form = reactive({ userId: '', reason: '', days: 0 })

function formatTime(t) {
  return t ? String(t).replace('T', ' ').slice(0, 19) : ''
}

async function loadList(p) {
  if (p) page.value = p
  loading.value = true
  try {
    const data = await listMerchantBlacklist({ keyword: keyword.value || undefined, page: page.value, size: pageSize })
    list.value = data.records || []
    total.value = data.total || 0
  } finally {
    loading.value = false
  }
}

function openAdd() {
  form.userId = ''
  form.reason = ''
  form.days = 0
  addVisible.value = true
}

async function submitAdd() {
  const userId = Number(form.userId)
  if (!userId) {
    ElMessage.warning('请填写正确的买家ID')
    return
  }
  submitting.value = true
  try {
    await blacklistBuyer({ userId, reason: form.reason || null, days: form.days > 0 ? form.days : null })
    ElMessage.success('已拉黑该买家')
    addVisible.value = false
    await loadList(1)
  } finally {
    submitting.value = false
  }
}

async function handleRevoke(row) {
  await ElMessageBox.confirm(`确定解除对买家「${row.name || row.username || row.userId}」的拉黑吗？`, '提示', { type: 'warning' })
  await revokeBuyerBlacklist(row.id)
  ElMessage.success('已解除拉黑')
  await loadList()
}

onMounted(() => loadList(1))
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
.pager {
  display: flex;
  justify-content: center;
  margin-top: 12px;
}
</style>
