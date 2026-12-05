// Vue Router 路由配置 + 登录鉴权守卫
import { createRouter, createWebHistory } from 'vue-router'
import { useUserStore } from '@/store/user'

// 页面组件（懒加载，按需引入减小首屏体积）
const Layout = () => import('@/views/Layout.vue')
const Login = () => import('@/views/Login.vue')
const Register = () => import('@/views/Register.vue')
const Home = () => import('@/views/Home.vue')
// 店铺页（公开）
const Shop = () => import('@/views/Shop.vue')

// 普通用户页面
const Cart = () => import('@/views/user/Cart.vue')
const MyOrders = () => import('@/views/user/MyOrders.vue')
const Wallet = () => import('@/views/user/Wallet.vue')
const MyReviews = () => import('@/views/user/MyReviews.vue')
const MyBargains = () => import('@/views/user/MyBargains.vue')

// 商家后台页面
const PublishProduct = () => import('@/views/merchant/PublishProduct.vue')
const MerchantProducts = () => import('@/views/merchant/MerchantProducts.vue')
const MerchantOrders = () => import('@/views/merchant/MerchantOrders.vue')
const ReturnAudit = () => import('@/views/merchant/ReturnAudit.vue')
const BargainList = () => import('@/views/merchant/BargainList.vue')
const MerchantCommission = () => import('@/views/merchant/Commission.vue')
const MerchantDashboard = () => import('@/views/merchant/Dashboard.vue')
const BuyerReviews = () => import('@/views/merchant/BuyerReviews.vue')
const BuyerBlacklist = () => import('@/views/merchant/BuyerBlacklist.vue')

// 管理员页面
const UserAudit = () => import('@/views/admin/UserAudit.vue')
const MerchantAudit = () => import('@/views/admin/MerchantAudit.vue')
const ProductAudit = () => import('@/views/admin/ProductAudit.vue')
const MerchantLevel = () => import('@/views/admin/MerchantLevel.vue')
const Recharge = () => import('@/views/admin/Recharge.vue')
const UserManage = () => import('@/views/admin/UserManage.vue')
const Banners = () => import('@/views/admin/Banners.vue')
const MerchantManage = () => import('@/views/admin/MerchantManage.vue')

const routes = [
  { path: '/login', component: Login, meta: { public: true } },
  { path: '/register', component: Register, meta: { public: true } },
  {
    path: '/',
    component: Layout,
    redirect: '/home',
    children: [
      // 首页：商品浏览公开，无需登录
      { path: 'home', component: Home, meta: { title: '首页' } },
      // 店铺页：公开，任何访客可浏览店铺商品与评价
      { path: 'shop/:merchantId', component: Shop, meta: { title: '店铺' } },
      // 普通用户
      { path: 'user/cart', component: Cart, meta: { title: '购物车', role: 'user' } },
      { path: 'user/orders', component: MyOrders, meta: { title: '我的订单', role: 'user' } },
      { path: 'user/wallet', component: Wallet, meta: { title: '我的钱包', role: 'user' } },
      { path: 'user/reviews', component: MyReviews, meta: { title: '我的评价', role: 'user' } },
      { path: 'user/bargains', component: MyBargains, meta: { title: '我的议价', role: 'user' } },
      // 商家后台
      { path: 'merchant/dashboard', component: MerchantDashboard, meta: { title: '店铺工作台', role: 'merchant' } },
      { path: 'merchant/publish', component: PublishProduct, meta: { title: '发布商品', role: 'merchant' } },
      { path: 'merchant/products', component: MerchantProducts, meta: { title: '商品管理', role: 'merchant' } },
      { path: 'merchant/orders', component: MerchantOrders, meta: { title: '订单管理', role: 'merchant' } },
      { path: 'merchant/buyer-reviews', component: BuyerReviews, meta: { title: '买家评价', role: 'merchant' } },
      { path: 'merchant/blacklist', component: BuyerBlacklist, meta: { title: '买家黑名单', role: 'merchant' } },
      { path: 'merchant/bargains', component: BargainList, meta: { title: '议价处理', role: 'merchant' } },
      { path: 'merchant/returns', component: ReturnAudit, meta: { title: '退货处理', role: 'merchant' } },
      { path: 'merchant/commission', component: MerchantCommission, meta: { title: '等级与手续费', role: 'merchant' } },
      // 管理员
      { path: 'admin/user-audit', component: UserAudit, meta: { title: '用户审核', role: 'admin' } },
      { path: 'admin/merchant-audit', component: MerchantAudit, meta: { title: '商家审核', role: 'admin' } },
      { path: 'admin/product-audit', component: ProductAudit, meta: { title: '商品审核', role: 'admin' } },
      { path: 'admin/merchants', component: MerchantManage, meta: { title: '商家管理', role: 'admin' } },
      { path: 'admin/banners', component: Banners, meta: { title: '轮播图管理', role: 'admin' } },
      { path: 'admin/merchant-level', component: MerchantLevel, meta: { title: '商家等级', role: 'admin' } },
      { path: 'admin/recharge', component: Recharge, meta: { title: '钱包充值', role: 'admin' } },
      { path: 'admin/user-manage', component: UserManage, meta: { title: '用户管理', role: 'admin' } }
    ]
  },
  { path: '/:pathMatch(.*)*', redirect: '/home' }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

// 全局前置守卫：登录鉴权 + 角色权限控制
router.beforeEach((to, from, next) => {
  const userStore = useUserStore()

  // 已登录用户访问登录/注册页，重定向到首页
  if ((to.path === '/login' || to.path === '/register') && userStore.isLogin) {
    next('/home')
    return
  }

  // 需要角色鉴权的路由（meta.role 指定了角色）
  if (to.meta.role) {
    // 未登录 → 跳登录页
    if (!userStore.isLogin) {
      next('/login')
      return
    }
    // 角色不匹配 → 回首页（无权访问其他角色页面）
    if (userStore.role !== to.meta.role) {
      next('/home')
      return
    }
  }

  next()
})

export default router
