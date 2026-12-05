<template>
  <div class="shop-page" v-loading="loading">
    <el-card class="shop-head" shadow="never">
      <div class="head-row">
        <div class="head-left">
          <div class="shop-title">
            {{ shopName }}
            <el-tag v-if="shop" size="small" type="success" effect="plain">L{{ shop.level }}</el-tag>
            <el-tag v-if="isClosed" size="small" type="warning">暂停营业</el-tag>
          </div>
          <div class="shop-sub">
            商家ID {{ formatMerchantId(merchantId) }}
            <span v-if="shop && shop.merchantName"> · {{ shop.merchantName }}</span>
            <span v-if="shop && shop.createTime"> · 开店于 {{ formatDate(shop.createTime) }}</span>
          </div>
        </div>
        <el-button @click="$router.push('/home')">返回首页</el-button>
      </div>

      <el-row :gutter="12" class="stat-row" v-if="shop">
        <el-col :xs="12" :sm="8" :md="4">
          <div class="stat"><div class="label">在售商品</div><div class="value">{{ shop.productCount }}</div></div>
        </el-col>
        <el-col :xs="12" :sm="8" :md="4">
          <div class="stat"><div class="label">总库存</div><div class="value">{{ shop.totalStock }}</div></div>
        </el-col>
        <el-col :xs="12" :sm="8" :md="4">
          <div class="stat"><div class="label">累计销量</div><div class="value">{{ shop.totalSales }}</div></div>
        </el-col>
        <el-col :xs="12" :sm="8" :md="4">
          <div class="stat">
            <div class="label">店铺评分</div>
            <div class="value">{{ shop.rating !== null && shop.rating !== undefined ? shop.rating : '暂无' }}</div>
          </div>
        </el-col>
        <el-col :xs="12" :sm="8" :md="4">
          <div class="stat">
            <div class="label">好评率</div>
            <div class="value">{{ shop.goodRate !== null && shop.goodRate !== undefined ? shop.goodRate + '%' : '暂无' }}</div>
          </div>
        </el-col>
        <el-col :xs="12" :sm="8" :md="4">
          <div class="stat"><div class="label">商品评价</div><div class="value">{{ shop.productReviewCount }} 条</div></div>
        </el-col>
      </el-row>
    </el-card>

    <el-card v-if="isClosed" shadow="never" class="section">
      <el-empty description="店铺暂停营业，商品与评价暂不可见" />
    </el-card>

    <el-card v-if="!isClosed" shadow="never" class="section">
      <template #header>
        <div class="section-head">
          <span>本店商品（{{ productTotal }}）</span>
          <el-select v-model="sort" size="small" style="width: 150px" @change="handleSortChange">
            <el-option label="最新上架" value="" />
            <el-option label="销量优先" value="sales" />
            <el-option label="价格升序" value="price_asc" />
            <el-option label="价格降序" value="price_desc" />
          </el-select>
        </div>
      </template>

      <el-empty v-if="!productLoading && products.length === 0" description="该店铺暂无在售商品" />
      <el-row :gutter="16" v-loading="productLoading">
        <el-col v-for="p in products" :key="p.id" :xs="12" :sm="8" :md="6" :lg="4">
          <el-card class="product-card" shadow="hover" @click="showDetail(p.id)">
            <div class="product-img">
              <el-image v-if="p.coverImage" :src="p.coverImage" fit="cover" class="cover">
                <template #error><div class="img-placeholder"><el-icon :size="36"><Goods /></el-icon></div></template>
              </el-image>
              <el-icon v-else :size="36"><Goods /></el-icon>
            </div>
            <div class="product-name" :title="p.name">{{ p.name }}</div>
            <div class="product-price"><span class="now">￥{{ p.discountPrice }}</span><span class="old">￥{{ p.originalPrice }}</span></div>
            <div class="product-meta">
              <span>销量 {{ p.salesCount }}</span>
              <span>库存 {{ p.stock }}</span>
            </div>
            <div class="product-meta">
              <span>好评 {{ p.goodRate }}%</span>
              <span>商品ID {{ p.id }}</span>
            </div>
            <el-button type="primary" size="small" style="width: 100%" :disabled="p.stock <= 0" @click.stop="handleAddCart(p)">
              {{ p.stock <= 0 ? '已售罄' : '加入购物车' }}
            </el-button>
          </el-card>
        </el-col>
      </el-row>

      <div class="pager" v-if="productTotal > 0">
        <el-pagination
          background
          layout="prev, pager, next, total"
          :total="productTotal"
          :page-size="pageSize"
          :current-page="productPage"
          @current-change="handleProductPageChange"
        />
      </div>
    </el-card>

    <el-card v-if="!isClosed" shadow="never" class="section">
      <template #header>买家评价</template>
      <el-tabs v-model="reviewTab">
        <el-tab-pane :label="`商品评价（${productReviewTotal}）`" name="product">
          <div v-if="productReviewLoading" class="muted">加载中…</div>
          <el-empty v-else-if="productReviews.length === 0" description="暂无商品评价" :image-size="60" />
          <div v-for="r in productReviews" :key="r.id" class="review-row">
            <div class="review-head">
              <el-avatar :size="22" :src="r.userAvatar || undefined">{{ (r.userNickname || '匿').slice(0, 1) }}</el-avatar>
              <span class="review-user">{{ r.userNickname || '匿名用户' }}</span>
              <el-tag size="small" effect="plain">{{ r.productName || '商品' }}</el-tag>
              <el-rate :model-value="r.rating" disabled size="small" />
              <span class="review-time">{{ formatTime(r.createTime) }}</span>
            </div>
            <p class="review-text">{{ r.content || '该用户未填写评价内容' }}</p>
          </div>
        </el-tab-pane>

        <el-tab-pane :label="`店铺评价（${shopReviewTotal}）`" name="shop">
          <div v-if="shopReviewLoading" class="muted">加载中…</div>
          <el-empty v-else-if="shopReviews.length === 0" description="暂无店铺评价" :image-size="60" />
          <div v-for="r in shopReviews" :key="r.id" class="review-row">
            <div class="review-head">
              <el-avatar :size="22" :src="r.userAvatar || undefined">{{ (r.userNickname || '匿').slice(0, 1) }}</el-avatar>
              <span class="review-user">{{ r.userNickname || '匿名用户' }}</span>
              <el-rate :model-value="r.rating" disabled size="small" />
              <span class="review-time">{{ formatTime(r.createTime) }}</span>
            </div>
            <p class="review-text">{{ r.content || '该用户未填写评价内容' }}</p>
          </div>
        </el-tab-pane>
      </el-tabs>
    </el-card>

    <!-- 商品详情弹窗：与首页共用同一个组件，点击商品卡即可查看并加购/议价 -->
    <ProductDetailDialog v-model="detailVisible" :product-id="detailProductId" show-add-cart />
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { getShop, listShopProducts, listShopProductReviews, listShopMerchantReviews } from '@/api/shop'
import { addToCart } from '@/api/cart'
import { useUserStore } from '@/store/user'
import { formatMerchantId, merchantShopName } from '@/utils/identity'
import { triggerBadgeRefresh } from '@/utils/refresh'
import ProductDetailDialog from '@/components/ProductDetailDialog.vue'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const merchantId = computed(() => Number(route.params.merchantId))
const shop = ref(null)
const loading = ref(false)
const shopName = computed(() => shop.value ? merchantShopName(shop.value.shopName, shop.value.merchantName) : '店铺')
// 店铺暂停营业：仅展示店铺头部与提示，隐藏商品与评价
const isClosed = computed(() => shop.value && shop.value.closed === 1)

const sort = ref('')
const products = ref([])
const productPage = ref(1)
// 店内商品网格列数为 xs 2 / sm 3 / md 4 / lg 6，取公倍数 12，满页时任何断点都能排成整行
const pageSize = 12
const productTotal = ref(0)
const productLoading = ref(false)

const reviewTab = ref('product')
const productReviews = ref([])
const productReviewTotal = ref(0)
const productReviewLoading = ref(false)
const shopReviews = ref([])
const shopReviewTotal = ref(0)
const shopReviewLoading = ref(false)

// 商品详情弹窗：与首页共用组件，仅维护显隐与当前商品 ID
const detailVisible = ref(false)
const detailProductId = ref(null)

function showDetail(id) {
  detailProductId.value = id
  detailVisible.value = true
}

async function loadShop() {
  loading.value = true
  try {
    shop.value = await getShop(merchantId.value)
  } catch (e) {
    ElMessage.error('店铺不存在或未通过审核')
    router.replace('/home')
  } finally {
    loading.value = false
  }
}

async function loadProducts() {
  productLoading.value = true
  try {
    const data = await listShopProducts(merchantId.value, {
      sort: sort.value, page: productPage.value, size: pageSize
    })
    products.value = data.records || []
    productTotal.value = data.total || 0
  } finally {
    productLoading.value = false
  }
}

async function loadProductReviews() {
  productReviewLoading.value = true
  try {
    const data = await listShopProductReviews(merchantId.value, { page: 1, size: 10 })
    productReviews.value = data.records || []
    productReviewTotal.value = data.total || 0
  } finally {
    productReviewLoading.value = false
  }
}

async function loadShopReviews() {
  shopReviewLoading.value = true
  try {
    const data = await listShopMerchantReviews(merchantId.value, { page: 1, size: 10 })
    shopReviews.value = data.records || []
    shopReviewTotal.value = data.total || 0
  } finally {
    shopReviewLoading.value = false
  }
}

function handleSortChange() {
  productPage.value = 1
  loadProducts()
}

function handleProductPageChange(p) {
  productPage.value = p
  loadProducts()
}

// 加购逻辑与首页一致：需登录且为普通用户
async function handleAddCart(product) {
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

function formatTime(time) {
  return time ? String(time).replace('T', ' ').slice(0, 19) : ''
}

function formatDate(time) {
  return time ? String(time).replace('T', ' ').slice(0, 10) : ''
}

onMounted(async () => {
  await loadShop()
  // 店铺不存在会被重定向；暂停营业时不再请求商品与评价
  if (!shop.value || isClosed.value) return
  loadProducts()
  loadProductReviews()
  loadShopReviews()
})
</script>

<style scoped>
.shop-page {
  max-width: 1200px;
  margin: 0 auto;
}
.shop-head {
  margin-bottom: 16px;
}
.head-row {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
}
.shop-title {
  font-size: 20px;
  font-weight: bold;
  display: flex;
  align-items: center;
  gap: 8px;
}
.shop-sub {
  margin-top: 6px;
  font-size: 12px;
  color: #909399;
}
.stat-row {
  margin-top: 16px;
}
.stat {
  background: #f7f8fa;
  border-radius: 6px;
  padding: 10px 12px;
  text-align: center;
}
.stat .label {
  font-size: 12px;
  color: #909399;
}
.stat .value {
  margin-top: 4px;
  font-size: 16px;
  font-weight: bold;
  color: #303133;
}
.section {
  margin-bottom: 16px;
}
.section-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.product-card {
  margin-bottom: 16px;
  cursor: pointer;
}
.product-img {
  height: 140px;
  display: flex;
  align-items: center;
  justify-content: center;
  background: #f5f7fa;
  color: #c0c4cc;
  border-radius: 4px;
  overflow: hidden;
}
.cover {
  width: 100%;
  height: 100%;
}
.product-name {
  margin: 8px 0 4px;
  font-size: 14px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.product-price .now {
  color: #f56c6c;
  font-size: 16px;
  font-weight: bold;
}
.product-price .old {
  color: #c0c4cc;
  font-size: 12px;
  text-decoration: line-through;
  margin-left: 6px;
}
.product-meta {
  display: flex;
  justify-content: space-between;
  font-size: 12px;
  color: #909399;
  margin-bottom: 6px;
}
.pager {
  display: flex;
  justify-content: center;
  margin-top: 8px;
}
.review-row {
  padding: 8px 0;
  border-top: 1px solid #f0f2f5;
}
.review-head {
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
.muted {
  font-size: 12px;
  color: #909399;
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
</style>
