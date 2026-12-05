<template>
  <el-card shadow="hover">
    <div class="toolbar">
      <div class="left">
        <el-select v-model="filterSpotId" placeholder="按景点筛选" clearable style="width: 240px;" @change="loadSchedules">
          <el-option v-for="s in spots" :key="s.id" :label="s.name" :value="s.id" />
        </el-select>
        <el-button type="primary" color="#2d6a4f" @click="loadSchedules">刷新排班</el-button>
      </div>
      <el-button type="success" @click="batchVisible = true">+ 批量生成未来排班名额</el-button>
    </div>

    <el-table :data="list" border stripe style="margin-top: 16px;">
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column label="景点名称" min-width="180">
        <template #default="{ row }">{{ spotNameMap[row.spotId] || ('景点#' + row.spotId) }}</template>
      </el-table-column>
      <el-table-column prop="playDate" label="游玩日期" width="130" />
      <el-table-column prop="timeSlot" label="预约时段" width="180" />
      <el-table-column prop="totalCount" label="最大名额" width="100" />
      <el-table-column label="当前剩余名额" width="120">
        <template #default="{ row }">
          <el-tag :type="row.remainCount > 0 ? 'success' : 'danger'">{{ row.remainCount }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'">{{ row.status === 1 ? '开放中' : '已关闭' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="140">
        <template #default="{ row }">
          <el-button size="small" type="warning" plain @click="toggleSchedule(row)">
            {{ row.status === 1 ? '关闭预约' : '重新开放' }}
          </el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="batchVisible" title="批量生成分时段名额" width="460px">
      <el-form :model="batchForm" label-width="95px">
        <el-form-item label="选择景点">
          <el-select v-model="batchForm.spotId" style="width: 100%;">
            <el-option v-for="s in spots" :key="s.id" :label="s.name" :value="s.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="开始日期">
          <el-date-picker v-model="batchForm.startDate" type="date" value-format="YYYY-MM-DD" style="width: 100%;" />
        </el-form-item>
        <el-form-item label="连续天数">
          <el-input-number v-model="batchForm.days" :min="1" :max="30" />
        </el-form-item>
        <el-form-item label="时段描述">
          <el-input v-model="batchForm.timeSlot" placeholder="如：上午场 08:30-12:00" />
        </el-form-item>
        <el-form-item label="每场名额">
          <el-input-number v-model="batchForm.totalCount" :min="1" :max="500" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="batchVisible = false">取消</el-button>
        <el-button type="primary" color="#2d6a4f" @click="submitBatch">确认生成</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import request from '../api/request'

const spots = ref([])
const list = ref([])
const filterSpotId = ref(null)
const batchVisible = ref(false)

const todayStr = new Date().toISOString().slice(0, 10)
const batchForm = reactive({
  spotId: null,
  startDate: todayStr,
  days: 7,
  timeSlot: '上午场 08:30-12:00',
  totalCount: 40
})

const spotNameMap = computed(() => {
  const m = {}
  spots.value.forEach(s => { m[s.id] = s.name })
  return m
})

async function loadSpots() {
  const res = await request.get('/api/admin/spots', { params: { page: 1, size: 100 } })
  spots.value = res.records || []
  if (!batchForm.spotId && spots.value.length) batchForm.spotId = spots.value[0].id
}

async function loadSchedules() {
  list.value = await request.get('/api/admin/schedules', { params: { spotId: filterSpotId.value } })
}

async function submitBatch() {
  const count = await request.post('/api/admin/schedules/batch', batchForm)
  ElMessage.success(`成功生成 ${count} 条新排班名额（已存在的日期自动跳过）`)
  batchVisible.value = false
  loadSchedules()
}

async function toggleSchedule(row) {
  await request.put('/api/admin/schedules/' + row.id, { status: row.status === 1 ? 0 : 1 })
  ElMessage.success('排班状态已更新')
  loadSchedules()
}

onMounted(async () => {
  await loadSpots()
  await loadSchedules()
})
</script>

<style scoped>
.toolbar { display: flex; justify-content: space-between; align-items: center; }
.left { display: flex; gap: 10px; }
</style>
