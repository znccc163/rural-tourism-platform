<template>
  <el-card shadow="hover">
    <el-tabs v-model="activeTab">
      <el-tab-pane label="用户账号管理" name="users">
        <el-table :data="users" border stripe>
          <el-table-column prop="id" label="ID" width="70" />
          <el-table-column prop="username" label="账号" width="140" />
          <el-table-column prop="nickname" label="昵称" width="150" />
          <el-table-column prop="phone" label="手机号" width="140" />
          <el-table-column prop="role" label="角色" width="100" />
          <el-table-column label="状态" width="100">
            <template #default="{ row }">
              <el-tag :type="row.status === 1 ? 'success' : 'danger'">{{ row.status === 1 ? '正常' : '已禁用' }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="130">
            <template #default="{ row }">
              <el-button size="small" :type="row.status === 1 ? 'danger' : 'success'" plain @click="toggleUser(row)">
                {{ row.status === 1 ? '禁用' : '启用' }}
              </el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>

      <el-tab-pane label="游客评价审核" name="reviews">
        <el-table :data="reviews" border stripe>
          <el-table-column prop="id" label="ID" width="70" />
          <el-table-column prop="spotId" label="景点ID" width="80" />
          <el-table-column prop="rating" label="星级" width="80" />
          <el-table-column prop="content" label="评价内容" min-width="260" />
          <el-table-column prop="createTime" label="评价时间" width="170" />
          <el-table-column label="显示状态" width="100">
            <template #default="{ row }">
              <el-tag :type="row.status === 1 ? 'success' : 'info'">{{ row.status === 1 ? '展示中' : '已隐藏' }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="120">
            <template #default="{ row }">
              <el-button size="small" @click="toggleReview(row)">{{ row.status === 1 ? '隐藏' : '恢复展示' }}</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>

      <el-tab-pane label="首页轮播与公告" name="banners">
        <div style="margin-bottom: 14px; display: flex; justify-content: flex-end;">
          <el-button type="primary" color="#2d6a4f" @click="openBannerDialog()">+ 新增轮播图 / 公告</el-button>
        </div>
        <el-table :data="banners" border stripe>
          <el-table-column prop="id" label="ID" width="60" />
          <el-table-column label="类型" width="95">
            <template #default="{ row }">
              <el-tag :type="row.type === 1 ? 'success' : 'warning'">{{ row.type === 1 ? '轮播图' : '系统公告' }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="预览图" width="110">
            <template #default="{ row }">
              <img v-if="row.imageUrl" :src="row.imageUrl" style="width: 80px; height: 44px; object-fit: cover; border-radius: 6px;" />
              <span v-else style="color: #9ca3af;">-</span>
            </template>
          </el-table-column>
          <el-table-column prop="title" label="标题" min-width="180" />
          <el-table-column prop="content" label="公告正文" min-width="220" />
          <el-table-column prop="sortOrder" label="排序" width="70" />
          <el-table-column label="状态" width="85">
            <template #default="{ row }">
              <el-tag :type="row.status === 1 ? 'success' : 'info'">{{ row.status === 1 ? '启用' : '停用' }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="190" fixed="right">
            <template #default="{ row }">
              <el-button size="small" @click="openBannerDialog(row)">编辑</el-button>
              <el-button size="small" type="warning" plain @click="toggleBanner(row)">{{ row.status === 1 ? '停用' : '启用' }}</el-button>
              <el-button size="small" type="danger" plain @click="deleteBanner(row.id)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>
    </el-tabs>

    <el-dialog v-model="bannerVisible" :title="bannerForm.id ? '编辑轮播 / 公告' : '新增轮播 / 公告'" width="520px">
      <el-form :model="bannerForm" label-width="90px">
        <el-form-item label="内容类型">
          <el-radio-group v-model="bannerForm.type">
            <el-radio :value="1">首页轮播图</el-radio>
            <el-radio :value="2">系统公告</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="标题"><el-input v-model="bannerForm.title" /></el-form-item>
        <el-form-item v-if="bannerForm.type === 1" label="轮播图片">
          <div style="display: flex; align-items: center; gap: 10px; width: 100%;">
            <el-upload
              action="/api/admin/upload"
              :headers="uploadHeaders"
              :show-file-list="false"
              accept="image/*"
              :on-success="onUploadSuccess"
            >
              <el-button size="small" type="primary" color="#2d6a4f">上传图片</el-button>
            </el-upload>
            <el-input v-model="bannerForm.imageUrl" placeholder="/static/images/banner1.jpg" style="flex: 1;" />
          </div>
        </el-form-item>
        <el-form-item v-if="bannerForm.type === 2" label="公告正文">
          <el-input v-model="bannerForm.content" type="textarea" :rows="3" />
        </el-form-item>
        <el-form-item label="跳转景点ID"><el-input-number v-model="bannerForm.spotId" :min="1" placeholder="选填" /></el-form-item>
        <el-form-item label="排序权重"><el-input-number v-model="bannerForm.sortOrder" :min="0" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="bannerVisible = false">取消</el-button>
        <el-button type="primary" color="#2d6a4f" @click="saveBanner">保存</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '../api/request'

const activeTab = ref('users')
const users = ref([])
const reviews = ref([])
const banners = ref([])
const bannerVisible = ref(false)
const bannerForm = reactive({})
const uploadHeaders = { Authorization: 'Bearer ' + (localStorage.getItem('admin_token') || '') }

async function loadAll() {
  const [u, r, b] = await Promise.all([
    request.get('/api/admin/users', { params: { page: 1, size: 50 } }),
    request.get('/api/admin/reviews', { params: { page: 1, size: 50 } }),
    request.get('/api/admin/banners')
  ])
  users.value = u.records || []
  reviews.value = r.records || []
  banners.value = b || []
}

async function toggleUser(row) {
  await request.put('/api/admin/users/' + row.id + '/status', { status: row.status === 1 ? 0 : 1 })
  ElMessage.success('用户状态已更新')
  loadAll()
}

async function toggleReview(row) {
  await request.put('/api/admin/reviews/' + row.id + '/status', { status: row.status === 1 ? 0 : 1 })
  ElMessage.success('评价状态已更新')
  loadAll()
}

function openBannerDialog(row) {
  Object.assign(bannerForm, row ? { ...row } : {
    id: null, type: 1, title: '', imageUrl: '/static/images/banner1.jpg',
    content: '', spotId: null, sortOrder: 1, status: 1
  })
  bannerVisible.value = true
}

function onUploadSuccess(res) {
  if (res && res.code === 200 && res.data?.url) {
    bannerForm.imageUrl = res.data.url
    ElMessage.success('图片上传成功')
  }
}

async function saveBanner() {
  if (!bannerForm.title) {
    ElMessage.warning('请填写标题')
    return
  }
  if (bannerForm.id) {
    await request.put('/api/admin/banners/' + bannerForm.id, bannerForm)
  } else {
    await request.post('/api/admin/banners', bannerForm)
  }
  ElMessage.success('保存成功')
  bannerVisible.value = false
  loadAll()
}

async function toggleBanner(row) {
  await request.put('/api/admin/banners/' + row.id, { ...row, status: row.status === 1 ? 0 : 1 })
  ElMessage.success('状态已更新')
  loadAll()
}

async function deleteBanner(id) {
  await ElMessageBox.confirm('确认删除这条轮播/公告吗？', '提示', { type: 'warning' })
  await request.delete('/api/admin/banners/' + id)
  ElMessage.success('已删除')
  loadAll()
}

onMounted(loadAll)
</script>
