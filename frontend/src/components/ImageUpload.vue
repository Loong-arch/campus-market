<template>
  <!-- 通用多图上传组件：收集本地图片 File 对象，随表单一起提交（不独立上传） -->
  <el-upload
    v-model:file-list="innerFileList"
    :limit="limit"
    :multiple="limit > 1"
    :auto-upload="false"
    :accept="accept"
    list-type="picture-card"
    :on-change="handleChange"
    :on-remove="handleRemove"
    :on-exceed="handleExceed"
    :on-preview="handlePreview"
  >
    <el-icon><Plus /></el-icon>
  </el-upload>

  <!-- 图片预览对话框 -->
  <el-dialog v-model="previewVisible" title="图片预览" width="60%" append-to-body>
    <img :src="previewUrl" style="width: 100%" alt="预览" />
  </el-dialog>
</template>

<script setup>
import { ref } from 'vue'
import { ElMessage } from 'element-plus'

/**
 * 多图上传组件
 * v-model 绑定 File 对象数组，父组件用这些 File 组装 FormData 提交
 * 例：<ImageUpload v-model="images" :limit="5" />
 */
const props = defineProps({
  modelValue: { type: Array, default: () => [] }, // File[] 对象数组
  limit: { type: Number, default: 5 },            // 最多上传张数
  accept: { type: String, default: 'image/*' }
})
const emit = defineEmits(['update:modelValue'])

const innerFileList = ref([])  // el-upload 内部展示用的文件列表
const previewVisible = ref(false)
const previewUrl = ref('')

/** 把 el-upload 文件列表转成 File 对象数组回传给父组件 */
function emitFiles(files) {
  const rawFiles = files.filter((f) => f.raw).map((f) => f.raw)
  emit('update:modelValue', rawFiles)
}

function handleChange(file, files) {
  innerFileList.value = files
  emitFiles(files)
}

function handleRemove(file, files) {
  innerFileList.value = files
  emitFiles(files)
}

function handleExceed() {
  ElMessage.warning(`最多上传 ${props.limit} 张图片`)
}

function handlePreview(file) {
  previewUrl.value = file.url || URL.createObjectURL(file.raw)
  previewVisible.value = true
}
</script>
