<template>
  <el-card shadow="never">
    <template #header>商品管理</template>

    <el-empty v-if="products.length === 0" description="暂无商品" />

    <el-table v-else :data="products" border>
      <el-table-column prop="name" label="商品名称" min-width="160" />
      <el-table-column prop="category" label="类别" width="100" />
      <el-table-column label="折扣价" width="100">
        <template #default="{ row }">￥{{ row.discountPrice }}</template>
      </el-table-column>
      <el-table-column prop="stock" label="库存" width="80" />
      <el-table-column prop="salesCount" label="销量" width="80" />
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="statusType(row.status)">{{ statusText(row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="120">
        <template #default="{ row }">
          <el-button
            v-if="row.status === 2"
            type="danger"
            size="small"
            @click="handleOffShelf(row)"
          >
            下架
          </el-button>
          <span v-else>-</span>
        </template>
      </el-table-column>
    </el-table>
  </el-card>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '@/api/request'
import { offShelf } from '@/api/product'

const products = ref([])

// 商品状态映射
const STATUS = { 0: '创建', 1: '待审核', 2: '已发布', 3: '锁定', 4: '已售出', 5: '已下架' }
function statusText(s) { return STATUS[s] || '未知' }
function statusType(s) {
  return { 1: 'warning', 2: 'success', 3: 'info', 4: 'primary', 5: 'danger' }[s] || 'info'
}

// 加载商家自己的商品列表（后端 Controller 待补，按 RESTful 风格对接 /merchant/products）
async function loadProducts() {
  const data = await request({ url: '/merchant/products', method: 'get', params: { page: 1, size: 50 } })
  products.value = data.records || []
}

// 下架商品
async function handleOffShelf(row) {
  await ElMessageBox.confirm(`确定下架商品「${row.name}」吗？`, '提示', { type: 'warning' })
  await offShelf(row.id)
  ElMessage.success('已下架')
  loadProducts()
}

onMounted(loadProducts)
</script>
