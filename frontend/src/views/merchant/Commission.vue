<template>
  <div class="commission-page">
    <el-card shadow="never">
      <template #header>
        店铺等级与手续费
        <el-button link type="primary" style="float: right" @click="loadAll">刷新</el-button>
      </template>

      <el-row :gutter="12" class="stat-row">
        <el-col :span="6">
          <el-card shadow="never">
            <div class="stat-label">当前等级</div>
            <div class="stat-value">L{{ overview.level || '-' }}</div>
            <div class="stat-sub">
              费率 {{ percent(overview.feeRate) }}
              <el-tag size="small" :type="overview.levelSource === 1 ? 'success' : 'info'">
                {{ overview.levelSource === 1 ? '系统评估' : '人工设置' }}
              </el-tag>
            </div>
          </el-card>
        </el-col>
        <el-col :span="6">
          <el-card shadow="never">
            <div class="stat-label">近{{ overview.windowDays || 90 }}天成交额（已结算，不含退款）</div>
            <div class="stat-value">￥{{ money(overview.gmv) }}</div>
            <div class="stat-sub">{{ overview.orderCount || 0 }} 单已结算</div>
          </el-card>
        </el-col>
        <el-col :span="6">
          <el-card shadow="never">
            <div class="stat-label">满意度（商品+服务评价）</div>
            <div class="stat-value">
              {{ overview.satisfaction === null || overview.satisfaction === undefined ? '暂无' : overview.satisfaction }}
            </div>
            <div class="stat-sub">{{ overview.reviewCount || 0 }} 条评价</div>
          </el-card>
        </el-col>
        <el-col :span="6">
          <el-card shadow="never">
            <div class="stat-label">退货率</div>
            <div class="stat-value">{{ overview.returnRate || 0 }}%</div>
            <div class="stat-sub">当前达标等级 L{{ overview.eligibleLevel || 1 }}</div>
          </el-card>
        </el-col>
      </el-row>

      <el-alert
        v-if="overview.sampleEnough === false"
        :title="`样本不足：已结算 ${overview.orderCount || 0} 单（需≥${overview.minOrders}）、评价 ${overview.reviewCount || 0} 条（需≥${overview.minReviews}），系统暂不出等级建议。`"
        type="warning"
        :closable="false"
        style="margin: 12px 0"
      />
      <el-alert
        v-else-if="overview.pendingEval"
        :title="`系统建议：L${overview.pendingEval.oldLevel} → L${overview.pendingEval.suggestLevel}，等待管理员确认。原因：${overview.pendingEval.reason}`"
        type="info"
        :closable="false"
        style="margin: 12px 0"
      />
      <el-alert
        v-if="overview.levelLockUntil"
        :title="`人工调整保护期内（至 ${dateOnly(overview.levelLockUntil)}），期间不参与自动等级评估。`"
        type="info"
        :closable="false"
        style="margin: 12px 0"
      />

      <el-card v-if="overview.nextLevelGap" shadow="never" header="距离下一等级" class="gap-card">
        <div class="gap-line">
          目标 L{{ overview.nextLevelGap.level }}（费率 {{ percent(overview.nextLevelGap.feeRate) }}）：
          <span v-if="Number(overview.nextLevelGap.gmvNeed) > 0">还需成交额 ￥{{ money(overview.nextLevelGap.gmvNeed) }}；</span>
          <span v-if="Number(overview.nextLevelGap.orderNeed) > 0">还需 {{ overview.nextLevelGap.orderNeed }} 单；</span>
          <span v-if="Number(overview.nextLevelGap.satisfactionNeed) > 0">满意度还需提升 {{ overview.nextLevelGap.satisfactionNeed }}；</span>
          <span v-if="Number(overview.nextLevelGap.returnRateExcess) > 0">退货率需降低 {{ overview.nextLevelGap.returnRateExcess }}%；</span>
          <span v-if="nextLevelReached" class="reached">已满足下一等级门槛</span>
        </div>
      </el-card>
    </el-card>

    <el-card shadow="never" style="margin-top: 16px">
      <template #header>手续费明细（含整单退货冲正说明）</template>
      <el-table :data="records" border size="small">
        <el-table-column prop="orderNo" label="订单号" min-width="170" />
        <el-table-column prop="productName" label="商品" min-width="140" />
        <el-table-column label="商品小计" width="100">
          <template #default="{ row }">￥{{ money(row.amount) }}</template>
        </el-table-column>
        <el-table-column label="费率" width="80">
          <template #default="{ row }">{{ percent(row.feeRate) }}</template>
        </el-table-column>
        <el-table-column label="手续费" width="90">
          <template #default="{ row }">￥{{ money(row.feeAmount) }}</template>
        </el-table-column>
        <el-table-column label="结算到账" width="100">
          <template #default="{ row }">￥{{ money(row.settleAmount) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag size="small" :type="Number(row.status) === 1 ? 'success' : 'danger'">
              {{ Number(row.status) === 1 ? '已结算' : '已退款' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="feeNote" label="手续费说明" min-width="180" />
        <el-table-column label="结算时间" width="170">
          <template #default="{ row }">{{ dateTime(row.settleTime) }}</template>
        </el-table-column>
      </el-table>
      <el-empty v-if="records.length === 0" description="暂无已结算记录" />
    </el-card>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { getMerchantCommissionOverview, listMerchantCommissionRecords } from '@/api/commission'

const overview = ref({})
const records = ref([])

const nextLevelReached = computed(() => {
  const gap = overview.value.nextLevelGap
  if (!gap) return false
  return Number(gap.gmvNeed) <= 0 && Number(gap.orderNeed) <= 0
    && Number(gap.satisfactionNeed) <= 0 && Number(gap.returnRateExcess) <= 0
})

function percent(rate) {
  return `${(Number(rate || 0) * 100).toFixed(2)}%`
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
  const [detail, list] = await Promise.all([
    getMerchantCommissionOverview(),
    listMerchantCommissionRecords()
  ])
  overview.value = detail || {}
  records.value = list || []
}

onMounted(loadAll)
</script>

<style scoped>
.stat-row {
  margin-bottom: 4px;
}
.stat-label {
  color: #909399;
  font-size: 13px;
  margin-bottom: 6px;
  min-height: 18px;
}
.stat-value {
  font-size: 22px;
  font-weight: 600;
  color: #303133;
}
.stat-sub {
  margin-top: 6px;
  color: #909399;
  font-size: 12px;
}
.gap-card {
  margin-top: 12px;
}
.gap-line {
  color: #606266;
  line-height: 1.8;
}
.reached {
  color: #67c23a;
  font-weight: 600;
}
</style>
