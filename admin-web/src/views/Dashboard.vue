<template>
  <div class="dashboard">
    <!-- 顶部运营欢迎条 -->
    <div class="hero-strip">
      <div>
        <div class="hero-title">欢迎回到「山野青岚」乡村文旅运营中台</div>
        <div class="hero-sub">实时掌握景点客流、分时段余量库存与核销转化率，一键响应节假日高峰限流。</div>
      </div>
      <div class="hero-actions">
        <el-button color="#ffffff" class="hero-btn-light" @click="router.push('/bookings')">快捷核销入园</el-button>
        <el-button class="hero-btn-ghost" @click="router.push('/schedules')">批量排班名额</el-button>
        <el-button class="hero-btn-ghost" @click="router.push('/spots')">管理乡村景点</el-button>
      </div>
    </div>

    <!-- 4 大精致 KPI 指标卡 -->
    <el-row :gutter="18" style="margin-bottom: 20px;">
      <el-col :span="6" v-for="card in kpiCards" :key="card.label">
        <div class="kpi-card">
          <div class="kpi-top">
            <div>
              <div class="kpi-label">{{ card.label }}</div>
              <div class="kpi-num" :style="{ color: card.numColor }">{{ card.value }}</div>
            </div>
            <div class="kpi-icon" :style="{ background: card.iconBg, color: card.iconColor }" v-html="card.svg"></div>
          </div>
          <div class="kpi-foot">{{ card.sub }}</div>
        </div>
      </el-col>
    </el-row>

    <!-- 3 图联动 ECharts 可视化大屏 -->
    <el-row :gutter="18">
      <el-col :span="10">
        <el-card shadow="hover">
          <template #header>
            <div class="card-head">
              <span>近 7 天预约订单趋势</span>
              <span class="card-badge">实时聚合</span>
            </div>
          </template>
          <div ref="trendRef" class="chart-box"></div>
        </el-card>
      </el-col>

      <el-col :span="8">
        <el-card shadow="hover">
          <template #header>
            <div class="card-head">
              <span>热门乡村景点排行 Top 5</span>
              <span class="card-badge">不含已取消</span>
            </div>
          </template>
          <div ref="topRef" class="chart-box"></div>
        </el-card>
      </el-col>

      <el-col :span="6">
        <el-card shadow="hover">
          <template #header>
            <div class="card-head">
              <span>订单状态占比</span>
              <span class="card-badge">全周期</span>
            </div>
          </template>
          <div ref="pieRef" class="chart-box"></div>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import * as echarts from 'echarts'
import request from '../api/request'

const router = useRouter()
const summary = reactive({
  totalUsers: 0,
  totalSpots: 0,
  totalBookings: 0,
  todayPendingBookings: 0
})
const trendRef = ref(null)
const topRef = ref(null)
const pieRef = ref(null)
let charts = []

const kpiCards = computed(() => [
  {
    label: '注册游客总数',
    value: summary.totalUsers || 0,
    sub: '小程序累计注册游客',
    numColor: '#132a1f',
    iconBg: '#eaf5f0',
    iconColor: '#1f6b4e',
    svg: '<svg viewBox="0 0 24 24" width="22" height="22" fill="none" stroke="currentColor" stroke-width="2"><path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M23 21v-2a4 4 0 0 0-3-3.87"/><path d="M16 3.13a4 4 0 0 1 0 7.75"/></svg>'
  },
  {
    label: '平台乡村景点',
    value: summary.totalSpots || 0,
    sub: '已接入分时预约与地图导览',
    numColor: '#132a1f',
    iconBg: '#e6f4ea',
    iconColor: '#2d6a4f',
    svg: '<svg viewBox="0 0 24 24" width="22" height="22" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 2C8.1 2 5 5.1 5 9c0 5.2 7 13 7 13s7-7.8 7-13c0-3.9-3.1-7-7-7z"/><circle cx="12" cy="9" r="2.5"/></svg>'
  },
  {
    label: '累计预约订单',
    value: summary.totalBookings || 0,
    sub: '支持并发防超卖与自动回滚',
    numColor: '#132a1f',
    iconBg: '#eef2ff',
    iconColor: '#3b82f6',
    svg: '<svg viewBox="0 0 24 24" width="22" height="22" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="16" y1="13" x2="8" y2="13"/><line x1="16" y1="17" x2="8" y2="17"/></svg>'
  },
  {
    label: '今日待核销入园',
    value: summary.todayPendingBookings || 0,
    sub: '扫码或输入核销码快速放行',
    numColor: '#d97706',
    iconBg: '#fef3c7',
    iconColor: '#d97706',
    svg: '<svg viewBox="0 0 24 24" width="22" height="22" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/></svg>'
  }
])

function handleResize() {
  charts.forEach(c => c.resize())
}

onMounted(async () => {
  const data = await request.get('/api/admin/dashboard')
  Object.assign(summary, data)

  const trendChart = echarts.init(trendRef.value)
  const trendList = data.last7DaysTrend || []
  trendChart.setOption({
    grid: { top: 24, left: 36, right: 20, bottom: 28 },
    tooltip: { trigger: 'axis', backgroundColor: '#132a1f', borderWidth: 0, textStyle: { color: '#fff' } },
    graphic: trendList.length ? [] : [{ type: 'text', left: 'center', top: 'middle', style: { text: '暂无预约数据 · 去小程序下单或跑一次压测吧', fill: '#94a3b8', fontSize: 13 } }],
    xAxis: {
      type: 'category',
      data: trendList.map(i => i.day.slice(5)),
      axisLine: { lineStyle: { color: '#e2e8f0' } },
      axisLabel: { color: '#64748b' }
    },
    yAxis: {
      type: 'value',
      minInterval: 1,
      splitLine: { lineStyle: { type: 'dashed', color: '#eef2f6' } },
      axisLabel: { color: '#64748b' }
    },
    series: [{
      name: '预约订单',
      type: 'line',
      smooth: true,
      symbolSize: 8,
      data: trendList.map(i => i.count),
      lineStyle: { width: 3, color: '#1f6b4e' },
      itemStyle: { color: '#1f6b4e' },
      areaStyle: {
        color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
          { offset: 0, color: 'rgba(31, 107, 78, 0.28)' },
          { offset: 1, color: 'rgba(31, 107, 78, 0.01)' }
        ])
      }
    }]
  })

  const topChart = echarts.init(topRef.value)
  const topList = data.topSpots || []
  topChart.setOption({
    grid: { top: 24, left: 36, right: 16, bottom: 48 },
    tooltip: { trigger: 'axis', backgroundColor: '#132a1f', borderWidth: 0, textStyle: { color: '#fff' } },
    graphic: topList.length ? [] : [{ type: 'text', left: 'center', top: 'middle', style: { text: '暂无景点排行数据', fill: '#94a3b8', fontSize: 13 } }],
    xAxis: {
      type: 'category',
      data: topList.map(i => i.spotName.length > 6 ? i.spotName.slice(0, 6) + '…' : i.spotName),
      axisLine: { lineStyle: { color: '#e2e8f0' } },
      axisLabel: { interval: 0, rotate: 18, color: '#64748b', fontSize: 11 }
    },
    yAxis: {
      type: 'value',
      minInterval: 1,
      splitLine: { lineStyle: { type: 'dashed', color: '#eef2f6' } },
      axisLabel: { color: '#64748b' }
    },
    series: [{
      name: '有效预约',
      type: 'bar',
      barWidth: 26,
      data: topList.map(i => i.bookingCount),
      itemStyle: {
        borderRadius: [8, 8, 0, 0],
        color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
          { offset: 0, color: '#52b788' },
          { offset: 1, color: '#1f6b4e' }
        ])
      }
    }]
  })

  const pieChart = echarts.init(pieRef.value)
  const pieData = data.statusDistribution || []
  const totalPie = pieData.reduce((s, i) => s + Number(i.value || 0), 0)
  pieChart.setOption({
    tooltip: { trigger: 'item', formatter: '{b}: {c} 单 ({d}%)' },
    legend: { bottom: 0, icon: 'circle', itemWidth: 8, textStyle: { color: '#64748b', fontSize: 12 } },
    color: ['#f59e0b', '#1f6b4e', '#94a3b8', '#ef4444'],
    graphic: totalPie > 0 ? [] : [{ type: 'text', left: 'center', top: '42%', style: { text: '暂无订单', fill: '#94a3b8', fontSize: 13 } }],
    series: [{
      name: '订单状态',
      type: 'pie',
      radius: ['48%', '72%'],
      center: ['50%', '44%'],
      itemStyle: { borderRadius: 6, borderColor: '#fff', borderWidth: 3 },
      label: { show: false },
      data: pieData
    }]
  })

  charts = [trendChart, topChart, pieChart]
  window.addEventListener('resize', handleResize)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', handleResize)
  charts.forEach(c => c.dispose())
})
</script>

<style scoped>
.hero-strip {
  background:
    radial-gradient(circle at 92% 20%, rgba(149, 213, 178, 0.3), transparent 40%),
    linear-gradient(120deg, #123125 0%, #1f5c43 60%, #2d7a59 100%);
  border-radius: 18px;
  padding: 24px 28px;
  color: #ffffff;
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 20px;
  box-shadow: 0 12px 28px rgba(18, 49, 37, 0.16);
}
.hero-title { font-size: 20px; font-weight: 700; margin-bottom: 6px; }
.hero-sub { font-size: 13px; color: rgba(255, 255, 255, 0.8); }
.hero-actions { display: flex; gap: 10px; flex-shrink: 0; }
.hero-btn-light { color: #1b4332 !important; font-weight: 700; border: none; }
.hero-btn-ghost {
  background: rgba(255, 255, 255, 0.14) !important;
  color: #ffffff !important;
  border: 1px solid rgba(255, 255, 255, 0.25) !important;
}
.kpi-card {
  background: #ffffff;
  border-radius: 16px;
  padding: 20px 22px;
  border: 1px solid rgba(19, 42, 31, 0.07);
  box-shadow: 0 6px 20px rgba(19, 42, 31, 0.04);
  transition: transform 0.2s ease, box-shadow 0.2s ease;
}
.kpi-card:hover {
  transform: translateY(-3px);
  box-shadow: 0 12px 26px rgba(19, 42, 31, 0.09);
}
.kpi-top { display: flex; justify-content: space-between; align-items: flex-start; }
.kpi-label { font-size: 13px; color: #64748b; margin-bottom: 8px; font-weight: 500; }
.kpi-num { font-size: 32px; font-weight: 800; font-variant-numeric: tabular-nums; line-height: 1.1; }
.kpi-icon {
  width: 46px;
  height: 46px;
  border-radius: 14px;
  display: flex;
  align-items: center;
  justify-content: center;
}
.kpi-foot {
  margin-top: 14px;
  padding-top: 12px;
  border-top: 1px solid #f1f5f3;
  font-size: 12px;
  color: #94a3b8;
}
.card-head { display: flex; justify-content: space-between; align-items: center; }
.card-badge {
  font-size: 11px;
  font-weight: 600;
  color: #1f6b4e;
  background: #eaf5f0;
  padding: 3px 10px;
  border-radius: 999px;
}
.chart-box { height: 320px; width: 100%; }
</style>
