<template>
  <el-config-provider :locale="elLocale">
    <router-view />
  </el-config-provider>
</template>

<script setup>
import { computed, onMounted } from 'vue'
import { useI18n } from 'vue-i18n'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import en from 'element-plus/es/locale/lang/en'
import ru from 'element-plus/es/locale/lang/ru'
import { useAuthStore } from './stores/auth'

const { locale } = useI18n({ useScope: 'global' })
const auth = useAuthStore()

const epLocales = { 'zh-CN': zhCn, 'en-US': en, 'ru-RU': ru }
const elLocale = computed(() => epLocales[locale.value] || zhCn)

// 页面刷新 / 重新打开后恢复登录态，并同步最新的用户信息与权限。
// 若 accessToken 已过期，http 拦截器会自动用 refreshToken 续期。
onMounted(async () => {
  if (!auth.isLogin || !auth.autoLogin) {
    return
  }
  try {
    await auth.fetchMe()
  } catch (e) {
    // 401 已由 http 拦截器统一清理登录态并跳转登录页
  }
})
</script>
