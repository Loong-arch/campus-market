<template>
  <el-card shadow="never">
    <template #header>待审核商品</template>

    <el-empty v-if="products.length === 0" description="暂无待审核商品" />

    <el-table v-else :data="products" border>
      <el-table-column prop="name" label="商品名称" min-width="160" />
      <el-table-column prop="category" label="类别" width="100" />
      <el-table-column label="折扣价" width="100">
        <template #default="{ row }">￥{{ row.discountPrice }}</template>
      </el-table-column>
      <el-table-column label="商家ID（M）" width="110">
        <template #default="{ row }">{{ formatMerchantId(row.merchantId) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="180">
        <template #default="{ row }">
          <el-button type="success" size="small" @click="openAudit(row, true)">通过</el-button>
          <el-button type="danger" size="small" @click="openAudit(row, false)">驳回</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="auditVisible" title="审核商品" width="420px">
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
import { listPendingProducts, auditProduct } from '@/api/admin'
import { formatMerchantId } from '@/utils/identity'
import { triggerBadgeRefresh } from '@/utils/refresh'

const products = ref([])
const auditVisible = ref(false)
const auditPass = ref(true)
const auditRemark = ref('')
const currentId = ref(null)

async function loadProducts() {
  const data = await listPendingProducts({ page: 1, size: 50 })
  products.value = data.records || []
}

function openAudit(row, pass) {
  currentId.value = row.id
  auditPass.value = pass
  auditRemark.value = ''
  auditVisible.value = true
}

async function confirmAudit() {
  await auditProduct(currentId.value, { pass: auditPass.value, remark: auditRemark.value })
  ElMessage.success(auditPass.value ? '已通过' : '已驳回')
  auditVisible.value = false
  // 待审核商品减少，刷新红点并重拉列表
  triggerBadgeRefresh()
  await loadProducts()
}

onMounted(loadProducts)
</script>
