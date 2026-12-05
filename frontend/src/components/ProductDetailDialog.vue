<template>
  <!-- 商品详情弹窗：首页与店铺页共用，保证两处外观与交互一致 -->
  <el-dialog v-model="dialogVisible" title="商品详情" width="560px">
    <div v-if="detail">
      <div class="detail-imgs">
        <el-image
          v-for="(img, i) in detailImages"
          :key="i"
          :src="img"
          fit="cover"
          class="detail-img"
          :preview-src-list="detailImages"
          :initial-index="i"
          preview-teleported
        >
          <template #error>
            <div class="img-placeholder"><el-icon :size="30"><Goods /></el-icon></div>
          </template>
        </el-image>
        <div v-if="detailImages.length === 0" class="detail-img img-placeholder">
          <el-icon :size="30"><Goods /></el-icon>
        </div>
      </div>
      <el-descriptions :column="2" border>
        <el-descriptions-item label="名称">{{ detail.name }}</el-descriptions-item>
        <el-descriptions-item label="类别">{{ detail.category }}</el-descriptions-item>
        <el-descriptions-item label="商品ID">{{ detail.id }}</el-descriptions-item>
        <el-descriptions-item label="商家">
          {{ merchantShopName(detail.shopName, detail.merchantName) }}（商家ID {{ formatMerchantId(detail.merchantId) }}）
        </el-descriptions-item>
        <el-descriptions-item label="折扣价">￥{{ detail.discountPrice }}</el-descriptions-item>
        <el-descriptions-item label="原价">￥{{ detail.originalPrice }}</el-descriptions-item>
        <el-descriptions-item label="库存">
          <el-tag v-if="detail.stock <= 0" type="danger" size="small" effect="plain">已售罄</el-tag>
          <el-tag v-else-if="detail.stock <= 5" type="warning" size="small" effect="plain">仅剩 {{ detail.stock }} 件</el-tag>
          <span v-else>{{ detail.stock }} 件</span>
        </el-descriptions-item>
        <el-descriptions-item label="销量">{{ detail.salesCount }}</el-descriptions-item>
        <el-descriptions-item label="好评率">{{ detail.goodRate }}%</el-descriptions-item>
        <el-descriptions-item label="尺寸">{{ detail.size || '-' }}</el-descriptions-item>
        <el-descriptions-item label="新旧程度">{{ conditionText(detail.conditionLevel) }}</el-descriptions-item>
        <el-descriptions-item label="是否议价">{{ detail.allowBargain ? '是' : '否' }}</el-descriptions-item>
        <el-descriptions-item label="使用说明" :span="2">{{ detail.description || '-' }}</el-descriptions-item>
      </el-descriptions>

      <!-- 评价：分商品评价与店铺评价两类，各自展示总数并限制展示条数 -->
      <div class="review-block">
        <el-tabs v-model="reviewTab">
          <el-tab-pane :label="`商品评价（${reviewTotal}）`" name="product">
            <div v-if="reviewLoading" class="review-loading">加载中…</div>
            <el-empty v-else-if="reviews.length === 0" description="暂无商品评价" :image-size="60" />
            <div v-for="r in reviews" :key="r.id" class="review-row">
              <div class="review-row-head">
                <el-avatar :size="22" :src="r.userAvatar || undefined">
                  {{ (r.userNickname || '匿').slice(0, 1) }}
                </el-avatar>
                <span class="review-user">{{ r.userNickname || '匿名用户' }}</span>
                <el-rate :model-value="r.rating" disabled size="small" />
                <span class="review-time">{{ formatTime(r.createTime) }}</span>
              </div>
              <p class="review-text">{{ r.content || '该用户未填写评价内容' }}</p>
            </div>
          </el-tab-pane>

          <el-tab-pane :label="`${merchantReviewLabel}（${merchantReviewTotal}）`" name="merchant">
            <div v-if="merchantReviewLoading" class="review-loading">加载中…</div>
            <el-empty v-else-if="merchantReviews.length === 0" :description="`暂无${merchantReviewLabel}`" :image-size="60" />
            <div v-for="r in merchantReviews" :key="r.id" class="review-row">
              <div class="review-row-head">
                <el-avatar :size="22" :src="r.userAvatar || undefined">
                  {{ (r.userNickname || '匿').slice(0, 1) }}
                </el-avatar>
                <span class="review-user">{{ r.userNickname || '匿名用户' }}</span>
                <el-rate :model-value="r.rating" disabled size="small" />
                <span class="review-time">{{ formatTime(r.createTime) }}</span>
              </div>
              <p class="review-text">{{ r.content || '该用户未填写评价内容' }}</p>
            </div>
          </el-tab-pane>
        </el-tabs>
      </div>
    </div>
    <template #footer>
      <el-button @click="dialogVisible = false">关闭</el-button>
      <!-- 店铺页需要详情内直接加购；首页保持原样，不展示该按钮 -->
      <el-button
        v-if="showAddCart && detail"
        type="primary"
        :disabled="detail.stock <= 0"
        @click="handleAddCart"
      >
        {{ detail.stock <= 0 ? '已售罄' : '加入购物车' }}
      </el-button>
      <!-- 仅普通用户、可议价且仍有库存时展示议价入口 -->
      <el-button v-if="canBargain" type="warning" @click="openBargain">我要议价</el-button>
    </template>
  </el-dialog>

  <!-- 议价出价弹窗：一次议价只买 1 件，出价必须低于当前售价 -->
  <el-dialog v-model="bargainVisible" title="我要议价" width="420px">
    <el-form label-width="90px">
      <el-form-item label="商品">{{ detail?.name }}</el-form-item>
      <el-form-item label="当前售价">￥{{ detail?.discountPrice }}</el-form-item>
      <el-form-item label="我的出价">
        <el-input-number
          v-model="offerPrice"
          :min="0.01"
          :max="maxOffer"
          :precision="2"
          :step="1"
          style="width: 100%"
        />
      </el-form-item>
      <el-form-item label="留言">
        <el-input
          v-model="buyerMessage"
          type="textarea"
          :rows="2"
          maxlength="200"
          show-word-limit
          placeholder="选填，如：能否再便宜一点"
        />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="bargainVisible = false">取消</el-button>
      <el-button type="primary" :loading="bargainSubmitting" @click="submitBargain">提交出价</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { ref, computed, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { detailProduct } from '@/api/product'
import { addToCart } from '@/api/cart'
import { listProductReviews, listMerchantReviews } from '@/api/review'
import { createBargain } from '@/api/bargain'
import { useUserStore } from '@/store/user'
import { formatMerchantId, merchantShopName } from '@/utils/identity'
import { triggerBadgeRefresh } from '@/utils/refresh'

const props = defineProps({
  // 弹窗显隐（v-model）
  modelValue: { type: Boolean, default: false },
  // 需要展示的商品 ID
  productId: { type: [Number, String], default: null },
  // 店铺评价页签标题（首页沿用“商家评价”，店铺页使用“店铺评价”）
  merchantReviewLabel: { type: String, default: '店铺评价' },
  // 是否在详情底部展示“加入购物车”（店铺页使用，首页保持原样）
  showAddCart: { type: Boolean, default: false }
})
const emit = defineEmits(['update:modelValue'])

const userStore = useUserStore()
const router = useRouter()

const detail = ref(null)
const reviewTab = ref('product')
const reviews = ref([])
const reviewTotal = ref(0)
const reviewLoading = ref(false)
const merchantReviews = ref([])
const merchantReviewTotal = ref(0)
const merchantReviewLoading = ref(false)
// 详情图片列表：过滤空值后作为大图预览的图片源，预览时不再请求接口
const detailImages = computed(() => (detail.value?.images || []).filter(Boolean))

/**
 * 弹窗实际显隐：父组件置 true 后先拉取详情，详情就绪才展示，
 * 避免出现空白弹窗，与首页原有“先取详情再弹出”的交互保持一致。
 */
const dialogVisible = computed({
  get: () => props.modelValue && !!detail.value,
  set: (visible) => {
    if (!visible) emit('update:modelValue', false)
  }
})

// 议价入口与出价弹窗
const bargainVisible = ref(false)
const offerPrice = ref(null)
const buyerMessage = ref('')
const bargainSubmitting = ref(false)
// 仅普通用户、商品允许议价且仍有库存时才可出价
const canBargain = computed(() =>
  userStore.isUser && detail.value?.allowBargain === 1 && (detail.value?.stock || 0) > 0
)
// 出价上限：必须低于当前售价 0.01 元
const maxOffer = computed(() => {
  const price = Number(detail.value?.discountPrice || 0)
  return Math.max(0.01, Math.floor((price - 0.01) * 100) / 100)
})

function openBargain() {
  offerPrice.value = null
  buyerMessage.value = ''
  bargainVisible.value = true
}

// 详情内加购：逻辑与首页商品卡一致（需登录且为普通用户）
async function handleAddCart() {
  const product = detail.value
  if (!product) return
  if (!userStore.isLogin) {
    ElMessage.warning('请先登录')
    router.push('/login')
    return
  }
  if (!userStore.isUser) {
    ElMessage.warning('仅普通用户可加入购物车')
    return
  }
  if (!product.stock || product.stock <= 0) {
    ElMessage.warning('该商品已售罄')
    return
  }
  await addToCart({ productId: product.id, quantity: 1 })
  ElMessage.success('已加入购物车')
  triggerBadgeRefresh()
}

// 提交出价：一次议价只买 1 件，等待商家在 3 天内回应
async function submitBargain() {
  const price = Number(offerPrice.value)
  if (!price || price < 0.01) {
    ElMessage.warning('请填写有效的出价')
    return
  }
  if (price > maxOffer.value) {
    ElMessage.warning(`出价需低于当前售价￥${detail.value.discountPrice}`)
    return
  }
  bargainSubmitting.value = true
  try {
    await createBargain({
      productId: detail.value.id,
      offerPrice: price,
      buyerMessage: buyerMessage.value || undefined
    })
    ElMessage.success('出价成功，等待商家回应')
    bargainVisible.value = false
  } finally {
    bargainSubmitting.value = false
  }
}

// 查看商品详情（含图片列表与两类评价）
let loadSeq = 0
async function loadDetail(id) {
  if (!id) return
  const seq = ++loadSeq
  // 先清空上一件商品的数据，避免串数据或短暂展示旧内容
  detail.value = null
  reviews.value = []
  reviewTotal.value = 0
  merchantReviews.value = []
  merchantReviewTotal.value = 0
  reviewTab.value = 'product'
  const data = await detailProduct(id)
  // 快速切换商品时丢弃过期响应，避免后到的旧数据覆盖新商品
  if (seq !== loadSeq) return
  detail.value = data
  // 商品评价与商家评价互不依赖，并行加载
  await Promise.all([loadReviews(id), loadMerchantReviews(data.merchantId)])
}

// 商品评价列表（公开接口，分页取前10条，总数单独展示）
async function loadReviews(id) {
  const seq = loadSeq
  reviewLoading.value = true
  try {
    const data = await listProductReviews(id, { page: 1, size: 10 })
    if (seq !== loadSeq) return
    reviews.value = data.records || []
    reviewTotal.value = data.total || 0
  } finally {
    if (seq === loadSeq) reviewLoading.value = false
  }
}

// 店铺评价列表（公开接口，按该商品所属商家查询，分页取前10条）
async function loadMerchantReviews(merchantId) {
  if (!merchantId) return
  const seq = loadSeq
  merchantReviewLoading.value = true
  try {
    const data = await listMerchantReviews(merchantId, { page: 1, size: 10 })
    if (seq !== loadSeq) return
    merchantReviews.value = data.records || []
    merchantReviewTotal.value = data.total || 0
  } finally {
    if (seq === loadSeq) merchantReviewLoading.value = false
  }
}

function formatTime(time) {
  return time ? String(time).replace('T', ' ').slice(0, 19) : ''
}

// 新旧程度映射
function conditionText(level) {
  return { 1: '全新', 2: '九成新', 3: '八成新', 4: '七成新', 5: '六成新及以下' }[level] || '-'
}

// 打开时按商品 ID 加载
watch(
  () => [props.modelValue, props.productId],
  ([visible, id], [prevVisible, prevId]) => {
    if (!visible) return
    if (!prevVisible || id !== prevId) loadDetail(id)
  }
)
</script>

<style scoped>
.detail-imgs {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 12px;
}
.detail-img {
  width: 120px;
  height: 120px;
  border-radius: 4px;
}
.img-placeholder {
  width: 100%;
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  background: #f5f7fa;
  color: #c0c4cc;
}
.review-block {
  margin-top: 16px;
}
.review-loading {
  font-size: 12px;
  color: #909399;
}
.review-row {
  padding: 8px 0;
  border-top: 1px solid #f0f2f5;
}
.review-row-head {
  display: flex;
  align-items: center;
  gap: 8px;
}
.review-user {
  font-size: 13px;
  color: #303133;
}
.review-time {
  margin-left: auto;
  font-size: 12px;
  color: #c0c4cc;
}
.review-text {
  margin: 6px 0 0;
  font-size: 13px;
  color: #606266;
}
</style>
