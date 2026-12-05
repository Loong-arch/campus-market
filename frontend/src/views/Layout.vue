<template>
  <el-container class="layout">
    <el-header class="header">
      <div class="logo" @click="$router.push('/home')">校园二手交易市场</div>

      <el-menu
        mode="horizontal"
        :default-active="activeMenu"
        router
        class="nav-menu"
        :ellipsis="false"
      >
        <el-menu-item index="/home">首页</el-menu-item>

        <!-- 普通用户菜单 -->
        <template v-if="userStore.isUser">
          <el-menu-item index="/user/cart">
            <el-badge :value="badgeOf('/user/cart')" :max="99" :hidden="!badgeOf('/user/cart')">购物车</el-badge>
          </el-menu-item>
          <el-menu-item index="/user/orders">
            <el-badge :value="badgeOf('/user/orders')" :max="99" :hidden="!badgeOf('/user/orders')">我的订单</el-badge>
          </el-menu-item>
          <el-menu-item index="/user/bargains">
            <el-badge :value="badgeOf('/user/bargains')" :max="99" :hidden="!badgeOf('/user/bargains')">我的议价</el-badge>
          </el-menu-item>
          <el-menu-item index="/user/wallet">我的钱包</el-menu-item>
          <el-menu-item index="/user/reviews">
            <el-badge :value="badgeOf('/user/reviews')" :max="99" :hidden="!badgeOf('/user/reviews')">我的评价</el-badge>
          </el-menu-item>
        </template>

        <!-- 商家后台菜单 -->
        <template v-if="userStore.isMerchant">
          <el-menu-item index="/merchant/dashboard">店铺工作台</el-menu-item>
          <el-menu-item index="/merchant/publish">发布商品</el-menu-item>
          <el-menu-item index="/merchant/products">
            <el-badge :value="badgeOf('/merchant/products')" :max="99" :hidden="!badgeOf('/merchant/products')">商品管理</el-badge>
          </el-menu-item>
          <el-menu-item index="/merchant/orders">
            <el-badge :value="badgeOf('/merchant/orders')" :max="99" :hidden="!badgeOf('/merchant/orders')">订单管理</el-badge>
          </el-menu-item>
          <el-menu-item index="/merchant/buyer-reviews">
            <el-badge :value="badgeOf('/merchant/buyer-reviews')" :max="99" :hidden="!badgeOf('/merchant/buyer-reviews')">买家评价</el-badge>
          </el-menu-item>
          <el-menu-item index="/merchant/blacklist">买家黑名单</el-menu-item>
          <el-menu-item index="/merchant/bargains">
            <el-badge :value="badgeOf('/merchant/bargains')" :max="99" :hidden="!badgeOf('/merchant/bargains')">议价处理</el-badge>
          </el-menu-item>
          <el-menu-item index="/merchant/returns">
            <el-badge :value="badgeOf('/merchant/returns')" :max="99" :hidden="!badgeOf('/merchant/returns')">退货处理</el-badge>
          </el-menu-item>
          <el-menu-item index="/merchant/commission">等级与手续费</el-menu-item>
        </template>

        <!-- 管理员菜单 -->
        <template v-if="userStore.isAdmin">
          <el-menu-item index="/admin/user-audit">
            <el-badge :value="badgeOf('/admin/user-audit')" :max="99" :hidden="!badgeOf('/admin/user-audit')">用户审核</el-badge>
          </el-menu-item>
          <el-menu-item index="/admin/merchant-audit">
            <el-badge :value="badgeOf('/admin/merchant-audit')" :max="99" :hidden="!badgeOf('/admin/merchant-audit')">商家审核</el-badge>
          </el-menu-item>
          <el-menu-item index="/admin/product-audit">
            <el-badge :value="badgeOf('/admin/product-audit')" :max="99" :hidden="!badgeOf('/admin/product-audit')">商品审核</el-badge>
          </el-menu-item>
          <el-menu-item index="/admin/user-manage">用户管理</el-menu-item>
          <el-menu-item index="/admin/merchants">商家管理</el-menu-item>
          <el-menu-item index="/admin/banners">轮播图管理</el-menu-item>
          <el-menu-item index="/admin/merchant-level">商家等级</el-menu-item>
          <el-menu-item index="/admin/recharge">钱包充值</el-menu-item>
        </template>
      </el-menu>

      <div class="right">
        <template v-if="userStore.isLogin">
          <el-dropdown @command="handleCommand">
            <span class="user-info" :title="idTip">
              <el-icon><User /></el-icon>
              {{ roleName }}
              <span class="user-id">{{ idLabel }}：{{ formatIdentity(userStore.role, userStore.userId) }}</span>
            </span>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="logout">退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </template>
        <template v-else>
          <el-button link type="primary" @click="$router.push('/login')">登录</el-button>
          <el-button link type="primary" @click="$router.push('/register')">注册</el-button>
        </template>
      </div>
    </el-header>

    <el-main class="main">
      <!-- 商家端顶部提示：封禁到期时间 / 暂停营业，不加红点 -->
      <template v-if="userStore.isMerchant">
        <el-alert
          v-if="punishment.banned"
          class="punish-alert"
          type="error"
          :closable="false"
          show-icon
          :title="`账号处于封禁期（至 ${formatTime(punishment.banUntil)}），期间可登录处理订单与退货，但不能发布新商品${punishment.banReason ? '；原因：' + punishment.banReason : ''}`"
        />
        <el-alert
          v-if="punishment.shopClosed"
          class="punish-alert"
          type="warning"
          :closable="false"
          show-icon
          :title="`店铺已暂停营业，前台店铺与商品暂不可见，期间可处理订单与退货${punishment.closeReason ? '；原因：' + punishment.closeReason : ''}`"
        />
      </template>
      <router-view />
    </el-main>
  </el-container>
</template>

<script setup>
import { computed, ref, onMounted, onBeforeUnmount, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useUserStore } from '@/store/user'
import { formatIdentity } from '@/utils/identity'
import { getBadgeCounts } from '@/api/badge'
import { getMerchantPunishmentStatus } from '@/api/shop'
import { onBadgeRefresh } from '@/utils/refresh'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

// 当前激活菜单项
const activeMenu = computed(() => route.path)

// 导航红点：key 为菜单路由，value 为待处理数量
const badges = ref({})
let badgeTimer = null
let offBadgeRefresh = null

function badgeOf(path) {
  return badges.value[path] || 0
}

// 一次请求拿全部模块数量；失败静默，不影响导航
async function loadBadges() {
  if (!userStore.isLogin) return
  try {
    badges.value = (await getBadgeCounts()) || {}
  } catch (e) {
    badges.value = {}
  }
}

// 商家处罚状态：封禁到期时间与暂停营业状态，失败静默
const punishment = ref({ banned: false, banUntil: null, banReason: null, shopClosed: false, closeReason: null })

async function loadPunishmentStatus() {
  if (!userStore.isMerchant) return
  try {
    punishment.value = (await getMerchantPunishmentStatus()) || punishment.value
  } catch (e) {
    // 忽略，不影响导航
  }
}

function formatTime(time) {
  return time ? String(time).replace('T', ' ').slice(0, 16) : ''
}

// 每 60 秒刷新一次，避免高频轮询；切换页面时顺带刷新，处理完返回菜单可及时变化
onMounted(() => {
  loadBadges()
  loadPunishmentStatus()
  badgeTimer = setInterval(loadBadges, 60000)
  // 页面内操作成功后广播刷新红点，复用同一接口，不新增轮询
  offBadgeRefresh = onBadgeRefresh(loadBadges)
})
onBeforeUnmount(() => {
  if (badgeTimer) clearInterval(badgeTimer)
  if (offBadgeRefresh) offBadgeRefresh()
})
watch(() => route.path, () => {
  loadBadges()
  loadPunishmentStatus()
})

// 角色中文名
const roleName = computed(() => {
  return { user: '普通用户', merchant: '商家', admin: '管理员' }[userStore.role] || '用户'
})

// 当前登录账号在自己的 ID 名称（用户U/商家M/管理员A 三套独立编号，可能同号，必须标清前缀）
const idLabel = computed(() => {
  return { user: '用户ID', merchant: '商家ID', admin: '管理员ID' }[userStore.role] || 'ID'
})

// 悬停说明编号规则与用途：管理员代充值/审核等操作需要它
const idTip = computed(() => `${idLabel.value}由系统分配（U=用户，M=商家，A=管理员），管理员代充值、审核等操作时需要核对此编号`)

function handleCommand(command) {
  if (command === 'logout') {
    userStore.logout()
    ElMessage.success('已退出登录')
    router.push('/login')
  }
}
</script>

<style scoped>
.layout {
  min-height: 100vh;
}
.header {
  display: flex;
  align-items: center;
  gap: 20px;
  background: #fff;
  border-bottom: 1px solid #e4e7ed;
  padding: 0 20px;
}
.logo {
  font-size: 18px;
  font-weight: bold;
  color: #409eff;
  cursor: pointer;
  white-space: nowrap;
}
.nav-menu {
  flex: 1;
  border-bottom: none;
}
/* 红点位置修正：菜单项行高为 60px，el-badge 默认 top:0 + translateY(-50%)
   会让角标顶到页头外并被裁掉；这里整体下移，并提升层级避免被 hover/选中态背景盖住 */
.nav-menu :deep(.el-badge__content.is-fixed) {
  top: 22px;
  right: calc(2px + var(--el-badge-size) / 2);
  z-index: 5;
}
.right {
  white-space: nowrap;
}
.user-info {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  cursor: pointer;
  color: #303133;
}
.user-id {
  margin-left: 4px;
  font-size: 12px;
  color: #909399;
}
.main {
  background: #f5f7fa;
  padding: 20px;
}
.punish-alert {
  margin-bottom: 12px;
}
</style>
