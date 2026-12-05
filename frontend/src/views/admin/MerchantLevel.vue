<template>
  <el-card shadow="never">
    <template #header>商家等级、手续费与费率配置</template>

    <el-tabs v-model="activeTab">
      <!-- ==================== 等级与建议 ==================== -->
      <el-tab-pane label="等级与建议" name="level">
        <el-alert
          title="等级越高费率越高：L1 0.10% / L2 0.20% / L3 0.50% / L4 0.75% / L5 1.00%。系统每月1日自动评估，默认只出建议，管理员确认后生效。"
          type="info"
          :closable="false"
          style="margin-bottom: 12px"
        />
        <div class="toolbar">
          <el-button type="primary" :loading="evaluating" @click="handleEvaluate">立即评估</el-button>
          <el-button @click="loadAll">刷新</el-button>
          <span class="tip">单次最多调整 1 级；升级后 60 天降级保护；连续 2 次不达标才降级；人工调整锁 90 天。</span>
        </div>

        <el-empty v-if="overview.length === 0" description="暂无审核通过的商家" />
        <el-table v-else :data="overview" border>
          <el-table-column label="商家ID（M）" width="105">
            <template #default="{ row }">{{ formatMerchantId(row.id) }}</template>
          </el-table-column>
          <el-table-column prop="shopName" label="店铺名称" min-width="130" />
          <el-table-column label="当前等级/费率" width="150">
            <template #default="{ row }">
              <el-tag>{{ row.level }} 级</el-tag>
              <span class="fee">{{ percent(row.feeRate) }}</span>
            </template>
          </el-table-column>
          <el-table-column label="近窗口 GMV" width="120">
            <template #default="{ row }">￥{{ money(row.gmv) }}</template>
          </el-table-column>
          <el-table-column label="满意度" width="120">
            <template #default="{ row }">
              <span v-if="row.satisfaction !== null && row.satisfaction !== undefined">
                {{ row.satisfaction }}（{{ row.reviewCount }}条）
              </span>
              <span v-else class="muted">暂无评价</span>
            </template>
          </el-table-column>
          <el-table-column label="已结算明细" width="100">
            <template #default="{ row }">{{ row.orderCount }} 单</template>
          </el-table-column>
          <el-table-column label="退货率" width="90">
            <template #default="{ row }">{{ row.returnRate }}%</template>
          </el-table-column>
          <el-table-column label="连续未达标" width="100">
            <template #default="{ row }">{{ row.levelFailStreak || 0 }} 次</template>
          </el-table-column>
          <el-table-column label="来源/保护" width="140">
            <template #default="{ row }">
              <el-tag size="small" :type="row.levelSource === 1 ? 'success' : 'info'">
                {{ row.levelSource === 1 ? '自动' : '手动' }}
              </el-tag>
              <div v-if="row.levelLockUntil" class="muted small">
                锁定至 {{ dateOnly(row.levelLockUntil) }}
              </div>
            </template>
          </el-table-column>
          <el-table-column label="系统建议" width="190">
            <template #default="{ row }">
              <template v-if="row.pendingEval">
                <el-tag type="warning" size="small">
                  L{{ row.pendingEval.oldLevel }} → L{{ row.pendingEval.suggestLevel }}
                </el-tag>
                <div class="muted small">{{ row.pendingEval.reason }}</div>
              </template>
              <span v-else class="muted">无待确认建议</span>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="220" fixed="right">
            <template #default="{ row }">
              <template v-if="row.pendingEval">
                <el-button size="small" type="success" @click="handleConfirm(row.pendingEval, true)">确认</el-button>
                <el-button size="small" @click="handleConfirm(row.pendingEval, false)">忽略</el-button>
              </template>
              <el-select
                :model-value="row.level"
                size="small"
                style="width: 95px; margin-top: 4px"
                @change="(v) => handleManualLevel(row, v)"
              >
                <el-option v-for="n in 5" :key="n" :label="`手动 L${n}`" :value="n" />
              </el-select>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>

      <!-- ==================== 手续费汇总 ==================== -->
      <el-tab-pane label="手续费汇总" name="fee">
        <el-row :gutter="12" class="stat-row">
          <el-col :span="6">
            <el-card shadow="never"><div class="stat-label">平台钱包余额</div>
              <div class="stat-value">￥{{ money(summary.platformBalance) }}</div></el-card>
          </el-col>
          <el-col :span="6">
            <el-card shadow="never"><div class="stat-label">手续费总额（托管快照，含历史）</div>
              <div class="stat-value">￥{{ money(summary.totals && summary.totals.totalFee) }}</div></el-card>
          </el-col>
          <el-col :span="6">
            <el-card shadow="never"><div class="stat-label">已结算手续费</div>
              <div class="stat-value">￥{{ money(summary.totals && summary.totals.settledFee) }}</div></el-card>
          </el-col>
          <el-col :span="6">
            <el-card shadow="never"><div class="stat-label">已退款订单手续费（快照）</div>
              <div class="stat-value">￥{{ money(summary.totals && summary.totals.refundedFee) }}</div></el-card>
          </el-col>
        </el-row>
        <el-alert
          title="“手续费总额”按托管快照统计（历史 6 条已结算记录 0.96 元不补记）；“平台钱包余额”只统计改造后实际入账的净额（含整单退货冲正）。"
          type="warning"
          :closable="false"
          style="margin: 12px 0"
        />

        <el-row :gutter="12">
          <el-col :span="12">
            <el-card shadow="never" header="按商家汇总">
              <el-table :data="summary.byMerchant || []" border size="small">
                <el-table-column prop="shopName" label="店铺" min-width="120" />
                <el-table-column label="手续费" width="110">
                  <template #default="{ row }">￥{{ money(row.feeAmount) }}</template>
                </el-table-column>
                <el-table-column prop="orderCount" label="明细数" width="80" />
              </el-table>
            </el-card>
          </el-col>
          <el-col :span="12">
            <el-card shadow="never" header="按时间汇总（结算月）">
              <el-table :data="summary.byMonth || []" border size="small">
                <el-table-column prop="month" label="月份" width="110" />
                <el-table-column label="手续费" width="110">
                  <template #default="{ row }">￥{{ money(row.feeAmount) }}</template>
                </el-table-column>
                <el-table-column prop="orderCount" label="明细数" width="80" />
              </el-table>
            </el-card>
          </el-col>
        </el-row>

        <el-card shadow="never" header="平台手续费流水（type=5）" style="margin-top: 12px">
          <el-table :data="records" border size="small">
            <el-table-column label="时间" width="170">
              <template #default="{ row }">{{ dateTime(row.createTime) }}</template>
            </el-table-column>
            <el-table-column label="类型" width="110">
              <template #default="{ row }">
                <el-tag size="small" :type="Number(row.amount) >= 0 ? 'success' : 'danger'">
                  {{ Number(row.amount) >= 0 ? '手续费入账' : '退货冲正' }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="金额" width="110">
              <template #default="{ row }">
                <span :class="Number(row.amount) < 0 ? 'negative' : 'positive'">
                  {{ Number(row.amount) >= 0 ? '+' : '' }}{{ money(row.amount) }}
                </span>
              </template>
            </el-table-column>
            <el-table-column label="订单ID" width="90">
              <template #default="{ row }">{{ row.orderId || '-' }}</template>
            </el-table-column>
            <el-table-column prop="remark" label="备注" min-width="200" />
          </el-table>
        </el-card>
      </el-tab-pane>

      <!-- ==================== 费率与门槛 ==================== -->
      <el-tab-pane label="费率与门槛" name="config">
        <el-alert
          title="修改费率只影响之后的结算，已结算订单按托管快照不重算。等级越高费率必须越高或持平，门槛必须单调。"
          type="info"
          :closable="false"
          style="margin-bottom: 12px"
        />
        <el-table :data="levels" border size="small">
          <el-table-column prop="level" label="等级" width="70" />
          <el-table-column label="费率(%)" width="140">
            <template #default="{ row }">
              <el-input-number
                :model-value="percentNumber(row.feeRate)"
                :min="0.01"
                :max="5"
                :step="0.01"
                :precision="2"
                size="small"
                @change="(v) => (row.feeRate = Number((v / 100).toFixed(4)))"
              />
            </template>
          </el-table-column>
          <el-table-column label="GMV门槛(元)" width="140">
            <template #default="{ row }">
              <el-input-number v-model="row.minGmv" :min="0" :step="10" size="small" />
            </template>
          </el-table-column>
          <el-table-column label="满意度门槛" width="130">
            <template #default="{ row }">
              <el-input-number v-model="row.minSatisfaction" :min="0" :max="5" :step="0.1" :precision="2" size="small" />
            </template>
          </el-table-column>
          <el-table-column label="最少明细数" width="120">
            <template #default="{ row }">
              <el-input-number v-model="row.minOrders" :min="0" :step="1" size="small" />
            </template>
          </el-table-column>
          <el-table-column label="退货率上限(%)" width="135">
            <template #default="{ row }">
              <el-input-number v-model="row.maxReturnRate" :min="0" :max="100" :step="1" size="small" />
            </template>
          </el-table-column>
          <el-table-column label="定位/备注" min-width="120">
            <template #default="{ row }">
              <el-input v-model="row.remark" size="small" />
            </template>
          </el-table-column>
        </el-table>
        <el-button type="primary" style="margin-top: 10px" @click="saveLevels">保存费率与门槛</el-button>

        <el-divider content-position="left">评估全局配置</el-divider>
        <el-form :model="config" label-width="190px" class="config-form">
          <el-form-item label="统计窗口（天）">
            <el-input-number v-model="config.windowDays" :min="1" :max="366" />
          </el-form-item>
          <el-form-item label="参与评估最少已结算明细">
            <el-input-number v-model="config.minOrders" :min="1" />
            <span class="form-tip">低于该值只提示样本不足，不出建议</span>
          </el-form-item>
          <el-form-item label="参与评估最少评价条数">
            <el-input-number v-model="config.minReviews" :min="1" />
            <span class="form-tip">商品评价 + 商家评价合计</span>
          </el-form-item>
          <el-form-item label="自动生效">
            <el-switch v-model="config.autoApply" :active-value="1" :inactive-value="0" />
            <span class="form-tip">关闭时为半自动：只出建议，管理员确认后生效</span>
          </el-form-item>
          <el-form-item label="单次最多调整级数">
            <el-input-number v-model="config.maxStep" :min="1" :max="3" />
          </el-form-item>
          <el-form-item label="升级后降级保护（天）">
            <el-input-number v-model="config.downgradeProtectDays" :min="0" />
          </el-form-item>
          <el-form-item label="连续未达标几次才降级">
            <el-input-number v-model="config.downgradeConfirmTimes" :min="1" />
          </el-form-item>
          <el-form-item>
            <el-button type="primary" @click="saveConfig">保存配置</el-button>
          </el-form-item>
        </el-form>
      </el-tab-pane>
    </el-tabs>
  </el-card>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { updateMerchantLevel } from '@/api/admin'
import {
  listMerchantLevels,
  updateMerchantLevels,
  listLevelOverview,
  runLevelEvaluate,
  getCommissionConfig,
  updateCommissionConfig,
  getCommissionSummary,
  listCommissionRecords,
  confirmLevelEval
} from '@/api/commission'
import { formatMerchantId } from '@/utils/identity'

const activeTab = ref('level')
const levels = ref([])
const overview = ref([])
const config = ref({
  windowDays: 90,
  minOrders: 5,
  minReviews: 3,
  autoApply: 0,
  maxStep: 1,
  downgradeProtectDays: 60,
  downgradeConfirmTimes: 2
})
const summary = ref({})
const records = ref([])
const evaluating = ref(false)

function percent(rate) {
  return `${(Number(rate || 0) * 100).toFixed(2)}%`
}
function percentNumber(rate) {
  return Number((Number(rate || 0) * 100).toFixed(2))
}
function money(v) {
  return Number(v || 0).toFixed(2)
}
function dateOnly(v) {
  return v ? String(v).slice(0, 10) : '-'
}
function dateTime(v) {
  return v ? String(v).replace('T', ' ').slice(0, 19) : '-'
}

async function loadAll() {
  const [levelData, overviewData, configData, summaryData, recordData] = await Promise.all([
    listMerchantLevels(),
    listLevelOverview(),
    getCommissionConfig(),
    getCommissionSummary(),
    listCommissionRecords()
  ])
  levels.value = levelData || []
  overview.value = overviewData || []
  config.value = configData || config.value
  summary.value = summaryData || {}
  records.value = recordData || []
}

async function handleEvaluate() {
  evaluating.value = true
  try {
    const count = await runLevelEvaluate()
    ElMessage.success(`评估完成，共评估 ${count} 家商家`)
    await loadAll()
  } finally {
    evaluating.value = false
  }
}

async function handleConfirm(evalRow, approve) {
  await confirmLevelEval(evalRow.id, approve)
  ElMessage.success(approve ? '建议已生效' : '建议已忽略')
  await loadAll()
}

async function handleManualLevel(row, level) {
  await ElMessageBox.confirm(
    `确认将「${row.shopName}」手动调整为 L${level}？手动调整后 90 天内不参与自动评估。`,
    '手动调整等级',
    { type: 'warning' }
  )
  await updateMerchantLevel(row.id, level)
  ElMessage.success('等级已调整并锁定 90 天')
  await loadAll()
}

async function saveLevels() {
  await updateMerchantLevels(levels.value)
  ElMessage.success('费率与门槛已保存，仅影响之后的结算')
  await loadAll()
}

async function saveConfig() {
  await updateCommissionConfig(config.value)
  ElMessage.success('配置已保存')
  await loadAll()
}

onMounted(loadAll)
</script>

<style scoped>
.toolbar {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 12px;
}
.tip {
  color: #909399;
  font-size: 12px;
}
.fee {
  margin-left: 6px;
  color: #606266;
}
.muted {
  color: #909399;
}
.small {
  font-size: 12px;
}
.stat-row {
  margin-bottom: 4px;
}
.stat-label {
  color: #909399;
  font-size: 13px;
  margin-bottom: 6px;
}
.stat-value {
  font-size: 22px;
  font-weight: 600;
  color: #303133;
}
.negative {
  color: #f56c6c;
}
.positive {
  color: #67c23a;
}
.config-form {
  max-width: 720px;
}
.form-tip {
  margin-left: 10px;
  color: #909399;
  font-size: 12px;
}
</style>
