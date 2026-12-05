<template>
  <div>
    <!-- 钱包余额与积分卡片 -->
    <el-row :gutter="16">
      <el-col :span="12">
        <el-card shadow="never" class="wallet-card">
          <div class="wallet-label">钱包余额</div>
          <div class="wallet-value">￥{{ wallet.balance ?? '0.00' }}</div>
          <el-button type="primary" size="small" @click="openRecharge">充值</el-button>
        </el-card>
      </el-col>
      <el-col :span="12">
        <el-card shadow="never" class="wallet-card">
          <div class="wallet-label">我的积分</div>
          <div class="wallet-value">{{ wallet.points ?? 0 }}</div>
          <div class="wallet-tip">消费 1 元得 1 积分，100 积分可抵扣 1 元</div>
        </el-card>
      </el-col>
    </el-row>

    <!-- 收支流水 -->
    <el-card shadow="never" class="records-card">
      <template #header>收支流水</template>
      <el-empty v-if="records.length === 0" description="暂无流水记录" />
      <el-table v-else :data="records" border>
        <el-table-column prop="typeText" label="类型" width="100" />
        <el-table-column label="金额" width="120">
          <template #default="{ row }">
            <span :class="row.amount >= 0 ? 'income' : 'expense'">
              {{ row.amount >= 0 ? '+' : '' }}{{ row.amount }}
            </span>
          </template>
        </el-table-column>
        <el-table-column prop="balanceAfter" label="变动后余额" width="140" />
        <el-table-column prop="remark" label="备注" />
        <el-table-column prop="createTime" label="时间" width="180" />
      </el-table>
    </el-card>

    <!-- 模拟充值对话框 -->
    <el-dialog v-model="rechargeVisible" title="钱包充值" width="420px" :close-on-click-modal="false">
      <el-form label-width="80px" @submit.prevent>
        <el-form-item label="快捷金额">
          <el-button
            v-for="a in presetAmounts"
            :key="a"
            size="small"
            :type="rechargeForm.amount === a ? 'primary' : ''"
            @click="rechargeForm.amount = a"
          >
            {{ a }} 元
          </el-button>
        </el-form-item>
        <el-form-item label="充值金额">
          <el-input-number
            v-model="rechargeForm.amount"
            :min="0.01"
            :max="5000"
            :precision="2"
            :step="10"
            controls-position="right"
            style="width: 100%"
          />
        </el-form-item>
        <div class="recharge-tip">模拟充值，单笔 0.01 ~ 5000 元，单日累计不超过 20000 元；充值不赠送积分。</div>
      </el-form>
      <template #footer>
        <el-button @click="rechargeVisible = false">取消</el-button>
        <el-button type="primary" :loading="recharging" @click="submitRecharge">确认充值</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { getWallet, listWalletRecords, rechargeWallet } from '@/api/wallet'

const wallet = reactive({ balance: 0, points: 0 })
const records = ref([])

// 充值对话框
const rechargeVisible = ref(false)
const recharging = ref(false)
const presetAmounts = [50, 100, 200, 500]
const rechargeForm = reactive({ amount: 100, requestNo: '' })

// 收支类型映射
const TYPE = { 1: '充值', 2: '消费', 3: '收入', 4: '退款' }

async function loadWallet() {
  // 余额与流水互不依赖，并行请求；任一失败则不改动已有数据
  const [data, recData] = await Promise.all([
    getWallet(),
    listWalletRecords({ page: 1, size: 50 })
  ])
  Object.assign(wallet, data || {})
  // 后端返回的是流水数组（非分页对象），两种形态都兼容
  const list = Array.isArray(recData) ? recData : (recData?.records || [])
  records.value = list.map((r) => ({
    ...r,
    typeText: TYPE[r.type] || '其他'
  }))
}

// 生成客户端幂等号：一次充值提交一个，失败重试复用同一个，防止重复加钱
function createRequestNo() {
  if (window.crypto && window.crypto.randomUUID) {
    return window.crypto.randomUUID()
  }
  return `${Date.now().toString(36)}-${Math.random().toString(36).slice(2, 12)}`
}

function openRecharge() {
  rechargeForm.amount = 100
  rechargeForm.requestNo = createRequestNo()
  rechargeVisible.value = true
}

async function submitRecharge() {
  if (recharging.value) return
  const amount = Number(rechargeForm.amount)
  if (!amount || amount < 0.01 || amount > 5000) {
    ElMessage.warning('充值金额需在 0.01 ~ 5000 元之间')
    return
  }
  recharging.value = true
  try {
    await rechargeWallet({ amount, requestNo: rechargeForm.requestNo })
    rechargeVisible.value = false
    ElMessage.success('充值成功')
    await loadWallet()
  } finally {
    recharging.value = false
  }
}

onMounted(loadWallet)
</script>

<style scoped>
.wallet-card {
  text-align: center;
  padding: 20px 0;
}
.wallet-label {
  color: #909399;
  font-size: 14px;
}
.wallet-value {
  font-size: 32px;
  font-weight: bold;
  color: #409eff;
  margin: 8px 0;
}
.wallet-tip {
  font-size: 12px;
  color: #c0c4cc;
}
.records-card {
  margin-top: 16px;
}
.income {
  color: #67c23a;
}
.expense {
  color: #f56c6c;
}
.recharge-tip {
  font-size: 12px;
  color: #c0c4cc;
  line-height: 1.6;
  padding-left: 80px;
}
</style>
