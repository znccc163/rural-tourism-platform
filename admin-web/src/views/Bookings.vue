<template>
  <div>
    <!-- 快捷核销终端 -->
    <div class="verify-hero">
      <div>
        <div class="verify-hero-title">现场电子核销终端</div>
        <div class="verify-hero-sub">扫描或输入游客小程序电子门票的 8 位核销码，实时完成入园登记</div>
      </div>
      <div class="verify-bar">
        <el-input
          v-model="verifyCodeInput"
          placeholder="请输入 8 位核销码（如 A3F9B2C1）"
          size="large"
          style="width: 280px;"
          clearable
          @keyup.enter="handleVerify"
        />
        <el-button size="large" color="#ffffff" class="verify-btn" @click="handleVerify">立即核销入园</el-button>
      </div>
    </div>

    <!-- 订单列表 -->
    <el-card shadow="hover">
      <div class="toolbar">
        <el-input v-model="query.keyword" placeholder="搜单号 / 核销码 / 手机号" clearable style="width: 240px;" @keyup.enter="loadList" />
        <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 140px;" @change="loadList">
          <el-option label="待核销" :value="0" />
          <el-option label="已完成" :value="1" />
          <el-option label="已取消" :value="2" />
          <el-option label="已过期" :value="3" />
        </el-select>
        <el-button type="primary" color="#2d6a4f" @click="loadList">查询</el-button>
        <el-button type="success" plain style="margin-left: auto;" @click="exportExcel">📥 导出 Excel 报表</el-button>
      </div>

      <el-table :data="list" border stripe style="margin-top: 16px;">
        <el-table-column prop="orderNo" label="预约单号" width="195" />
        <el-table-column prop="verifyCode" label="核销码" width="110" />
        <el-table-column prop="playDate" label="游玩日期" width="110" />
        <el-table-column prop="timeSlot" label="时段" width="150" />
        <el-table-column prop="visitorCount" label="人数" width="65" />
        <el-table-column label="预计费用" width="90">
          <template #default="{ row }">¥{{ row.totalAmount }}</template>
        </el-table-column>
        <el-table-column label="联系人" width="170">
          <template #default="{ row }">{{ row.contactName }} ({{ row.contactPhone }})</template>
        </el-table-column>
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="statusTag(row.status)">{{ statusText(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="170" fixed="right">
          <template #default="{ row }">
            <el-button v-if="row.status === 0" size="small" type="success" @click="quickVerify(row.verifyCode)">核销</el-button>
            <el-button v-if="row.status === 0" size="small" type="danger" plain @click="cancelOrder(row.id)">取消</el-button>
            <span v-else style="color: #9ca3af; font-size: 12px;">已终态</span>
          </template>
        </el-table-column>
      </el-table>
    </el-card>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '../api/request'

const verifyCodeInput = ref('')
const list = ref([])
const query = reactive({ keyword: '', status: null })

function statusText(s) {
  return { 0: '待核销', 1: '已完成', 2: '已取消', 3: '已过期' }[s] || '未知'
}
function statusTag(s) {
  return { 0: 'warning', 1: 'success', 2: 'info', 3: 'danger' }[s] || 'info'
}

async function loadList() {
  const res = await request.get('/api/admin/bookings', { params: { ...query, page: 1, size: 50 } })
  list.value = res.records || []
}

async function handleVerify() {
  if (!verifyCodeInput.value.trim()) {
    ElMessage.warning('请输入核销码')
    return
  }
  await request.post('/api/admin/bookings/verify', { verifyCode: verifyCodeInput.value.trim() })
  ElMessage.success('核销成功！游客可入园游玩')
  verifyCodeInput.value = ''
  loadList()
}

async function quickVerify(code) {
  await request.post('/api/admin/bookings/verify', { verifyCode: code })
  ElMessage.success('核销成功！')
  loadList()
}

async function cancelOrder(id) {
  await ElMessageBox.confirm('确认取消该预约订单并自动退回名额吗？', '确认取消', { type: 'warning' })
  await request.post('/api/admin/bookings/' + id + '/cancel', { reason: '管理员后台取消' })
  ElMessage.success('已取消并退回时段名额')
  loadList()
}

async function exportExcel() {
  const token = localStorage.getItem('admin_token') || ''
  const url = '/api/admin/bookings/export' + (query.status !== null && query.status !== '' ? '?status=' + query.status : '')
  const res = await fetch(url, { headers: { Authorization: 'Bearer ' + token } })
  if (!res.ok) {
    ElMessage.error('导出失败')
    return
  }
  const blob = await res.blob()
  const a = document.createElement('a')
  a.href = URL.createObjectURL(blob)
  a.download = `乡村旅游预约报表_${new Date().toISOString().slice(0, 10)}.csv`
  a.click()
  URL.revokeObjectURL(a.href)
  ElMessage.success('预约报表导出成功，可直接用 Excel 打开！')
}

onMounted(loadList)
</script>

<style scoped>
.verify-hero {
  background: linear-gradient(120deg, #143628 0%, #246348 100%);
  color: #ffffff;
  border-radius: 16px;
  padding: 20px 24px;
  margin-bottom: 18px;
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 16px;
}
.verify-hero-title { font-size: 17px; font-weight: 700; margin-bottom: 4px; }
.verify-hero-sub { font-size: 12px; color: rgba(255, 255, 255, 0.78); }
.verify-bar { display: flex; align-items: center; gap: 12px; }
.verify-btn { color: #143628 !important; font-weight: 700; border: none; }
.toolbar { display: flex; gap: 10px; align-items: center; }
</style>
