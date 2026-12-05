<template>
  <el-card shadow="never">
    <template #header>待审核商家</template>

    <el-empty v-if="merchants.length === 0" description="暂无待审核商家" />

    <el-table v-else :data="merchants" border>
      <el-table-column label="商家ID（M）" width="110">
        <template #default="{ row }">{{ formatMerchantId(row.id) }}</template>
      </el-table-column>
      <el-table-column prop="username" label="账号" width="120" />
      <el-table-column prop="name" label="姓名" width="100" />
      <el-table-column prop="shopName" label="店铺名称" min-width="140" />
      <el-table-column prop="phone" label="手机号" width="140" />
      <el-table-column label="营业执照" width="100">
        <template #default="{ row }">
          <el-image
            v-if="row.businessLicenseUrl"
            :src="row.businessLicenseUrl"
            :preview-src-list="[row.businessLicenseUrl]"
            fit="cover"
            style="width: 50px; height: 50px"
          />
          <span v-else>-</span>
        </template>
      </el-table-column>
      <el-table-column label="身份证" width="100">
        <template #default="{ row }">
          <el-image
            v-if="row.idCardUrl"
            :src="row.idCardUrl"
            :preview-src-list="[row.idCardUrl]"
            fit="cover"
            style="width: 50px; height: 50px"
          />
          <span v-else>-</span>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="180">
        <template #default="{ row }">
          <el-button type="success" size="small" @click="openAudit(row, true)">通过</el-button>
          <el-button type="danger" size="small" @click="openAudit(row, false)">驳回</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="auditVisible" title="审核商家" width="420px">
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
import { listPendingMerchants, auditMerchant } from '@/api/admin'
import { formatMerchantId } from '@/utils/identity'
import { triggerBadgeRefresh } from '@/utils/refresh'

const merchants = ref([])
const auditVisible = ref(false)
const auditPass = ref(true)
const auditRemark = ref('')
const currentId = ref(null)

async function loadMerchants() {
  const data = await listPendingMerchants({ page: 1, size: 50 })
  merchants.value = data.records || []
}

function openAudit(row, pass) {
  currentId.value = row.id
  auditPass.value = pass
  auditRemark.value = ''
  auditVisible.value = true
}

async function confirmAudit() {
  await auditMerchant(currentId.value, { pass: auditPass.value, remark: auditRemark.value })
  ElMessage.success(auditPass.value ? '已通过' : '已驳回')
  auditVisible.value = false
  // 待审核商家减少，刷新红点并重拉列表
  triggerBadgeRefresh()
  await loadMerchants()
}

onMounted(loadMerchants)
</script>
