<template>
  <el-card shadow="hover">
    <div class="toolbar">
      <div class="left">
        <el-select v-model="query.module" placeholder="全部操作模块" clearable style="width: 150px;" @change="onSearch">
          <el-option v-for="m in modules" :key="m" :label="m" :value="m" />
        </el-select>
        <el-select v-model="query.status" placeholder="全部执行结果" clearable style="width: 140px;" @change="onSearch">
          <el-option label="成功" :value="1" />
          <el-option label="失败" :value="0" />
        </el-select>
        <el-input
          v-model="query.keyword"
          placeholder="搜管理员 / 动作 / 目标ID / traceId"
          clearable
          style="width: 260px;"
          @keyup.enter="onSearch"
        />
        <el-button type="primary" color="#2d6a4f" @click="onSearch">查询</el-button>
      </div>
      <el-button plain @click="resetQuery">重置</el-button>
    </div>

    <el-table :data="list" border stripe v-loading="loading" style="margin-top: 16px;">
      <el-table-column prop="id" label="ID" width="65" />
      <el-table-column prop="createTime" label="操作时间" width="170" />
      <el-table-column prop="adminUsername" label="管理员" width="110" />
      <el-table-column label="模块" width="110">
        <template #default="{ row }">
          <el-tag effect="plain" type="success">{{ row.module }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="action" label="操作动作" width="135" />
      <el-table-column label="目标对象" width="140">
        <template #default="{ row }">
          <span v-if="row.targetId">{{ row.targetType }}#{{ row.targetId }}</span>
          <span v-else style="color: #9ca3af;">{{ row.targetType || '-' }}</span>
        </template>
      </el-table-column>
      <el-table-column label="请求路径" min-width="200">
        <template #default="{ row }">
          <code class="uri-code">{{ row.requestMethod }} {{ row.requestUri }}</code>
        </template>
      </el-table-column>
      <el-table-column prop="traceId" label="追踪码 (TraceId)" width="155" />
      <el-table-column label="耗时" width="80">
        <template #default="{ row }">{{ row.costMs || 0 }}ms</template>
      </el-table-column>
      <el-table-column label="结果" width="80">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'danger'">
            {{ row.status === 1 ? '成功' : '失败' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="详情" width="85" fixed="right">
        <template #default="{ row }">
          <el-button size="small" link type="primary" @click="openDetail(row)">查看</el-button>
        </template>
      </el-table-column>
    </el-table>

    <div class="pager-wrap">
      <el-pagination
        background
        layout="total, prev, pager, next"
        :current-page="query.page"
        :page-size="query.size"
        :total="total"
        @current-change="onPageChange"
      />
    </div>

    <el-dialog v-model="detailVisible" title="审计日志详情" width="600px">
      <el-descriptions v-if="currentRow" :column="2" border size="small">
        <el-descriptions-item label="TraceId" :span="2">
          <code>{{ currentRow.traceId || '-' }}</code>
        </el-descriptions-item>
        <el-descriptions-item label="管理员">
          {{ currentRow.adminUsername }} (ID: {{ currentRow.adminId }})
        </el-descriptions-item>
        <el-descriptions-item label="客户端 IP">{{ currentRow.clientIp || '-' }}</el-descriptions-item>
        <el-descriptions-item label="操作模块">{{ currentRow.module }}</el-descriptions-item>
        <el-descriptions-item label="操作动作">{{ currentRow.action }}</el-descriptions-item>
        <el-descriptions-item label="请求接口" :span="2">
          {{ currentRow.requestMethod }} {{ currentRow.requestUri }}
        </el-descriptions-item>
        <el-descriptions-item label="执行状态">
          <el-tag :type="currentRow.status === 1 ? 'success' : 'danger'">
            {{ currentRow.status === 1 ? '成功' : '失败' }}
          </el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="耗时">{{ currentRow.costMs || 0 }} ms</el-descriptions-item>
        <el-descriptions-item label="请求参数" :span="2">
          <pre class="json-pre">{{ formatParams(currentRow.requestParams) }}</pre>
        </el-descriptions-item>
        <el-descriptions-item v-if="currentRow.errorMsg" label="失败原因" :span="2">
          <span style="color: #dc2626;">{{ currentRow.errorMsg }}</span>
        </el-descriptions-item>
      </el-descriptions>
    </el-dialog>
  </el-card>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import request from '../api/request'

const modules = ['订单管理', '景点管理', '排班管理', '用户管理', '评价管理', '轮播公告', '分类管理', '文件管理']
const loading = ref(false)
const list = ref([])
const total = ref(0)
const detailVisible = ref(false)
const currentRow = ref(null)

const query = reactive({
  module: '',
  status: null,
  keyword: '',
  page: 1,
  size: 15
})

async function loadLogs() {
  loading.value = true
  try {
    const res = await request.get('/api/admin/audit-logs', { params: query })
    list.value = res.records || []
    total.value = res.total || 0
  } finally {
    loading.value = false
  }
}

function onSearch() {
  query.page = 1
  loadLogs()
}

function resetQuery() {
  query.module = ''
  query.status = null
  query.keyword = ''
  query.page = 1
  loadLogs()
}

function onPageChange(p) {
  query.page = p
  loadLogs()
}

function openDetail(row) {
  currentRow.value = row
  detailVisible.value = true
}

function formatParams(raw) {
  if (!raw) return '{}'
  try {
    return JSON.stringify(JSON.parse(raw), null, 2)
  } catch {
    return raw
  }
}

onMounted(loadLogs)
</script>

<style scoped>
.toolbar { display: flex; justify-content: space-between; align-items: center; gap: 12px; }
.left { display: flex; gap: 10px; flex-wrap: wrap; }
.uri-code {
  background: #f1f5f9;
  color: #334155;
  padding: 2px 6px;
  border-radius: 4px;
  font-size: 12px;
}
.pager-wrap { display: flex; justify-content: flex-end; margin-top: 16px; }
.json-pre {
  margin: 0;
  white-space: pre-wrap;
  word-break: break-all;
  font-size: 12px;
  max-height: 220px;
  overflow-y: auto;
  background: #f8fafc;
  padding: 8px;
  border-radius: 6px;
}
</style>
