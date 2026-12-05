<template>
  <!-- 商家评价买家：购买评价或退货评价，同一明细同类型仅一条 -->
  <el-dialog v-model="visible" :title="isEdit ? '修改买家评价' : '评价买家'" width="480px">
    <div v-if="item" class="target">
      <div class="target-row"><span class="label">买家</span>{{ item.userNickname || ('用户 #' + item.userId) }}</div>
      <div class="target-row"><span class="label">订单号</span>{{ item.orderNo || '-' }}</div>
      <div class="target-row"><span class="label">商品</span>{{ item.productName || '-' }}</div>
      <div class="target-row">
        <span class="label">类型</span>
        <el-tag size="small" :type="item.type === 2 ? 'warning' : 'primary'" effect="plain">
          {{ item.type === 2 ? '退货评价' : '购买评价' }}
        </el-tag>
      </div>
    </div>
    <el-form label-width="70px" class="form">
      <el-form-item label="评分">
        <el-rate v-model="rating" :max="5" show-text :texts="['很差', '较差', '一般', '满意', '很好']" />
      </el-form-item>
      <el-form-item label="内容">
        <el-input
          v-model="content"
          type="textarea"
          :rows="4"
          maxlength="200"
          show-word-limit
          :placeholder="isEdit ? '修改对该买家的评价' : '如：交易爽快、沟通顺畅 / 商品被使用后退回'"
        />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button type="primary" :loading="submitting" @click="submit">
        {{ isEdit ? '保存修改' : '提交评价' }}
      </el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { ref, computed, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { reviewBuyer, updateBuyerReview } from '@/api/review'
import { triggerBadgeRefresh } from '@/utils/refresh'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  item: { type: Object, default: null },
  mode: { type: String, default: 'create' }
})
const emit = defineEmits(['update:modelValue', 'success'])

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v)
})
const isEdit = computed(() => props.mode === 'edit')

const rating = ref(5)
const content = ref('')
const submitting = ref(false)

// 打开时回填：修改取原评价，新建默认 5 星
watch(
  () => props.modelValue,
  (open) => {
    if (!open) return
    rating.value = props.item?.rating || 5
    content.value = props.item?.content || ''
  }
)

async function submit() {
  if (!rating.value) {
    ElMessage.warning('请选择星级')
    return
  }
  submitting.value = true
  try {
    if (isEdit.value) {
      await updateBuyerReview(props.item.id, { rating: rating.value, content: content.value })
      ElMessage.success('评价已更新')
    } else {
      await reviewBuyer({
        userId: props.item.userId,
        orderId: props.item.orderId,
        orderItemId: props.item.orderItemId,
        type: props.item.type,
        rating: rating.value,
        content: content.value
      })
      ElMessage.success('评价成功')
    }
    triggerBadgeRefresh()
    visible.value = false
    emit('success')
  } finally {
    submitting.value = false
  }
}
</script>

<style scoped>
.target {
  background: #f7f9fc;
  border-radius: 6px;
  padding: 10px 12px;
  margin-bottom: 14px;
}
.target-row {
  font-size: 13px;
  color: #303133;
  line-height: 24px;
}
.label {
  display: inline-block;
  width: 56px;
  color: #909399;
}
</style>
