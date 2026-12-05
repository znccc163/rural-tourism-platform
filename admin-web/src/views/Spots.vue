<template>
  <el-card shadow="hover">
    <div class="toolbar">
      <div class="left">
        <el-input v-model="query.keyword" placeholder="搜索景点名称" clearable style="width: 220px;" @keyup.enter="loadList" />
        <el-select v-model="query.categoryId" placeholder="全部分类" clearable style="width: 150px;" @change="loadList">
          <el-option v-for="c in categories" :key="c.id" :label="c.name" :value="c.id" />
        </el-select>
        <el-button type="primary" color="#2d6a4f" @click="loadList">查询</el-button>
      </div>
      <el-button type="success" @click="openDialog()">+ 新增乡村景点</el-button>
    </div>

    <el-table :data="list" border stripe style="margin-top: 16px;">
      <el-table-column prop="id" label="ID" width="60" />
      <el-table-column label="封面" width="110">
        <template #default="{ row }">
          <img :src="row.coverImg" style="width: 80px; height: 48px; object-fit: cover; border-radius: 6px;" />
        </template>
      </el-table-column>
      <el-table-column prop="name" label="景点名称" min-width="160" />
      <el-table-column prop="address" label="详细地址" min-width="180" />
      <el-table-column prop="openTime" label="开放时间" width="120" />
      <el-table-column label="参考价" width="90">
        <template #default="{ row }">{{ row.price > 0 ? '¥' + row.price : '免费' }}</template>
      </el-table-column>
      <el-table-column prop="viewCount" label="浏览量" width="80" />
      <el-table-column label="状态" width="90">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'">{{ row.status === 1 ? '上架' : '下架' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="210" fixed="right">
        <template #default="{ row }">
          <el-button size="small" @click="openDialog(row)">编辑</el-button>
          <el-button size="small" type="warning" plain @click="toggleStatus(row)">
            {{ row.status === 1 ? '下架' : '上架' }}
          </el-button>
          <el-button size="small" type="danger" plain @click="removeSpot(row.id)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑乡村景点' : '新增乡村景点'" width="560px">
      <el-form :model="form" label-width="90px">
        <el-form-item label="景点名称"><el-input v-model="form.name" /></el-form-item>
        <el-form-item label="所属分类">
          <el-select v-model="form.categoryId" style="width: 100%;">
            <el-option v-for="c in categories" :key="c.id" :label="c.name" :value="c.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="封面图片">
          <div style="display: flex; align-items: center; gap: 12px; width: 100%;">
            <el-upload
              action="/api/admin/upload"
              :headers="uploadHeaders"
              :show-file-list="false"
              accept="image/*"
              :on-success="onUploadSuccess"
              :on-error="onUploadError"
            >
              <el-button type="primary" color="#2d6a4f" size="small">上传本地照片</el-button>
            </el-upload>
            <img v-if="form.coverImg" :src="form.coverImg" style="width: 72px; height: 44px; object-fit: cover; border-radius: 6px; border: 1px solid #e5e7eb;" />
            <el-input v-model="form.coverImg" placeholder="/static/images/spot1.jpg" style="flex: 1;" />
          </div>
        </el-form-item>
        <el-form-item label="详细地址"><el-input v-model="form.address" /></el-form-item>
        <el-form-item label="地图经纬度">
          <div style="display: flex; gap: 10px; width: 100%;">
            <el-input-number v-model="form.latitude" :precision="6" :step="0.001" placeholder="纬度" style="flex: 1;" />
            <el-input-number v-model="form.longitude" :precision="6" :step="0.001" placeholder="经度" style="flex: 1;" />
          </div>
        </el-form-item>
        <el-form-item label="开放时间"><el-input v-model="form.openTime" placeholder="08:30-17:30" /></el-form-item>
        <el-form-item label="参考价格"><el-input-number v-model="form.price" :min="0" :precision="2" /></el-form-item>
        <el-form-item label="咨询电话"><el-input v-model="form.phone" /></el-form-item>
        <el-form-item label="一句话简介"><el-input v-model="form.summary" /></el-form-item>
        <el-form-item label="详细介绍"><el-input v-model="form.description" type="textarea" :rows="3" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" color="#2d6a4f" @click="saveSpot">保存</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '../api/request'

const list = ref([])
const categories = ref([])
const query = reactive({ keyword: '', categoryId: null })
const dialogVisible = ref(false)
const form = reactive({})
const uploadHeaders = { Authorization: 'Bearer ' + (localStorage.getItem('admin_token') || '') }

function onUploadSuccess(res) {
  if (res && res.code === 200 && res.data?.url) {
    form.coverImg = res.data.url
    ElMessage.success('图片上传成功')
  } else {
    ElMessage.error(res?.message || '上传失败')
  }
}

function onUploadError() {
  ElMessage.error('图片上传失败，请检查文件格式与大小')
}

async function loadCategories() {
  categories.value = await request.get('/api/admin/categories')
}

async function loadList() {
  const res = await request.get('/api/admin/spots', { params: { ...query, page: 1, size: 50 } })
  list.value = res.records || []
}

function openDialog(row) {
  Object.assign(form, row ? { ...row } : {
    id: null, name: '', categoryId: categories.value[0]?.id || 1,
    coverImg: '/static/images/spot1.jpg', address: '', latitude: 30.259244, longitude: 120.129021,
    openTime: '08:30-17:30', price: 0, phone: '', summary: '', description: '', status: 1
  })
  dialogVisible.value = true
}

async function saveSpot() {
  if (!form.name || !form.address) {
    ElMessage.warning('请填写景点名称和地址')
    return
  }
  if (form.id) {
    await request.put('/api/admin/spots/' + form.id, form)
  } else {
    await request.post('/api/admin/spots', form)
  }
  ElMessage.success('保存成功')
  dialogVisible.value = false
  loadList()
}

async function toggleStatus(row) {
  await request.put('/api/admin/spots/' + row.id + '/status', { status: row.status === 1 ? 0 : 1 })
  ElMessage.success('状态已更新')
  loadList()
}

async function removeSpot(id) {
  await ElMessageBox.confirm('确认删除该景点吗？', '提示', { type: 'warning' })
  await request.delete('/api/admin/spots/' + id)
  ElMessage.success('已删除')
  loadList()
}

onMounted(async () => {
  await loadCategories()
  await loadList()
})
</script>

<style scoped>
.toolbar { display: flex; justify-content: space-between; align-items: center; }
.left { display: flex; gap: 10px; }
</style>
