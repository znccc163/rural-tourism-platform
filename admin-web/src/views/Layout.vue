<template>
  <el-container class="layout-root">
    <el-aside width="240px" class="aside">
      <div class="brand">
        <div class="brand-icon">
          <svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" stroke-width="2.2">
            <path d="M3 20h18L14 6l-4 7-3-4-4 11z" />
          </svg>
        </div>
        <div>
          <div class="brand-name">山野青岚</div>
          <div class="brand-sub">乡村旅游预约中台</div>
        </div>
      </div>

      <nav class="nav-list">
        <router-link
          v-for="item in navItems"
          :key="item.path"
          :to="item.path"
          class="nav-item"
          :class="{ active: route.path === item.path }"
        >
          <span class="nav-svg" v-html="item.svg"></span>
          <span>{{ item.label }}</span>
        </router-link>
      </nav>

      <div class="aside-footer">
        <div class="status-pill">
          <span class="dot"></span>
          <span>Spring Boot 服务在线</span>
        </div>
      </div>
    </el-aside>

    <el-container class="right-wrap">
      <el-header class="header">
        <div class="header-left">
          <div class="breadcrumb-title">{{ route.meta.title }}</div>
          <span class="date-chip">{{ todayLabel }}</span>
        </div>

        <div class="header-right">
          <div class="admin-chip">
            <div class="admin-avatar">{{ adminName.slice(0, 1) }}</div>
            <div class="admin-meta">
              <div class="admin-name">{{ adminName }}</div>
              <div class="admin-role">超级管理员</div>
            </div>
          </div>
          <el-button size="small" plain type="danger" @click="logout">退出</el-button>
        </div>
      </el-header>

      <el-main class="main">
        <router-view />
      </el-main>
    </el-container>
  </el-container>
</template>

<script setup>
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'

const route = useRoute()
const router = useRouter()

const navItems = [
  {
    path: '/dashboard',
    label: '数据统计看板',
    svg: '<svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="3" width="7" height="9" rx="1.5"/><rect x="14" y="3" width="7" height="5" rx="1.5"/><rect x="14" y="12" width="7" height="9" rx="1.5"/><rect x="3" y="16" width="7" height="5" rx="1.5"/></svg>'
  },
  {
    path: '/spots',
    label: '乡村景点管理',
    svg: '<svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 2C8.1 2 5 5.1 5 9c0 5.2 7 13 7 13s7-7.8 7-13c0-3.9-3.1-7-7-7z"/><circle cx="12" cy="9" r="2.5"/></svg>'
  },
  {
    path: '/schedules',
    label: '分时段名额排班',
    svg: '<svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="4" width="18" height="18" rx="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/></svg>'
  },
  {
    path: '/bookings',
    label: '预约订单与核销',
    svg: '<svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2"><path d="M3 7a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2v3a2 2 0 0 0 0 4v3a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-3a2 2 0 0 0 0-4V7z"/><line x1="9" y1="5" x2="9" y2="19" stroke-dasharray="2 2"/></svg>'
  },
  {
    path: '/others',
    label: '用户 / 评价 / 公告',
    svg: '<svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2"><path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M23 21v-2a4 4 0 0 0-3-3.87"/><path d="M16 3.13a4 4 0 0 1 0 7.75"/></svg>'
  },
  {
    path: '/audit-logs',
    label: '操作审计日志',
    svg: '<svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/><path d="M9 12l2 2 4-4"/></svg>'
  }
]

const todayLabel = computed(() => {
  const d = new Date()
  const week = ['日', '一', '二', '三', '四', '五', '六'][d.getDay()]
  return `${d.getFullYear()}年${d.getMonth() + 1}月${d.getDate()}日 · 星期${week}`
})

const adminName = computed(() => {
  try {
    const u = JSON.parse(localStorage.getItem('admin_user') || '{}')
    return u.nickname || '平台管理员'
  } catch {
    return '平台管理员'
  }
})

function logout() {
  localStorage.removeItem('admin_token')
  localStorage.removeItem('admin_user')
  router.push('/login')
}
</script>

<style scoped>
.layout-root { height: 100vh; overflow: hidden; }
.aside {
  background: linear-gradient(180deg, #0e241b 0%, #163729 100%);
  color: #ffffff;
  display: flex;
  flex-direction: column;
  padding: 20px 14px;
  box-shadow: 4px 0 20px rgba(14, 36, 27, 0.14);
}
.brand {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 6px 10px 24px;
  border-bottom: 1px solid rgba(255, 255, 255, 0.08);
  margin-bottom: 18px;
}
.brand-icon {
  width: 40px;
  height: 40px;
  border-radius: 12px;
  background: linear-gradient(135deg, #52b788, #2d6a4f);
  display: flex;
  align-items: center;
  justify-content: center;
  color: #fff;
  flex-shrink: 0;
}
.brand-name { font-size: 16px; font-weight: 700; letter-spacing: 1px; }
.brand-sub { font-size: 11px; color: rgba(216, 243, 220, 0.65); margin-top: 2px; }
.nav-list { flex: 1; display: flex; flex-direction: column; gap: 6px; }
.nav-item {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px 14px;
  border-radius: 12px;
  color: rgba(216, 243, 220, 0.78);
  text-decoration: none;
  font-size: 14px;
  font-weight: 500;
  transition: all 0.18s ease;
}
.nav-item:hover {
  background: rgba(255, 255, 255, 0.07);
  color: #ffffff;
}
.nav-item.active {
  background: linear-gradient(90deg, rgba(82, 183, 136, 0.28), rgba(82, 183, 136, 0.1));
  color: #ffffff;
  font-weight: 600;
  box-shadow: inset 3px 0 0 #74c69d;
}
.nav-svg { display: inline-flex; align-items: center; }
.aside-footer {
  padding-top: 14px;
  border-top: 1px solid rgba(255, 255, 255, 0.08);
}
.status-pill {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 12px;
  color: rgba(216, 243, 220, 0.8);
  background: rgba(255, 255, 255, 0.06);
  padding: 10px 12px;
  border-radius: 10px;
}
.dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: #52b788;
  box-shadow: 0 0 0 4px rgba(82, 183, 136, 0.22);
}
.right-wrap { background: #f4f7f5; overflow: hidden; }
.header {
  height: 64px;
  background: rgba(255, 255, 255, 0.92);
  backdrop-filter: blur(8px);
  border-bottom: 1px solid rgba(19, 42, 31, 0.07);
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 26px;
}
.header-left { display: flex; align-items: center; gap: 14px; }
.breadcrumb-title { font-size: 18px; font-weight: 700; color: #132a1f; }
.date-chip {
  font-size: 12px;
  color: #52796f;
  background: #eaf5f0;
  padding: 4px 12px;
  border-radius: 999px;
}
.header-right { display: flex; align-items: center; gap: 14px; }
.admin-chip { display: flex; align-items: center; gap: 10px; }
.admin-avatar {
  width: 34px;
  height: 34px;
  border-radius: 10px;
  background: linear-gradient(135deg, #1b4332, #40916c);
  color: #fff;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 14px;
}
.admin-name { font-size: 13px; font-weight: 700; color: #132a1f; line-height: 1.2; }
.admin-role { font-size: 11px; color: #64748b; }
.main { padding: 22px 26px; overflow-y: auto; }
</style>
