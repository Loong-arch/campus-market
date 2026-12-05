<template>
  <el-card shadow="never">
    <template #header>发布商品</template>
    <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
      <el-form-item label="商品名称" prop="name">
        <el-input v-model="form.name" placeholder="请输入商品名称" />
      </el-form-item>
      <el-form-item label="商品类别" prop="category">
        <el-input v-model="form.category" placeholder="如：数码、图书、衣物" />
      </el-form-item>
      <el-row :gutter="16">
        <el-col :span="12">
          <el-form-item label="原价" prop="originalPrice">
            <el-input-number v-model="form.originalPrice" :min="0" :precision="2" style="width: 100%" />
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="折扣价" prop="discountPrice">
            <el-input-number v-model="form.discountPrice" :min="0" :precision="2" style="width: 100%" />
          </el-form-item>
        </el-col>
      </el-row>
      <el-form-item label="尺寸">
        <el-input v-model="form.size" placeholder="如：6.1英寸 / L码" />
      </el-form-item>
      <el-form-item label="新旧程度">
        <el-select v-model="form.conditionLevel" placeholder="选择新旧程度" style="width: 100%">
          <el-option label="全新" :value="1" />
          <el-option label="九成新" :value="2" />
          <el-option label="八成新" :value="3" />
          <el-option label="七成新" :value="4" />
          <el-option label="六成新及以下" :value="5" />
        </el-select>
      </el-form-item>
      <el-form-item label="库存" prop="stock">
        <el-input-number v-model="form.stock" :min="1" style="width: 100%" />
      </el-form-item>
      <el-form-item label="是否议价">
        <el-switch v-model="allowBargain" active-text="允许议价" />
      </el-form-item>
      <el-form-item label="使用说明">
        <el-input v-model="form.description" type="textarea" :rows="4" placeholder="商品使用情况、瑕疵说明等" />
      </el-form-item>
      <el-form-item label="商品图片" prop="images">
        <ImageUpload v-model="images" :limit="5" />
      </el-form-item>
      <el-form-item>
        <el-button type="primary" :loading="submitting" @click="handleSubmit">发布商品</el-button>
      </el-form-item>
    </el-form>
  </el-card>
</template>

<script setup>
import { ref, reactive } from 'vue'
import { ElMessage } from 'element-plus'
import ImageUpload from '@/components/ImageUpload.vue'
import { publishProduct } from '@/api/product'
import { triggerBadgeRefresh } from '@/utils/refresh'

const formRef = ref()
const submitting = ref(false)
const images = ref([]) // File 对象数组（多图）
const allowBargain = ref(false)

const form = reactive({
  name: '',
  category: '',
  originalPrice: null,
  discountPrice: null,
  size: '',
  description: '',
  stock: 1,
  conditionLevel: 2
})

const rules = {
  name: [{ required: true, message: '请输入商品名称', trigger: 'blur' }],
  category: [{ required: true, message: '请输入商品类别', trigger: 'blur' }],
  originalPrice: [{ required: true, message: '请输入原价', trigger: 'blur' }],
  discountPrice: [{ required: true, message: '请输入折扣价', trigger: 'blur' }],
  stock: [{ required: true, message: '请输入库存', trigger: 'blur' }]
}

// 发布商品：组装 multipart 表单，含多张图片
async function handleSubmit() {
  await formRef.value.validate()
  if (images.value.length === 0) {
    ElMessage.warning('请至少上传一张商品图片')
    return
  }
  submitting.value = true
  try {
    const fd = new FormData()
    Object.keys(form).forEach((k) => fd.append(k, form[k]))
    fd.append('allowBargain', allowBargain.value ? 1 : 0)
    // 多图：images 字段追加多个文件
    images.value.forEach((f) => fd.append('images', f))

    await publishProduct(fd)
    ElMessage.success('发布成功，等待管理员审核')
    // 商品进入待审核，刷新导航红点
    triggerBadgeRefresh()
    // 重置表单
    formRef.value.resetFields()
    images.value = []
  } finally {
    submitting.value = false
  }
}
</script>
