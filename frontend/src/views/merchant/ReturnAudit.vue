<template>
  <el-card shadow="never">
    <template #header>退货处理</template>

    <el-empty v-if="returns.length === 0" description="暂无退货申请" />

    <div v-for="r in returns" :key="r.id" class="return-card">
      <div class="return-head">
        <span>退货单号：{{ r.id }}</span>
        <el-tag :type="statusType(r.status)">{{ statusText(r.status) }}</el-tag>
      </div>
      <div class="return-body">
        <p>退货原因：{{ r.reason }}</p>
        <p class="time">申请时间：{{ r.applyTime }}</p>
      </div>
      <div v-if="r.status === 0" class="return-actions">
        <el-button type="success" size="small" @click="handleAudit(r, true)">同意退款</el-button>
        <el-button type="danger" size="small" @click="handleAudit(r, false)">拒绝</el-button>
      </div>
    </div>

    <!-- 审核备注弹窗 -->
    <el-dialog v-model="auditVisible" title="退货审核" width="420px">
      <el-input v-model="auditRemark" type="textarea" :rows="3" placeholder="审核备注（可选）" />
      <template #footer>
        <el-button @click="auditVisible = false">取消</el-button>
        <el-button :type="auditApprove ? 'success' : 'danger'" @click="confirmAudit">确认</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import request from '@/api/request'
import { auditReturn } from '@/api/return'
import { triggerBadgeRefresh } from '@/utils/refresh'

const returns = ref([])
const auditVisible = ref(false)
const auditApprove = ref(true)
const auditRemark = ref('')
const currentReturnId = ref(null)

const STATUS = { 0: '待审核', 1: '已通过', 2: '已拒绝' }
function statusText(s) { return STATUS[s] || '未知' }
function statusType(s) {
  return { 0: 'warning', 1: 'success', 2: 'danger' }[s] || 'info'
}

// 加载商家待处理退货申请（后端 Controller 待补，按 RESTful 风格对接 /merchant/returns）
async function loadReturns() {
  const data = await request({ url: '/merchant/returns', method: 'get', params: { page: 1, size: 50 } })
  returns.value = data.records || []
}

function handleAudit(row, approve) {
  currentReturnId.value = row.id
  auditApprove.value = approve
  auditRemark.value = ''
  auditVisible.value = true
}

// 提交退货审核（同意则退款给买家钱包）
async function confirmAudit() {
  await auditReturn(currentReturnId.value, { approve: auditApprove.value, remark: auditRemark.value })
  ElMessage.success('审核完成')
  auditVisible.value = false
  // 待审核退货数量减少，刷新红点并重拉列表
  triggerBadgeRefresh()
  await loadReturns()
}

onMounted(loadReturns)
</script>

<style scoped>
.return-card {
  border: 1px solid #ebeef5;
  border-radius: 6px;
  padding: 12px;
  margin-bottom: 12px;
}
.return-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding-bottom: 8px;
  border-bottom: 1px solid #f0f2f5;
}
.return-body {
  padding: 8px 0;
  color: #606266;
}
.time {
  font-size: 12px;
  color: #909399;
}
.return-actions {
  display: flex;
  gap: 8px;
}
</style>
