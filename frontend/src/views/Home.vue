<template>
  <div class="home">
    <!-- 首页轮播：独立于两个页签之上，两个页签下都可见；无生效内容时不渲染占位块 -->
    <div v-if="banners.length > 0" class="banner-wrap">
      <el-carousel height="100%" :interval="4000" arrow="hover">
        <el-carousel-item v-for="b in banners" :key="b.id">
          <img
            :src="b.imageUrl"
            :alt="b.title || '推荐位'"
            class="banner-img"
            @click="handleBannerClick(b)"
          />
        </el-carousel-item>
      </el-carousel>
    </div>

    <!-- 商品 / 店铺 两个浏览维度：商品页签保持原有全部流程不变 -->
    <el-tabs v-model="activeTab" class="home-tabs">
      <el-tab-pane label="商品" name="product">
    <!-- 搜索与排序工具条 -->
    <el-card class="toolbar" shadow="never">
      <div class="toolbar-row">
        <el-input
          v-model="keyword"
          placeholder="搜索商品名称"
          clearable
          style="width: 280px"
          @keyup.enter="handleSearch"
          @clear="handleSearch"
        >
          <template #append>
            <el-button @click="handleSearch"><el-icon><Search /></el-icon></el-button>
          </template>
        </el-input>

        <el-select
          v-model="category"
          placeholder="商品类别"
          clearable
          filterable
          style="width: 160px"
          @change="handleSearch"
        >
          <el-option v-for="c in categories" :key="c" :label="c" :value="c" />
        </el-select>

        <el-select v-model="sort" placeholder="排序方式" clearable style="width: 160px" @change="handleSearch">
          <el-option label="默认排序" value="" />
          <el-option label="价格升序" value="price_asc" />
          <el-option label="价格降序" value="price_desc" />
          <el-option label="销量优先" value="sales" />
          <el-option label="好评率优先" value="rate" />
        </el-select>
      </div>
    </el-card>

    <!-- 商品列表 -->
    <el-empty v-if="!loading && products.length === 0" description="暂无商品" />
    <el-row :gutter="16" v-loading="loading">
      <el-col v-for="p in products" :key="p.id" :xs="12" :sm="8" :md="6" :lg="4">
        <el-card class="product-card" shadow="hover" @click="showDetail(p.id)">
          <!-- 商品主图：列表接口返回封面（product_image 中首图），无图时保留占位图标 -->
          <div class="product-img">
            <el-image
              v-if="p.coverImage"
              :src="p.coverImage"
              fit="cover"
              class="product-cover"
            >
              <template #error>
                <div class="img-placeholder"><el-icon :size="40"><Goods /></el-icon></div>
              </template>
            </el-image>
            <el-icon v-else :size="40"><Goods /></el-icon>
            <!-- 类别标签：绝对定位在封面左上角，不占用卡片内容流，避免挤压价格/库存/销量 -->
            <el-tag v-if="p.category" size="small" effect="light" class="category-tag">{{ p.category }}</el-tag>
          </div>
          <div class="product-name" :title="p.name">{{ p.name }}</div>
          <div class="product-price">
            <span class="now">￥{{ p.discountPrice }}</span>
            <span class="old">￥{{ p.originalPrice }}</span>
          </div>
          <div class="product-meta">
            <span>销量 {{ p.salesCount }}</span>
            <span>好评 {{ p.goodRate }}%</span>
          </div>
          <div class="product-stock">
            <el-tag v-if="p.stock <= 0" type="danger" size="small" effect="plain">已售罄</el-tag>
            <el-tag v-else-if="p.stock <= 5" type="warning" size="small" effect="plain">仅剩 {{ p.stock }} 件</el-tag>
            <span v-else class="stock-normal">库存 {{ p.stock }} 件</span>
          </div>
          <div class="product-shop" :title="`进入店铺：${merchantShopName(p.shopName, p.merchantName)}`">
            <a class="shop-link" @click.stop="goShop(p.merchantId)">商家 {{ merchantShopName(p.shopName, p.merchantName) }}</a>
            · 商家ID {{ formatMerchantId(p.merchantId) }} · 商品ID {{ p.id }}
          </div>
          <el-button
            type="primary"
            size="small"
            style="width: 100%"
            :disabled="p.stock <= 0"
            @click.stop="handleAddCart(p)"
          >
            {{ p.stock <= 0 ? '已售罄' : '加入购物车' }}
          </el-button>
        </el-card>
      </el-col>
    </el-row>

    <!-- 分页 -->
    <div class="pager" v-if="total > 0">
      <el-pagination
        background
        layout="prev, pager, next, total"
        :total="total"
        :page-size="pageSize"
        :current-page="page"
        @current-change="handlePageChange"
      />
    </div>
      </el-tab-pane>

      <el-tab-pane label="店铺" name="shop">
        <el-card class="toolbar" shadow="never">
          <div class="toolbar-row">
            <el-input
              v-model="shopKeyword"
              placeholder="搜索店铺名称"
              clearable
              style="width: 280px"
              @keyup.enter="handleShopSearch"
              @clear="handleShopSearch"
            >
              <template #append>
                <el-button @click="handleShopSearch"><el-icon><Search /></el-icon></el-button>
              </template>
            </el-input>
            <span class="shop-tip">仅展示审核通过的店铺，点击店铺卡片进入逛逛</span>
          </div>
        </el-card>

        <el-empty v-if="!shopLoading && shops.length === 0" description="暂无店铺" />
        <el-row :gutter="16" v-loading="shopLoading">
          <el-col v-for="s in shops" :key="s.id" :xs="24" :sm="12" :md="8" :lg="6">
            <el-card class="shop-card" shadow="hover" @click="goShop(s.id)">
              <div class="shop-card-head">
                <span class="shop-card-name" :title="merchantShopName(s.shopName, s.merchantName)">
                  {{ merchantShopName(s.shopName, s.merchantName) }}
                </span>
                <el-tag size="small" type="success" effect="plain">L{{ s.level }}</el-tag>
              </div>
              <div class="shop-card-id">商家ID {{ formatMerchantId(s.id) }}</div>
              <div class="shop-card-stats">
                <span>在售 {{ s.productCount }} 件</span>
                <span>库存 {{ s.totalStock }}</span>
                <span>销量 {{ s.totalSales }}</span>
              </div>
              <div class="shop-card-rate">
                <template v-if="s.reviewCount > 0">
                  <el-rate :model-value="Number(s.rating)" disabled size="small" />
                  <span class="rate-text">{{ s.rating }} 分 · 好评 {{ s.goodRate }}%（{{ s.reviewCount }}条）</span>
                </template>
                <span v-else class="muted">暂无店铺评价 · 商品评价 {{ s.productReviewCount }} 条</span>
              </div>
              <div class="shop-card-enter">进入店铺 →</div>
            </el-card>
          </el-col>
        </el-row>

        <div class="pager" v-if="shopTotal > 0">
          <el-pagination
            background
            layout="prev, pager, next, total"
            :total="shopTotal"
            :page-size="shopPageSize"
            :current-page="shopPage"
            @current-change="handleShopPageChange"
          />
        </div>
      </el-tab-pane>
    </el-tabs>

    <!-- 商品详情弹窗：与店铺页共用同一组件，外观与交互保持原样 -->
    <ProductDetailDialog
      v-model="detailVisible"
      :product-id="currentProductId"
      merchant-review-label="商家评价"
    />
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { listProducts, listProductCategories } from '@/api/product'
import { listBanners } from '@/api/banner'
import { listShops } from '@/api/shop'
import { addToCart } from '@/api/cart'
import { useUserStore } from '@/store/user'
import { formatMerchantId, merchantShopName } from '@/utils/identity'
import { triggerBadgeRefresh } from '@/utils/refresh'
import ProductDetailDialog from '@/components/ProductDetailDialog.vue'

const router = useRouter()
const userStore = useUserStore()

const keyword = ref('')
const category = ref('')
const categories = ref([])
const sort = ref('')
const page = ref(1)
// 每页 12 条：12 是 xs/sm/md/lg 各断点列数（2/3/4/6）的公倍数，
// 因此无论哪个屏宽，满页商品都能排成整行，不会出现 6 列只排 8 条、末行只剩 2 张的情况
const pageSize = 12
const total = ref(0)
const products = ref([])
const loading = ref(false)

// 详情弹窗：只维护显隐与当前商品 ID，详情与评价由共用组件加载
const detailVisible = ref(false)
const currentProductId = ref(null)

// 首页轮播：后台配置、读取接口已过滤失效目标，加载失败静默不展示
const banners = ref([])

async function loadBanners() {
  try {
    banners.value = (await listBanners()) || []
  } catch (e) {
    banners.value = []
  }
}

// 轮播点击：商品打开现有详情弹层，店铺进入店铺页；异常目标给出兜底提示
function handleBannerClick(banner) {
  if (banner.linkType === 1) {
    const id = Number(banner.linkValue)
    if (!id) {
      ElMessage.warning('该推荐商品已下架')
      return
    }
    showDetail(id)
  } else if (banner.linkType === 2) {
    const id = Number(banner.linkValue)
    if (!id) {
      ElMessage.warning('该推荐店铺暂不可用')
      return
    }
    goShop(id)
  } else {
    ElMessage.warning('该推荐位暂不可用')
  }
}

// 加载商品列表（关键词搜索 + 类别筛选 + 排序 + 分页）
async function loadProducts() {
  loading.value = true
  try {
    const data = await listProducts({
      keyword: keyword.value,
      category: category.value,
      sort: sort.value,
      page: page.value,
      size: pageSize
    })
    products.value = data.records || []
    total.value = data.total || 0
  } finally {
    loading.value = false
  }
}

// 类别下拉选项：取自已发布商品的实际类别集合，无统一字典
async function loadCategories() {
  try {
    categories.value = (await listProductCategories()) || []
  } catch (e) {
    categories.value = []
  }
}

function handleSearch() {
  page.value = 1
  loadProducts()
}

function handlePageChange(p) {
  page.value = p
  loadProducts()
}

// 加入购物车：需登录且为普通用户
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
  // 加购后购物车条数变化，刷新导航红点
  triggerBadgeRefresh()
}

// 查看商品详情：交给共用详情组件加载，保持“先取详情再弹出”的观感
function showDetail(id) {
  currentProductId.value = id
  detailVisible.value = true
}

// ==================== 店铺维度 ====================
const activeTab = ref('product')
const shops = ref([])
const shopKeyword = ref('')
const shopPage = ref(1)
// 店铺网格列数为 xs 1 / sm 2 / md 3 / lg 4，取公倍数 12，满页时任何断点都能排成整行
const shopPageSize = 12
const shopTotal = ref(0)
const shopLoading = ref(false)

// 店铺列表（仅审核通过），按店铺维度展示经营概况
async function loadShops() {
  shopLoading.value = true
  try {
    const data = await listShops({ keyword: shopKeyword.value, page: shopPage.value, size: shopPageSize })
    shops.value = data.records || []
    shopTotal.value = data.total || 0
  } finally {
    shopLoading.value = false
  }
}

function handleShopSearch() {
  shopPage.value = 1
  loadShops()
}

function handleShopPageChange(p) {
  shopPage.value = p
  loadShops()
}

function goShop(merchantId) {
  if (!merchantId) return
  router.push(`/shop/${merchantId}`)
}

onMounted(() => {
  loadBanners()
  loadProducts()
  loadCategories()
  loadShops()
})
</script>

<style scoped>
/* 轮播区：独立成块，位于两个页签之上；无内容时整块不渲染 */
.banner-wrap {
  /* 高度按推荐比例 3:1 自适应，并用 max-height 封顶，避免大幅挤压首屏商品区 */
  aspect-ratio: 3 / 1;
  max-height: 280px;
  margin-bottom: 16px;
  border-radius: 8px;
  overflow: hidden;
  /* 留白底色与页面主背景一致，contain 产生的两侧留白不会形成突兀色块 */
  background: #f5f7fa;
}
.banner-wrap :deep(.el-carousel),
.banner-wrap :deep(.el-carousel__container) {
  height: 100%;
}
.banner-img {
  width: 100%;
  height: 100%;
  display: block;
  /* contain：完整展示整张图，不再裁切；不同比例图片都能看全，留白由容器底色承接 */
  object-fit: contain;
  cursor: pointer;
}
/* 窄屏降低容器比例与高度，避免首屏被轮播占满 */
@media (max-width: 767px) {
  .banner-wrap {
    aspect-ratio: 2.4 / 1;
    max-height: 170px;
  }
}
.toolbar {
  margin-bottom: 16px;
}
.toolbar-row {
  display: flex;
  gap: 12px;
}
.product-card {
  margin-bottom: 16px;
  cursor: pointer;
}
.product-img {
  position: relative;
  height: 140px;
  display: flex;
  align-items: center;
  justify-content: center;
  background: #f5f7fa;
  color: #c0c4cc;
  border-radius: 4px;
}
/* 类别标签悬浮在封面左上角：绝对定位脱离文档流，不影响价格/库存/销量/店铺行的布局 */
.category-tag {
  position: absolute;
  top: 6px;
  left: 6px;
  max-width: calc(100% - 12px);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.product-cover {
  width: 100%;
  height: 100%;
  display: block;
  border-radius: 4px;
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
  margin-bottom: 8px;
}
.product-stock {
  margin-bottom: 8px;
  min-height: 24px;
  display: flex;
  align-items: center;
}
.stock-normal {
  font-size: 12px;
  color: #909399;
}
.product-shop {
  margin-bottom: 8px;
  font-size: 12px;
  color: #909399;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.shop-link {
  color: #409eff;
  cursor: pointer;
}
.pager {
  display: flex;
  justify-content: center;
  margin-top: 16px;
}
/* ===== 店铺页签 ===== */
.home-tabs {
  margin-top: -8px;
}
.shop-tip {
  font-size: 12px;
  color: #909399;
  align-self: center;
}
.shop-card {
  margin-bottom: 16px;
  cursor: pointer;
}
.shop-card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}
.shop-card-name {
  font-size: 15px;
  font-weight: bold;
  color: #303133;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.shop-card-id {
  margin-top: 4px;
  font-size: 12px;
  color: #909399;
}
.shop-card-stats {
  display: flex;
  justify-content: space-between;
  margin: 10px 0 6px;
  padding: 8px 10px;
  background: #f7f8fa;
  border-radius: 4px;
  font-size: 12px;
  color: #606266;
}
.shop-card-rate {
  display: flex;
  align-items: center;
  gap: 6px;
  min-height: 24px;
}
.rate-text {
  font-size: 12px;
  color: #909399;
}
.shop-card-enter {
  margin-top: 8px;
  font-size: 12px;
  color: #409eff;
  text-align: right;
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
