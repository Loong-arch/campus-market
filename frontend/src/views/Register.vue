<template>
  <div class="auth-page">
    <el-card class="auth-card wide">
      <h2 class="title">注册</h2>

      <el-tabs v-model="activeTab">
        <!-- 普通用户注册 -->
        <el-tab-pane label="普通用户注册" name="user">
          <el-form ref="userFormRef" :model="userForm" :rules="userRules" label-width="90px">
            <el-form-item label="账号" prop="username">
              <el-input v-model="userForm.username" placeholder="3-50位" />
            </el-form-item>
            <el-form-item label="密码" prop="password">
              <el-input v-model="userForm.password" type="password" show-password placeholder="6-50位" />
            </el-form-item>
            <el-form-item label="确认密码" prop="confirmPassword">
              <el-input v-model="userForm.confirmPassword" type="password" show-password />
            </el-form-item>
            <el-form-item label="姓名" prop="name">
              <el-input v-model="userForm.name" />
            </el-form-item>
            <el-form-item label="手机号" prop="phone">
              <el-input v-model="userForm.phone" />
            </el-form-item>
            <el-form-item label="邮箱">
              <el-input v-model="userForm.email" />
            </el-form-item>
            <el-form-item label="城市">
              <el-input v-model="userForm.city" />
            </el-form-item>
            <el-form-item label="性别">
              <el-radio-group v-model="userForm.gender">
                <el-radio :label="1">男</el-radio>
                <el-radio :label="2">女</el-radio>
              </el-radio-group>
            </el-form-item>
            <el-form-item label="银行账号" prop="bankAccount">
              <el-input v-model="userForm.bankAccount" placeholder="16位数字" maxlength="16" />
            </el-form-item>
            <el-form-item label="验证码" prop="captchaCode">
              <div class="captcha-row">
                <el-input v-model="userForm.captchaCode" placeholder="请输入验证码" />
                <img :src="captchaUrl" class="captcha-img" title="点击刷新" @click="refreshCaptcha" />
              </div>
            </el-form-item>
            <el-form-item>
              <el-button type="primary" :loading="loading" @click="submitUser">提交注册</el-button>
              <el-button @click="$router.push('/login')">返回登录</el-button>
            </el-form-item>
          </el-form>
        </el-tab-pane>

        <!-- 商家注册 -->
        <el-tab-pane label="商家注册" name="merchant">
          <el-form ref="merchantFormRef" :model="merchantForm" :rules="merchantRules" label-width="90px">
            <el-form-item label="账号" prop="username">
              <el-input v-model="merchantForm.username" placeholder="3-50位" />
            </el-form-item>
            <el-form-item label="密码" prop="password">
              <el-input v-model="merchantForm.password" type="password" show-password placeholder="6-50位" />
            </el-form-item>
            <el-form-item label="确认密码" prop="confirmPassword">
              <el-input v-model="merchantForm.confirmPassword" type="password" show-password />
            </el-form-item>
            <el-form-item label="姓名" prop="name">
              <el-input v-model="merchantForm.name" />
            </el-form-item>
            <el-form-item label="手机号" prop="phone">
              <el-input v-model="merchantForm.phone" />
            </el-form-item>
            <el-form-item label="性别">
              <el-radio-group v-model="merchantForm.gender">
                <el-radio :label="1">男</el-radio>
                <el-radio :label="2">女</el-radio>
              </el-radio-group>
            </el-form-item>
            <el-form-item label="银行账号" prop="bankAccount">
              <el-input v-model="merchantForm.bankAccount" placeholder="16位数字" maxlength="16" />
            </el-form-item>
            <el-form-item label="店铺名称" prop="shopName">
              <el-input v-model="merchantForm.shopName" />
            </el-form-item>
            <el-form-item label="营业执照" prop="businessLicense">
              <el-upload
                :auto-upload="false"
                :limit="1"
                list-type="picture-card"
                accept="image/*"
                :on-change="(f) => (merchantForm.businessLicense = f.raw)"
                :on-remove="() => (merchantForm.businessLicense = null)"
              >
                <el-icon><Plus /></el-icon>
              </el-upload>
            </el-form-item>
            <el-form-item label="身份证" prop="idCard">
              <el-upload
                :auto-upload="false"
                :limit="1"
                list-type="picture-card"
                accept="image/*"
                :on-change="(f) => (merchantForm.idCard = f.raw)"
                :on-remove="() => (merchantForm.idCard = null)"
              >
                <el-icon><Plus /></el-icon>
              </el-upload>
            </el-form-item>
            <el-form-item label="验证码" prop="captchaCode">
              <div class="captcha-row">
                <el-input v-model="merchantForm.captchaCode" placeholder="请输入验证码" />
                <img :src="captchaUrl" class="captcha-img" title="点击刷新" @click="refreshCaptcha" />
              </div>
            </el-form-item>
            <el-form-item>
              <el-button type="primary" :loading="loading" @click="submitMerchant">提交注册</el-button>
              <el-button @click="$router.push('/login')">返回登录</el-button>
            </el-form-item>
          </el-form>
        </el-tab-pane>
      </el-tabs>
    </el-card>
  </div>
</template>

<script setup>
import { ref, reactive, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { registerUser, registerMerchant, getCaptchaUrl } from '@/api/auth'

const router = useRouter()
const activeTab = ref('user')
const loading = ref(false)
const captchaUrl = ref(getCaptchaUrl())

const userFormRef = ref()
const merchantFormRef = ref()

// 普通用户注册表单
const userForm = reactive({
  username: '', password: '', confirmPassword: '', name: '',
  phone: '', email: '', city: '', gender: 1, bankAccount: '', captchaCode: ''
})

// 商家注册表单（营业执照/身份证为 File 对象）
const merchantForm = reactive({
  username: '', password: '', confirmPassword: '', name: '', phone: '',
  gender: 1, bankAccount: '', shopName: '', captchaCode: '',
  businessLicense: null, idCard: null
})

const phoneRule = { pattern: /^1[3-9]\d{9}$/, message: '手机号格式不正确', trigger: 'blur' }
const bankRule = { pattern: /^\d{16}$/, message: '银行账号需为16位数字', trigger: 'blur' }

const userRules = {
  username: [{ required: true, message: '请输入账号', trigger: 'blur' }, { min: 3, max: 50, message: '3-50位', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }, { min: 6, message: '至少6位', trigger: 'blur' }],
  confirmPassword: [{ required: true, message: '请确认密码', trigger: 'blur' }, { validator: (r, v, cb) => v === userForm.password ? cb() : cb(new Error('两次密码不一致')), trigger: 'blur' }],
  name: [{ required: true, message: '请输入姓名', trigger: 'blur' }],
  phone: [{ required: true, message: '请输入手机号', trigger: 'blur' }, phoneRule],
  bankAccount: [{ required: true, message: '请输入银行账号', trigger: 'blur' }, bankRule],
  captchaCode: [{ required: true, message: '请输入验证码', trigger: 'blur' }]
}

const merchantRules = {
  username: [{ required: true, message: '请输入账号', trigger: 'blur' }, { min: 3, max: 50, message: '3-50位', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }, { min: 6, message: '至少6位', trigger: 'blur' }],
  confirmPassword: [{ required: true, message: '请确认密码', trigger: 'blur' }, { validator: (r, v, cb) => v === merchantForm.password ? cb() : cb(new Error('两次密码不一致')), trigger: 'blur' }],
  name: [{ required: true, message: '请输入姓名', trigger: 'blur' }],
  phone: [{ required: true, message: '请输入手机号', trigger: 'blur' }, phoneRule],
  bankAccount: [{ required: true, message: '请输入银行账号', trigger: 'blur' }, bankRule],
  shopName: [{ required: true, message: '请输入店铺名称', trigger: 'blur' }],
  captchaCode: [{ required: true, message: '请输入验证码', trigger: 'blur' }]
}

// 切换 tab 时刷新验证码（session 中验证码为单一值，切换需重新获取）
watch(activeTab, () => refreshCaptcha())

function refreshCaptcha() {
  captchaUrl.value = getCaptchaUrl()
}

async function submitUser() {
  await userFormRef.value.validate()
  loading.value = true
  try {
    const { confirmPassword, ...payload } = userForm
    await registerUser(payload)
    ElMessage.success('注册成功，请等待管理员审核')
    router.push('/login')
  } finally {
    loading.value = false
  }
}

async function submitMerchant() {
  await merchantFormRef.value.validate()
  if (!merchantForm.businessLicense || !merchantForm.idCard) {
    ElMessage.warning('请上传营业执照和身份证图片')
    return
  }
  loading.value = true
  try {
    // 组装 multipart 表单
    const fd = new FormData()
    const { confirmPassword, businessLicense, idCard, ...fields } = merchantForm
    Object.keys(fields).forEach((k) => fd.append(k, fields[k]))
    fd.append('businessLicense', businessLicense)
    fd.append('idCard', idCard)
    await registerMerchant(fd)
    ElMessage.success('注册成功，请等待管理员审核')
    router.push('/login')
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.auth-page {
  display: flex;
  align-items: center;
  justify-content: center;
  min-height: 100vh;
  padding: 20px 0;
  background: linear-gradient(135deg, #e0f0ff 0%, #f5f7fa 100%);
}
.auth-card {
  width: 520px;
}
.auth-card.wide {
  width: 560px;
}
.title {
  text-align: center;
  margin-bottom: 16px;
  color: #409eff;
}
.captcha-row {
  display: flex;
  gap: 8px;
  align-items: center;
}
.captcha-img {
  height: 40px;
  width: 120px;
  cursor: pointer;
  border: 1px solid #dcdfe6;
  border-radius: 4px;
}
</style>
