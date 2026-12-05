<template>
  <div>
    <el-card shadow="never">
      <template #header>
        <div class="cart-header">
          <span>我的购物车</span>
          <el-button link type="danger" @click="handleClear" :disabled="cartList.length === 0">清空购物车</el-button>
        </div>
      </template>

      <el-empty v-if="cartList.length === 0" description="购物车为空，去首页逛逛吧" />

      <el-table v-else :data="cartList" border :row-class-name="rowClassName">
        <el-table-column label="商品" min-width="200">
          <template #default="{ row }">
            <div class="product-cell">
              <span class="product-name">
                {{ row.productName }}
                <el-tag v-if="row.invalid" type="danger" size="small" effect="plain">
                  {{ row.invalidReason || '已失效' }}
                </el-tag>
              </span>
              <span class="product-merchant">商家ID（M）: {{ formatMerchantId(row.merchantId) }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="单价" width="120">
          <template #default="{ row }">￥{{ row.price }}</template>
        </el-table-column>
        <el-table-column label="数量" width="180">
          <template #default="{ row }">
            <el-input-number
              :model-value="row.quantity"
              :min="1"
              :max="row.stock"
              :disabled="row.invalid"
              @change="(v) => handleUpdateQuantity(row, v)"
            />
          </template>
        </el-table-column>
        <el-table-column label="小计" width="120">
          <template #default="{ row }">
            <span v-if="row.invalid">—</span>
            <span v-else>￥{{ (row.price * row.quantity).toFixed(2) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="100">
          <template #default="{ row }">
            <el-button link type="danger" @click="handleRemove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <!-- 结算栏 -->
    <el-card v-if="cartList.length > 0" shadow="never" class="settle-bar">
      <div class="settle-row">
        <span>合计：<span class="total">￥{{ totalAmount.toFixed(2) }}</span></span>
        <div class="settle-right">
          <!-- 积分抵扣：100 积分抵 1 元，填写要使用的积分数 -->
          <span class="points-label">使用积分抵扣：</span>
          <el-input-number v-model="usePoints" :min="0" :step="100" :max="999999" />
          <span class="points-tip">（100积分=1元）</span>
          <span v-if="hasInvalid" class="invalid-tip">请先删除失效商品</span>
          <el-button type="primary" size="large" :loading="submitting" :disabled="hasInvalid" @click="handleOrder">
            一键下单
          </el-button>
        </div>
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { listCart, updateQuantity, removeFromCart, clearCart } from '@/api/cart'
import { placeOrder } from '@/api/order'
import { formatMerchantId } from '@/utils/identity'
import { triggerBadgeRefresh } from '@/utils/refresh'

const router = useRouter()
const cartList = ref([])
const usePoints = ref(0) // 要使用的积分数（100积分=1元）
const submitting = ref(false)

// 合计金额：失效商品不计入
const totalAmount = computed(() =>
  cartList.value.filter((item) => !item.invalid).reduce((sum, item) => sum + item.price * item.quantity, 0)
)
// 存在失效商品时禁止整单结算，避免下单后才报错
const hasInvalid = computed(() => cartList.value.some((item) => item.invalid))

function rowClassName({ row }) {
  return row.invalid ? 'cart-row-invalid' : ''
}

async function loadCart() {
  cartList.value = await listCart()
}

// 修改数量
async function handleUpdateQuantity(row, quantity) {
  await updateQuantity(row.cartItemId, quantity)
  ElMessage.success('已更新数量')
  await loadCart()
}

// 删除单项
async function handleRemove(row) {
  await removeFromCart(row.cartItemId)
  ElMessage.success('已删除')
  // 删减后购物车条数变化，刷新导航红点
  triggerBadgeRefresh()
  await loadCart()
}

// 清空购物车
async function handleClear() {
  await ElMessageBox.confirm('确定清空购物车吗？', '提示', { type: 'warning' })
  await clearCart()
  ElMessage.success('已清空')
  triggerBadgeRefresh()
  await loadCart()
}

// 一键下单：购物车所有商品生成订单，扣钱包入托管
async function handleOrder() {
  submitting.value = true
  try {
    // usePoints 为要使用的积分数，0 表示不用积分
    const orderId = await placeOrder(usePoints.value)
    ElMessage.success('下单成功，货款已托管')
    router.push('/user/orders')
  } finally {
    submitting.value = false
  }
}

onMounted(loadCart)
</script>

<style scoped>
.cart-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.product-cell {
  display: flex;
  flex-direction: column;
}
.product-name {
  font-weight: 500;
}
.product-merchant {
  font-size: 12px;
  color: #909399;
}
.settle-bar {
  margin-top: 16px;
}
.settle-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.total {
  color: #f56c6c;
  font-size: 20px;
  font-weight: bold;
}
.settle-right {
  display: flex;
  align-items: center;
  gap: 8px;
}
.points-label {
  color: #606266;
}
.points-tip {
  font-size: 12px;
  color: #909399;
}
.invalid-tip {
  font-size: 12px;
  color: #f56c6c;
}
:deep(.cart-row-invalid) {
  opacity: 0.65;
}
</style>
