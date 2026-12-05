<template>
  <el-card shadow="never">
    <template #header>
      <div class="head">
        <span>轮播图管理</span>
        <div class="head-ops">
          <el-select
            v-model="statusFilter"
            clearable
            placeholder="全部状态"
            style="width: 140px"
            @change="handleSearch"
          >
            <el-option label="启用" :value="1" />
            <el-option label="停用" :value="0" />
          </el-select>
          <el-button type="primary" @click="openCreate">新增轮播图</el-button>
        </div>
      </div>
    </template>

    <el-table :data="list" v-loading="loading" empty-text="暂无轮播图">
      <el-table-column label="图片" width="170">
        <template #default="{ row }">
          <el-image
            :src="row.imageUrl"
            fit="cover"
            class="thumb"
            :preview-src-list="[row.imageUrl]"
            preview-teleported
          >
            <template #error><div class="thumb-err">无图</div></template>
          </el-image>
        </template>
      </el-table-column>
      <el-table-column label="标题" min-width="120">
        <template #default="{ row }">{{ row.title || '-' }}</template>
      </el-table-column>
      <el-table-column label="跳转目标" min-width="150">
        <template #default="{ row }">
          <el-tag size="small" :type="row.linkType === 1 ? 'primary' : 'success'" effect="plain">
            {{ row.linkType === 1 ? '商品' : '店铺' }}
          </el-tag>
          <span class="target-id">{{ row.linkType === 1 ? '商品ID' : '商家ID' }} {{ row.linkValue }}</span>
        </template>
      </el-table-column>
      <el-table-column prop="sortOrder" label="排序" width="70" />
      <el-table-column label="生效时间" min-width="200">
        <template #default="{ row }">{{ formatRange(row.startTime, row.endTime) }}</template>
      </el-table-column>
      <el-table-column label="状态" width="90">
        <template #default="{ row }">
          <el-switch :model-value="row.status === 1" @change="(v) => handleStatus(row, v)" />
        </template>
      </el-table-column>
      <el-table-column label="操作" width="140">
        <template #default="{ row }">
          <el-button link type="primary" size="small" @click="openEdit(row)">编辑</el-button>
          <el-popconfirm title="确定删除该轮播图？" @confirm="handleDelete(row)">
            <template #reference>
              <el-button link type="danger" size="small">删除</el-button>
            </template>
          </el-popconfirm>
        </template>
      </el-table-column>
    </el-table>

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

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑轮播图' : '新增轮播图'" width="580px">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-form-item label="轮播图片" prop="imageUrl">
          <div>
            <el-upload
              :show-file-list="false"
              :http-request="handleUpload"
              accept="image/*"
            >
              <div v-if="form.imageUrl" class="upload-preview">
                <img :src="form.imageUrl" alt="轮播图" />
                <div class="upload-mask">点击更换</div>
              </div>
              <div v-else class="upload-empty">
                <el-icon><Plus /></el-icon>
                <span>上传图片</span>
              </div>
            </el-upload>
            <div class="tip">
              推荐比例 3:1（如 1200×400），单张不超过 10MB；未按 3:1 上传也能完整显示，多余部分会以页面底色留白
            </div>
          </div>
        </el-form-item>
        <el-form-item label="标题">
          <el-input v-model="form.title" maxlength="100" placeholder="选填，用于后台识别" />
        </el-form-item>
        <el-form-item label="跳转类型" prop="linkType">
          <el-radio-group v-model="form.linkType">
            <el-radio-button :label="1">商品详情</el-radio-button>
            <el-radio-button :label="2">店铺页</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item :label="form.linkType === 1 ? '商品ID' : '商家ID'" prop="linkValue">
          <el-input v-model="form.linkValue" placeholder="填写跳转目标ID" />
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="form.sortOrder" :min="0" :max="9999" />
          <span class="tip inline">数值越小越靠前</span>
        </el-form-item>
        <el-form-item label="生效时间">
          <el-date-picker
            v-model="timeRange"
            type="datetimerange"
            value-format="YYYY-MM-DD HH:mm:ss"
            start-placeholder="开始（空=立即）"
            end-placeholder="结束（空=长期）"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="状态">
          <el-switch v-model="statusSwitch" active-text="启用" inactive-text="停用" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="handleSubmit">保存</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>

<script setup>
import { ref, reactive, onMounted, nextTick } from 'vue'
import { ElMessage } from 'element-plus'
import {
  listAdminBanners,
  createBanner,
  updateBanner,
  updateBannerStatus,
  deleteBanner,
  uploadBannerImage
} from '@/api/banner'

const list = ref([])
const total = ref(0)
const page = ref(1)
const pageSize = 10
const statusFilter = ref(null)
const loading = ref(false)

const dialogVisible = ref(false)
const submitting = ref(false)
const formRef = ref()
const timeRange = ref([])
const statusSwitch = ref(true)

const form = reactive({
  id: null,
  title: '',
  imageUrl: '',
  linkType: 1,
  linkValue: '',
  sortOrder: 0
})

const rules = {
  imageUrl: [{ required: true, message: '请上传轮播图片', trigger: 'change' }],
  linkType: [{ required: true, message: '请选择跳转类型', trigger: 'change' }],
  linkValue: [
    { required: true, message: '请填写跳转目标ID', trigger: 'blur' },
    { pattern: /^\d+$/, message: '目标ID必须为数字', trigger: 'blur' }
  ]
}

async function loadList() {
  loading.value = true
  try {
    const data = await listAdminBanners({
      status: statusFilter.value === null || statusFilter.value === '' ? undefined : statusFilter.value,
      page: page.value,
      size: pageSize
    })
    list.value = data.records || []
    total.value = data.total || 0
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  page.value = 1
  loadList()
}

function handlePageChange(p) {
  page.value = p
  loadList()
}

function resetForm() {
  form.id = null
  form.title = ''
  form.imageUrl = ''
  form.linkType = 1
  form.linkValue = ''
  form.sortOrder = 0
  timeRange.value = []
  statusSwitch.value = true
}

function openCreate() {
  resetForm()
  dialogVisible.value = true
  nextTick(() => formRef.value?.clearValidate())
}

function openEdit(row) {
  form.id = row.id
  form.title = row.title || ''
  form.imageUrl = row.imageUrl || ''
  form.linkType = row.linkType || 1
  form.linkValue = String(row.linkValue || '')
  form.sortOrder = row.sortOrder === null || row.sortOrder === undefined ? 0 : row.sortOrder
  const start = row.startTime ? String(row.startTime).replace('T', ' ').slice(0, 19) : null
  const end = row.endTime ? String(row.endTime).replace('T', ' ').slice(0, 19) : null
  timeRange.value = start || end ? [start, end] : []
  statusSwitch.value = row.status === 1
  dialogVisible.value = true
  nextTick(() => formRef.value?.clearValidate())
}

// 上传图片：复用现有上传与 /upload 静态路径，成功后直接回填 URL
async function handleUpload({ file }) {
  try {
    form.imageUrl = await uploadBannerImage(file)
    ElMessage.success('图片上传成功')
    formRef.value?.validateField('imageUrl')
  } catch (e) {
    // 失败提示由统一请求拦截器给出
  }
}

async function handleSubmit() {
  await formRef.value.validate()
  submitting.value = true
  try {
    const payload = {
      title: form.title,
      imageUrl: form.imageUrl,
      linkType: form.linkType,
      linkValue: form.linkValue,
      sortOrder: form.sortOrder,
      status: statusSwitch.value ? 1 : 0,
      startTime: timeRange.value?.[0] || '',
      endTime: timeRange.value?.[1] || ''
    }
    if (form.id) {
      await updateBanner(form.id, payload)
      ElMessage.success('保存成功')
    } else {
      await createBanner(payload)
      ElMessage.success('新增成功')
    }
    dialogVisible.value = false
    loadList()
  } finally {
    submitting.value = false
  }
}

async function handleStatus(row, enabled) {
  try {
    await updateBannerStatus(row.id, enabled ? 1 : 0)
    ElMessage.success(enabled ? '已启用' : '已停用')
  } finally {
    loadList()
  }
}

async function handleDelete(row) {
  await deleteBanner(row.id)
  ElMessage.success('已删除')
  if (list.value.length === 1 && page.value > 1) {
    page.value -= 1
  }
  loadList()
}

function formatRange(start, end) {
  const s = start ? String(start).replace('T', ' ').slice(0, 16) : ''
  const e = end ? String(end).replace('T', ' ').slice(0, 16) : ''
  if (!s && !e) return '长期有效'
  return `${s || '立即生效'} ~ ${e || '长期'}`
}

onMounted(loadList)
</script>

<style scoped>
.head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.head-ops {
  display: flex;
  gap: 12px;
}
.thumb {
  width: 140px;
  height: 48px;
  border-radius: 4px;
  background: #f5f7fa;
}
.thumb-err {
  width: 100%;
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #c0c4cc;
  font-size: 12px;
}
.target-id {
  margin-left: 8px;
  font-size: 12px;
  color: #909399;
}
.pager {
  display: flex;
  justify-content: center;
  margin-top: 16px;
}
.upload-preview {
  position: relative;
  width: 300px;
  height: 100px;
  border-radius: 6px;
  overflow: hidden;
  border: 1px solid #dcdfe6;
}
.upload-preview img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}
.upload-mask {
  position: absolute;
  left: 0;
  right: 0;
  bottom: 0;
  height: 26px;
  line-height: 26px;
  text-align: center;
  color: #fff;
  font-size: 12px;
  background: rgba(0, 0, 0, 0.45);
}
.upload-empty {
  width: 300px;
  height: 100px;
  border: 1px dashed #dcdfe6;
  border-radius: 6px;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 6px;
  color: #909399;
  font-size: 12px;
  cursor: pointer;
}
.upload-empty:hover {
  border-color: #409eff;
  color: #409eff;
}
.tip {
  font-size: 12px;
  color: #909399;
}
.tip.inline {
  margin-left: 10px;
}
</style>
