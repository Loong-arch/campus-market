<template>
  <el-card shadow="never" class="recharge-card">
    <template #header>钱包充值</template>
    <el-alert
      title="用户ID 可填 U12 或 12（U=用户，M=商家，A=管理员）；请勿填商家ID，用户与商家是两套独立编号，数字可能相同。"
      type="info"
      :closable="false"
      style="margin-bottom: 12px"
    />
    <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
      <el-form-item label="用户ID" prop="userId">
        <el-input v-model="form.userId" clearable placeholder="如 U12 或 12" />
      </el-form-item>
      <el-form-item label="充值金额" prop="amount">
        <el-input-number v-model="form.amount" :min="0.01" :precision="2" style="width: 100%" placeholder="元" />
      </el-form-item>
      <el-form-item>
        <el-button type="primary" :loading="submitting" @click="handleRecharge">确认充值</el-button>
      </el-form-item>
    </el-form>
  </el-card>
</template>

<script setup>
import { ref, reactive } from 'vue'
import { ElMessage } from 'element-plus'
import { recharge } from '@/api/admin'
import { parseUserId } from '@/utils/identity'

const formRef = ref()
const submitting = ref(false)
const form = reactive({ userId: '', amount: null })

const rules = {
  userId: [
    { required: true, message: '请输入用户ID，如 U12 或 12', trigger: 'blur' },
    {
      // 兼容 U12 / u12 / " U 12 " / 12，最终提交给后端的仍是纯数字
      validator: (rule, value, callback) => {
        if (parseUserId(value) === null) {
          callback(new Error('格式不正确：应为 U12 或 12（U 代表用户，M 是商家ID）'))
        } else {
          callback()
        }
      },
      trigger: 'blur'
    }
  ],
  amount: [{ required: true, message: '请输入充值金额', trigger: 'blur' }]
}

// 给用户钱包充值（写入充值流水）
async function handleRecharge() {
  await formRef.value.validate()
  submitting.value = true
  try {
    await recharge({ userId: parseUserId(form.userId), amount: form.amount })
    ElMessage.success('充值成功')
    formRef.value.resetFields()
  } finally {
    submitting.value = false
  }
}
</script>

<style scoped>
.recharge-card {
  max-width: 480px;
}
</style>
