<template>
  <el-card shadow="never">
    <template #header>待审核用户</template>

    <el-empty v-if="users.length === 0" description="暂无待审核用户" />

    <el-table v-else :data="users" border>
      <el-table-column label="用户ID（U）" width="110">
        <template #default="{ row }">{{ formatUserId(row.id) }}</template>
      </el-table-column>
      <el-table-column prop="username" label="账号" width="120" />
      <el-table-column prop="name" label="姓名" width="100" />
      <el-table-column prop="phone" label="手机号" width="140" />
      <el-table-column prop="email" label="邮箱" min-width="140" />
      <el-table-column prop="city" label="城市" width="100" />
      <el-table-column label="操作" width="180">
        <template #default="{ row }">
          <el-button type="success" size="small" @click="openAudit(row, true)">通过</el-button>
          <el-button type="danger" size="small" @click="openAudit(row, false)">驳回</el-button>
        </template>
      </el-table-column>
    </el-table>

    <!-- 审核弹窗 -->
    <el-dialog v-model="auditVisible" title="审核用户" width="420px">
      <el-input v-model="auditRemark" type="textarea" :rows="3" placeholder="审核备注（可选）" />
      <template #footer>
        <el-button @click="auditVisible = false">取消</el-button>
        <el-button :type="auditPass ? 'success' : 'danger'" @click="confirmAudit">确认</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { listPendingUsers, auditUser } from '@/api/admin'
import { formatUserId } from '@/utils/identity'
import { triggerBadgeRefresh } from '@/utils/refresh'

const users = ref([])
const auditVisible = ref(false)
const auditPass = ref(true)
const auditRemark = ref('')
const currentId = ref(null)

// 加载待审核用户（后端查询接口待补，按文档对接 status=0）
async function loadUsers() {
  const data = await listPendingUsers({ page: 1, size: 50 })
  users.value = data.records || []
}

function openAudit(row, pass) {
  currentId.value = row.id
  auditPass.value = pass
  auditRemark.value = ''
  auditVisible.value = true
}

// 提交审核（通过后用户方可登录）
async function confirmAudit() {
  await auditUser(currentId.value, { pass: auditPass.value, remark: auditRemark.value })
  ElMessage.success(auditPass.value ? '已通过' : '已驳回')
  auditVisible.value = false
  // 待审核人数减少，刷新红点并重拉列表
  triggerBadgeRefresh()
  await loadUsers()
}

onMounted(loadUsers)
</script>
