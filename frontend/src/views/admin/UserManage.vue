<template>
  <el-card shadow="never">
    <template #header>用户管理</template>

    <div class="toolbar">
      <el-input
        v-model="query.keyword"
        placeholder="账号 / 姓名 / 手机号"
        clearable
        style="width: 220px"
        @keyup.enter="handleSearch"
      />
      <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 140px">
        <el-option label="待审核" :value="0" />
        <el-option label="正常" :value="1" />
        <el-option label="已拒绝" :value="2" />
        <el-option label="已封禁" :value="3" />
      </el-select>
      <el-button type="primary" @click="handleSearch">查询</el-button>
      <el-button @click="handleReset">重置</el-button>
    </div>

    <el-table v-loading="loading" :data="users" border empty-text="暂无用户">
      <el-table-column label="用户ID（U）" width="110">
        <template #default="{ row }">{{ formatUserId(row.id) }}</template>
      </el-table-column>
      <el-table-column prop="username" label="账号" width="130" show-overflow-tooltip />
      <el-table-column prop="name" label="姓名" width="100" show-overflow-tooltip />
      <el-table-column prop="phone" label="手机号" width="130" />
      <el-table-column prop="email" label="邮箱" min-width="150" show-overflow-tooltip />
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="statusType(row.status)">{{ statusText(row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="平台购买权限" width="110">
        <template #default="{ row }">
          <el-tag v-if="isPlatformBlocked(row.id)" type="danger" effect="plain">已限制购买</el-tag>
          <span v-else class="muted">正常</span>
        </template>
      </el-table-column>
      <el-table-column label="注册时间" width="170">
        <template #default="{ row }">{{ row.createTime || '-' }}</template>
      </el-table-column>
      <el-table-column label="操作" width="380" fixed="right">
        <template #default="{ row }">
          <el-button type="primary" link size="small" @click="openDetail(row)">详情</el-button>
          <el-button type="primary" link size="small" @click="openEdit(row)">编辑</el-button>
          <el-button
            v-if="row.status !== 3"
            type="danger"
            link
            size="small"
            @click="handleBan(row, true)"
          >
            封禁
          </el-button>
          <el-button v-else type="success" link size="small" @click="handleBan(row, false)">解封</el-button>
          <el-button
            v-if="!isPlatformBlocked(row.id)"
            type="warning"
            link
            size="small"
            @click="handlePlatformBlacklist(row, true)"
          >
            限制购买
          </el-button>
          <el-button
            v-else
            type="success"
            link
            size="small"
            @click="handlePlatformBlacklist(row, false)"
          >
            解除限制
          </el-button>
          <el-button type="danger" link size="small" @click="handleDelete(row)">注销</el-button>
        </template>
      </el-table-column>
    </el-table>

    <div class="pager">
      <el-pagination
        v-model:current-page="query.page"
        v-model:page-size="query.size"
        :page-sizes="[10, 20, 50]"
        :total="total"
        layout="total, sizes, prev, pager, next"
        @size-change="loadUsers"
        @current-change="loadUsers"
      />
    </div>

    <!-- 详情 -->
    <el-dialog v-model="detailVisible" title="用户详情" width="680px">
      <el-descriptions v-if="detail" :column="2" border>
        <el-descriptions-item label="用户ID">{{ formatUserId(detail.id) }}</el-descriptions-item>
        <el-descriptions-item label="账号">{{ detail.username }}</el-descriptions-item>
        <el-descriptions-item label="姓名">{{ detail.name }}</el-descriptions-item>
        <el-descriptions-item label="手机号">{{ detail.phone || '-' }}</el-descriptions-item>
        <el-descriptions-item label="邮箱">{{ detail.email || '-' }}</el-descriptions-item>
        <el-descriptions-item label="城市">{{ detail.city || '-' }}</el-descriptions-item>
        <el-descriptions-item label="性别">{{ genderText(detail.gender) }}</el-descriptions-item>
        <el-descriptions-item label="状态">
          <el-tag :type="statusType(detail.status)">{{ statusText(detail.status) }}</el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="买家好评率">{{ detail.buyerGoodRate ?? '-' }}%</el-descriptions-item>
        <el-descriptions-item label="注册时间">{{ detail.createTime || '-' }}</el-descriptions-item>
        <el-descriptions-item label="银行卡">{{ detail.bankAccount || '-' }}</el-descriptions-item>
        <el-descriptions-item label="平台购买权限">
          <el-tag v-if="detail.platformBlocked" type="danger" effect="plain">已限制购买</el-tag>
          <span v-else>正常</span>
        </el-descriptions-item>
        <el-descriptions-item label="钱包余额">￥{{ detail.walletBalance ?? '0.00' }}</el-descriptions-item>
        <el-descriptions-item label="积分">{{ detail.points ?? 0 }}</el-descriptions-item>
        <el-descriptions-item label="订单数">{{ detail.orderCount ?? 0 }}</el-descriptions-item>
        <el-descriptions-item label="评价数">{{ detail.reviewCount ?? 0 }}</el-descriptions-item>
      </el-descriptions>
    </el-dialog>

    <!-- 编辑 -->
    <el-dialog v-model="editVisible" title="编辑用户资料" width="480px">
      <el-form ref="editFormRef" :model="editForm" :rules="editRules" label-width="80px">
        <el-form-item label="姓名" prop="name">
          <el-input v-model="editForm.name" maxlength="50" />
        </el-form-item>
        <el-form-item label="手机号" prop="phone">
          <el-input v-model="editForm.phone" maxlength="11" />
        </el-form-item>
        <el-form-item label="邮箱" prop="email">
          <el-input v-model="editForm.email" maxlength="100" />
        </el-form-item>
        <el-form-item label="城市" prop="city">
          <el-input v-model="editForm.city" maxlength="50" />
        </el-form-item>
        <el-form-item label="性别" prop="gender">
          <el-select v-model="editForm.gender" placeholder="请选择" style="width: 100%">
            <el-option label="未知" :value="0" />
            <el-option label="男" :value="1" />
            <el-option label="女" :value="2" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitEdit">保存</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  listUsers,
  getUserDetail,
  updateUser,
  deleteUser,
  banUser,
  listPlatformBlacklistIds,
  blacklistUserPlatform,
  revokeUserPlatformBlacklist
} from '@/api/admin'
import { formatUserId } from '@/utils/identity'
import { triggerBadgeRefresh } from '@/utils/refresh'

const users = ref([])
const total = ref(0)
const loading = ref(false)
// 平台级被限制购买的买家ID（与封禁 status=3 相互独立）
const platformBlockedIds = ref([])

const query = reactive({ keyword: '', status: null, page: 1, size: 10 })

// 注册状态：0待审核 1审核通过 2拒绝 3封禁
const STATUS = { 0: '待审核', 1: '正常', 2: '已拒绝', 3: '已封禁' }
function statusText(s) { return STATUS[s] || '未知' }
function statusType(s) {
  return { 0: 'warning', 1: 'success', 2: 'info', 3: 'danger' }[s] || 'info'
}
function genderText(g) { return { 0: '未知', 1: '男', 2: '女' }[g] || '未知' }

async function loadUsers() {
  loading.value = true
  try {
    const data = await listUsers({
      keyword: query.keyword || undefined,
      status: query.status === null || query.status === '' ? undefined : query.status,
      page: query.page,
      size: query.size
    })
    users.value = data.records || []
    total.value = Number(data.total || 0)
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  query.page = 1
  loadUsers()
}

function handleReset() {
  query.keyword = ''
  query.status = null
  query.page = 1
  loadUsers()
}

function isPlatformBlocked(id) {
  return platformBlockedIds.value.includes(Number(id))
}

async function loadPlatformBlocked() {
  try {
    const ids = await listPlatformBlacklistIds()
    platformBlockedIds.value = (ids || []).map(Number)
  } catch (e) {
    platformBlockedIds.value = []
  }
}

// ---------- 详情 ----------
const detailVisible = ref(false)
const detail = ref(null)
async function openDetail(row) {
  detail.value = await getUserDetail(row.id)
  detailVisible.value = true
}

// ---------- 编辑 ----------
const editVisible = ref(false)
const saving = ref(false)
const editFormRef = ref(null)
const editForm = reactive({ id: null, name: '', phone: '', email: '', city: '', gender: 0 })
const editRules = {
  name: [{ required: true, message: '请输入姓名', trigger: 'blur' }],
  phone: [
    { required: true, message: '请输入手机号', trigger: 'blur' },
    { pattern: /^1[3-9]\d{9}$/, message: '手机号格式不正确', trigger: 'blur' }
  ],
  email: [{ type: 'email', message: '邮箱格式不正确', trigger: 'blur' }]
}

function openEdit(row) {
  editForm.id = row.id
  editForm.name = row.name || ''
  editForm.phone = row.phone || ''
  editForm.email = row.email || ''
  editForm.city = row.city || ''
  editForm.gender = row.gender ?? 0
  editVisible.value = true
}

async function submitEdit() {
  if (!editFormRef.value) return
  await editFormRef.value.validate()
  saving.value = true
  try {
    await updateUser(editForm.id, {
      name: editForm.name,
      phone: editForm.phone,
      email: editForm.email || null,
      city: editForm.city || null,
      gender: editForm.gender
    })
    ElMessage.success('资料已更新')
    editVisible.value = false
    await loadUsers()
  } finally {
    saving.value = false
  }
}

// ---------- 注销 ----------
async function handleDelete(row) {
  let reason = ''
  try {
    const res = await ElMessageBox.prompt(
      `确定注销用户「${row.username}」吗？注销后账号与手机号将匿名化，订单与评价保留以便追溯。`,
      '注销用户',
      {
        confirmButtonText: '确认注销',
        cancelButtonText: '取消',
        inputPlaceholder: '注销原因（可选）',
        type: 'warning'
      }
    )
    reason = res.value || ''
  } catch (e) {
    return
  }
  await deleteUser(row.id, reason)
  ElMessage.success('用户已注销')
  triggerBadgeRefresh()
  await loadUsers()
  await loadPlatformBlocked()
}

// ---------- 封禁/解封 ----------
async function handleBan(row, banned) {
  await ElMessageBox.confirm(
    `确定${banned ? '封禁' : '解封'}用户「${row.username}」吗？解封将恢复封禁前的审核状态。`,
    '提示',
    { type: 'warning' }
  )
  await banUser(row.id, banned)
  ElMessage.success(banned ? '已封禁' : '已解封')
  triggerBadgeRefresh()
  await loadUsers()
}

// ---------- 平台级购买限制 ----------
async function handlePlatformBlacklist(row, blocked) {
  if (blocked) {
    let reason = ''
    try {
      const res = await ElMessageBox.prompt(
        `确定限制用户「${row.username}」在平台购买吗？限制后仍可登录、确认收货、退货与评价，但不能加购、议价或下单。`,
        '限制购买',
        {
          confirmButtonText: '确认限制',
          cancelButtonText: '取消',
          inputPlaceholder: '限制原因（可选）'
        }
      )
      reason = res.value || ''
    } catch (e) {
      return
    }
    await blacklistUserPlatform(row.id, { userId: row.id, reason: reason || null, days: null })
    ElMessage.success('已限制该用户购买')
  } else {
    await ElMessageBox.confirm(`确定解除对用户「${row.username}」的平台购买限制吗？`, '提示', { type: 'warning' })
    await revokeUserPlatformBlacklist(row.id)
    ElMessage.success('已解除购买限制')
  }
  await loadPlatformBlocked()
}

onMounted(() => {
  loadUsers()
  loadPlatformBlocked()
})
</script>

<style scoped>
.toolbar {
  display: flex;
  gap: 10px;
  margin-bottom: 14px;
}
.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 14px;
}
.muted {
  font-size: 12px;
  color: #909399;
}
</style>
