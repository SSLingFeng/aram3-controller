<template>
  <el-container class="app-shell">
    <el-aside class="app-aside" :class="{ 'is-open': menuOpen }" width="248px">
      <div class="aside-brand">
        <div class="brand-logo">A3</div>
        <div class="brand-text">
          <span class="brand-kicker">ARMA 3 · SERVER CONTROL</span>
          <span class="brand-name">{{ $t('layout.brand') }}</span>
        </div>
      </div>

      <el-menu
        class="app-menu"
        :default-active="active"
        background-color="transparent"
        text-color="#dbe4ee"
        active-text-color="#ffffff"
        router
        @select="onMenuSelect"
      >
        <el-menu-item v-for="item in menuItems" :key="item.path" :index="item.path">
          <el-icon><component :is="item.icon" /></el-icon>
          <span>{{ $t(item.label) }}</span>
        </el-menu-item>
      </el-menu>

      <div class="aside-foot">
        <span class="status-dot"></span>
        <span>CONTROL PANEL READY</span>
      </div>
    </el-aside>

    <div v-if="menuOpen" class="sidebar-backdrop" @click="menuOpen = false"></div>

    <el-container class="app-body">
      <el-header class="app-header">
        <div class="header-left">
          <el-button class="menu-toggle" text @click="menuOpen = !menuOpen">
            <el-icon><Menu /></el-icon>
          </el-button>
          <div class="header-title">
            <span class="header-eyebrow">ARMA 3 · CONTROL PANEL</span>
            <h1>{{ title }}</h1>
          </div>
        </div>

        <div class="header-actions">
          <LanguageSwitcher />
          <div class="user-chip">
            <div class="user-avatar">{{ userInitial }}</div>
            <div class="user-meta">
              <span class="user-name">{{ auth.user?.displayName || auth.user?.username }}</span>
              <span class="user-role">{{ roleLabel }}</span>
            </div>
            <el-tooltip :content="$t('layout.logout')" placement="bottom">
              <el-button class="logout-btn" text @click="onLogout">
                <el-icon><SwitchButton /></el-icon>
              </el-button>
            </el-tooltip>
          </div>
        </div>
      </el-header>

      <el-main class="app-main">
        <router-view />
      </el-main>
    </el-container>
  </el-container>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import {
  Box,
  Connection,
  Download,
  List,
  Lock,
  MapLocation,
  Menu,
  Monitor,
  Setting,
  SwitchButton,
  Tools,
  User,
  VideoPlay
} from '@element-plus/icons-vue'
import { useAuthStore } from '../stores/auth'
import LanguageSwitcher from '../components/LanguageSwitcher.vue'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const { t } = useI18n({ useScope: 'global' })

const menuOpen = ref(false)

const active = computed(() => (route.path.startsWith('/steamcmd') ? '/steamcmd' : route.path))

const titleKeys = {
  instances: 'instances',
  maps: 'maps',
  mods: 'mods',
  'instance-mods': 'instanceMods',
  'instance-config': 'instanceConfig',
  'instance-control': 'instanceControl',
  jobs: 'jobs',
  steamcmd: 'steamcmd',
  users: 'users',
  roles: 'roles',
  settings: 'settings'
}

const title = computed(() => {
  const key = titleKeys[route.name]
  return key ? t('layout.titles.' + key) : t('layout.app')
})

const menuItems = computed(() => {
  const items = [
    { path: '/instances', label: 'layout.menu.instances', icon: Monitor },
    { path: '/maps', label: 'layout.menu.maps', icon: MapLocation },
    { path: '/mods', label: 'layout.menu.mods', icon: Box },
    { path: '/instance-mods', label: 'layout.menu.instanceMods', icon: Connection },
    { path: '/instance-config', label: 'layout.menu.instanceConfig', icon: Setting },
    { path: '/instance-control', label: 'layout.menu.instanceControl', icon: VideoPlay }
  ]
  if (auth.hasPerm('job:manage')) {
    items.push({ path: '/jobs', label: 'layout.menu.jobs', icon: List })
  }
  if (auth.hasPerm('steamcmd:use')) {
    items.push({ path: '/steamcmd', label: 'layout.menu.steamcmd', icon: Download })
  }
  if (auth.hasPerm('user:manage')) {
    items.push(
      { path: '/users', label: 'layout.menu.users', icon: User },
      { path: '/roles', label: 'layout.menu.roles', icon: Lock }
    )
  }
  if (auth.hasPerm('system:settings')) {
    items.push({ path: '/settings', label: 'layout.menu.settings', icon: Tools })
  }
  return items
})

const userInitial = computed(() => {
  const name = auth.user?.displayName || auth.user?.username || 'A'
  return name.trim().charAt(0).toUpperCase()
})

const roleLabel = computed(() =>
  auth.isSuperAdmin ? t('layout.roleSuperAdmin') : t('layout.roleUser')
)

function onMenuSelect() {
  menuOpen.value = false
}

function onLogout() {
  menuOpen.value = false
  auth.logout()
  router.push({ name: 'login' })
}

watch(() => route.fullPath, () => {
  menuOpen.value = false
})
</script>

<style scoped>
.app-shell {
  position: relative;
  height: 100vh;
  overflow: hidden;
  background:
    radial-gradient(circle at 10% 12%, rgba(35, 86, 120, 0.38), transparent 38%),
    radial-gradient(circle at 92% 88%, rgba(120, 82, 38, 0.20), transparent 38%),
    linear-gradient(135deg, #07131f 0%, #0b1d2c 55%, #081520 100%);
}

.app-shell::before {
  content: "";
  position: absolute;
  inset: 0;
  pointer-events: none;
  background-image:
    linear-gradient(rgba(255, 255, 255, 0.028) 1px, transparent 1px),
    linear-gradient(90deg, rgba(255, 255, 255, 0.028) 1px, transparent 1px);
  background-size: 46px 46px;
  -webkit-mask-image: radial-gradient(circle at center, #000 15%, transparent 82%);
  mask-image: radial-gradient(circle at center, #000 15%, transparent 82%);
}

.app-aside {
  position: relative;
  z-index: 3;
  display: flex;
  flex-direction: column;
  overflow: hidden;
  background:
    radial-gradient(circle at 90% 0%, rgba(240, 178, 122, 0.16), transparent 42%),
    linear-gradient(170deg, #16324f 0%, #0c2233 58%, #081724 100%);
  border-right: 1px solid rgba(255, 255, 255, 0.06);
  box-shadow: 18px 0 50px rgba(0, 0, 0, 0.22);
}

.app-aside::before {
  content: "";
  position: absolute;
  inset: 0;
  pointer-events: none;
  background-image:
    linear-gradient(rgba(255, 255, 255, 0.035) 1px, transparent 1px),
    linear-gradient(90deg, rgba(255, 255, 255, 0.035) 1px, transparent 1px);
  background-size: 34px 34px;
  opacity: 0.4;
}

.aside-brand {
  position: relative;
  z-index: 1;
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 16px 20px 12px;
}

.brand-logo {
  flex: 0 0 auto;
  width: 42px;
  height: 42px;
  display: grid;
  place-items: center;
  border-radius: 12px;
  background: linear-gradient(135deg, #f3c08f 0%, #d97b34 100%);
  color: #1d1309;
  font-size: 15px;
  font-weight: 800;
  letter-spacing: 0.04em;
  box-shadow: 0 10px 22px rgba(217, 123, 52, 0.30);
}

.brand-text {
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.brand-kicker {
  font-size: 7.5px;
  font-weight: 700;
  letter-spacing: 0.14em;
  color: rgba(240, 178, 122, 0.82);
  white-space: nowrap;
}

.brand-name {
  font-size: 13px;
  font-weight: 700;
  color: #ffffff;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.app-menu {
  position: relative;
  z-index: 1;
  flex: 1;
  overflow-y: auto;
  overflow-x: hidden;
  border-right: none;
  background: transparent;
  padding: 4px 12px 10px;
}

.app-menu::-webkit-scrollbar,
.app-main::-webkit-scrollbar {
  width: 8px;
  height: 8px;
}

.app-menu::-webkit-scrollbar-thumb,
.app-main::-webkit-scrollbar-thumb {
  border-radius: 8px;
  background: rgba(255, 255, 255, 0.16);
}

.app-menu::-webkit-scrollbar-track,
.app-main::-webkit-scrollbar-track {
  background: transparent;
}

.app-menu :deep(.el-menu-item) {
  height: 38px;
  line-height: 38px;
  margin: 2px 0;
  border-radius: 9px;
  font-size: 12.5px;
  color: rgba(226, 238, 250, 0.66);
  transition: background 0.18s ease, color 0.18s ease;
}

.app-menu :deep(.el-menu-item .el-icon) {
  font-size: 16px;
  margin-right: 9px;
}

.app-menu :deep(.el-menu-item:hover) {
  background: rgba(255, 255, 255, 0.07);
  color: #ffffff;
}

.app-menu :deep(.el-menu-item.is-active) {
  color: #ffffff;
  background: linear-gradient(90deg, rgba(217, 123, 52, 0.24), rgba(217, 123, 52, 0.06));
  box-shadow: inset 3px 0 0 var(--app-accent-soft);
}

.aside-foot {
  position: relative;
  z-index: 1;
  display: flex;
  align-items: center;
  gap: 9px;
  padding: 11px 20px 14px;
  font-size: 8.5px;
  font-weight: 600;
  letter-spacing: 0.14em;
  color: rgba(226, 238, 250, 0.38);
}

.status-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: #5bd67c;
  box-shadow: 0 0 0 4px rgba(91, 214, 124, 0.12);
  animation: status-pulse 2.4s ease-in-out infinite;
}

@keyframes status-pulse {
  0%, 100% { opacity: 1; }
  50% { opacity: 0.42; }
}

.app-body {
  position: relative;
  z-index: 1;
  min-width: 0;
}

.app-header {
  height: 78px;
  padding: 0 26px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  background: rgba(7, 19, 31, 0.34);
  border-bottom: 1px solid rgba(255, 255, 255, 0.06);
  -webkit-backdrop-filter: blur(10px);
  backdrop-filter: blur(10px);
}

.header-left {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
}

.header-title {
  min-width: 0;
}

.header-eyebrow {
  display: block;
  margin-bottom: 3px;
  font-size: 9px;
  font-weight: 700;
  letter-spacing: 0.18em;
  color: rgba(240, 178, 122, 0.78);
}

.header-title h1 {
  margin: 0;
  font-size: 19px;
  line-height: 1.2;
  font-weight: 700;
  color: #ffffff;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.header-actions {
  display: flex;
  align-items: center;
  gap: 14px;
}

.header-actions :deep(.lang-btn) {
  color: #dbe4ee;
  background: rgba(255, 255, 255, 0.06);
  border: 1px solid rgba(255, 255, 255, 0.10);
  border-radius: 10px;
  padding: 7px;
}

.header-actions :deep(.lang-btn:hover) {
  background: rgba(255, 255, 255, 0.14);
  color: #ffffff;
}

.user-chip {
  display: flex;
  align-items: center;
  gap: 9px;
  padding: 5px 6px 5px 5px;
  border-radius: 12px;
  background: rgba(255, 255, 255, 0.06);
  border: 1px solid rgba(255, 255, 255, 0.09);
}

.user-avatar {
  flex: 0 0 auto;
  width: 34px;
  height: 34px;
  display: grid;
  place-items: center;
  border-radius: 9px;
  background: linear-gradient(135deg, #f3c08f 0%, #d97b34 100%);
  color: #1d1309;
  font-size: 13px;
  font-weight: 800;
}

.user-meta {
  display: flex;
  flex-direction: column;
  gap: 1px;
  line-height: 1.2;
  min-width: 0;
}

.user-name {
  max-width: 150px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 12px;
  font-weight: 600;
  color: #ffffff;
}

.user-role {
  font-size: 9px;
  font-weight: 600;
  letter-spacing: 0.08em;
  text-transform: uppercase;
  color: rgba(226, 238, 250, 0.45);
}

.logout-btn {
  color: rgba(226, 238, 250, 0.62);
  padding: 5px;
}

.logout-btn:hover {
  color: #ffffff;
  background: rgba(255, 255, 255, 0.10);
}

.app-main {
  padding: 20px 24px 24px;
  overflow-y: auto;
}

.menu-toggle {
  display: none;
  color: #ffffff;
  padding: 6px;
}

.sidebar-backdrop {
  display: none;
}

@media (max-width: 960px) {
  .app-aside {
    position: fixed;
    top: 0;
    left: 0;
    bottom: 0;
    z-index: 40;
    width: 248px;
    transform: translateX(-100%);
    transition: transform 0.25s ease;
  }
  .app-aside.is-open {
    transform: translateX(0);
  }
  .sidebar-backdrop {
    display: block;
    position: fixed;
    inset: 0;
    z-index: 39;
    background: rgba(4, 10, 17, 0.58);
    -webkit-backdrop-filter: blur(2px);
    backdrop-filter: blur(2px);
  }
  .menu-toggle {
    display: inline-flex;
  }
  .app-header {
    height: 72px;
    padding: 0 16px;
  }
  .app-main {
    padding: 14px;
  }
}

@media (max-width: 560px) {
  .app-header {
    height: 66px;
  }
  .header-eyebrow {
    display: none;
  }
  .header-title h1 {
    font-size: 16px;
  }
  .header-actions {
    gap: 8px;
  }
  .user-meta {
    display: none;
  }
  .user-chip {
    padding: 4px;
  }
  .user-avatar {
    width: 30px;
    height: 30px;
  }
  .app-main {
    padding: 10px;
  }
}
</style>
