<template>
  <div class="login-page">
    <div class="bg-layer" aria-hidden="true">
      <div class="bg-grid"></div>
      <div class="bg-glow glow-a"></div>
      <div class="bg-glow glow-b"></div>
    </div>

    <div class="lang-corner">
      <LanguageSwitcher />
    </div>

    <main class="login-shell">
      <section class="brand-panel">
        <div class="brand-top">
          <div class="logo-mark">A3</div>
          <div class="brand-copy">
            <span class="brand-kicker">ARMA 3 · SERVER CONTROL</span>
            <h1>{{ $t('login.title') }}</h1>
          </div>
        </div>

        <p class="brand-lead">{{ $t('login.brandLead') }}</p>

        <ul class="feature-list">
          <li>
            <el-icon class="feature-icon"><Monitor /></el-icon>
            <div>
              <strong>{{ $t('login.featureInstances') }}</strong>
              <span>{{ $t('login.featureInstancesDesc') }}</span>
            </div>
          </li>
          <li>
            <el-icon class="feature-icon"><Box /></el-icon>
            <div>
              <strong>{{ $t('login.featureMods') }}</strong>
              <span>{{ $t('login.featureModsDesc') }}</span>
            </div>
          </li>
          <li>
            <el-icon class="feature-icon"><ChatDotRound /></el-icon>
            <div>
              <strong>{{ $t('login.featureRcon') }}</strong>
              <span>{{ $t('login.featureRconDesc') }}</span>
            </div>
          </li>
        </ul>

        <div class="brand-footer">
          <span class="status-dot"></span>
          <span>CONTROL PANEL READY</span>
        </div>
      </section>

      <section class="form-panel">
        <div class="form-head">
          <span class="form-eyebrow">{{ $t('login.welcomeBack') }}</span>
          <span class="secure-badge">
            <el-icon><Lock /></el-icon>
            {{ $t('login.secureAuth') }}
          </span>
          <h2>{{ $t('login.signInTitle') }}</h2>
          <p class="form-sub">{{ $t('login.signInSubtitle') }}</p>
        </div>

        <el-form class="login-form" label-position="top" @submit.prevent="onSubmit">
          <el-form-item :label="$t('common.username')">
            <el-input
              v-model="username"
              size="large"
              :placeholder="$t('login.usernamePlaceholder')"
              autocomplete="username"
              autofocus
            >
              <template #prefix><el-icon><User /></el-icon></template>
            </el-input>
          </el-form-item>

          <el-form-item :label="$t('common.password')">
            <el-input
              v-model="password"
              size="large"
              type="password"
              show-password
              :placeholder="$t('login.passwordPlaceholder')"
              autocomplete="current-password"
            >
              <template #prefix><el-icon><Lock /></el-icon></template>
            </el-input>
          </el-form-item>

          <div class="login-options">
            <el-checkbox v-model="rememberAccount" @change="onRememberAccountChange">{{ $t('login.rememberAccount') }}</el-checkbox>
            <el-checkbox v-model="rememberPassword" @change="onRememberPasswordChange">{{ $t('login.rememberPassword') }}</el-checkbox>
            <el-tooltip :content="$t('login.autoLoginTip')" placement="top">
              <el-checkbox v-model="autoLogin">{{ $t('login.autoLogin') }}</el-checkbox>
            </el-tooltip>
          </div>

          <el-button class="submit-btn" type="primary" size="large" native-type="submit" :loading="loading">
            {{ $t('login.loginBtn') }}
          </el-button>
        </el-form>

        <div class="first-start-tip">
          <el-icon><InfoFilled /></el-icon>
          <span>{{ $t('login.firstStartTip') }}</span>
        </div>
      </section>
    </main>

    <footer class="page-foot">{{ $t('login.techStack') }}</footer>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useI18n } from 'vue-i18n'
import { Box, ChatDotRound, InfoFilled, Lock, Monitor, User } from '@element-plus/icons-vue'
import { useAuthStore } from '../stores/auth'
import LanguageSwitcher from '../components/LanguageSwitcher.vue'
import { readSecureJson, writeSecureJson, removeSecure } from '../utils/secureStorage'

const { t } = useI18n({ useScope: 'global' })
const router = useRouter()
const auth = useAuthStore()
const username = ref('')
const password = ref('')
const loading = ref(false)
const rememberAccount = ref(false)
const rememberPassword = ref(false)
const autoLogin = ref(false)

// 记住账号 / 密码 / 自动登录选项（与登录会话分开存储）
const PREFS_KEY = 'aram3_login_prefs'

function loadPrefs() {
  try {
    const prefs = readSecureJson(PREFS_KEY)
    if (!prefs) {
      return
    }
    rememberAccount.value = !!prefs.rememberUsername
    rememberPassword.value = !!prefs.rememberPassword
    autoLogin.value = !!prefs.autoLogin
    if (prefs.rememberUsername || prefs.rememberPassword) {
      username.value = prefs.username || ''
    }
    if (prefs.rememberPassword) {
      password.value = prefs.password || ''
    }
  } catch (e) {
    // ignore malformed preferences
  }
}

function savePrefs() {
  try {
    if (!rememberAccount.value && !rememberPassword.value && !autoLogin.value) {
      removeSecure(PREFS_KEY)
      return
    }
    writeSecureJson(PREFS_KEY, {
      rememberUsername: rememberAccount.value,
      rememberPassword: rememberPassword.value,
      autoLogin: autoLogin.value,
      username: (rememberAccount.value || rememberPassword.value) ? username.value : '',
      password: rememberPassword.value ? password.value : ''
    })
  } catch (e) {
    // ignore quota / private mode errors
  }
}

function onRememberAccountChange(checked) {
  if (!checked) {
    rememberPassword.value = false
  }
}

function onRememberPasswordChange(checked) {
  if (checked) {
    rememberAccount.value = true
  }
}

async function onSubmit() {
  if (loading.value) {
    return
  }
  if (!username.value || !password.value) {
    ElMessage.warning(t('login.msg.enterUsernamePassword'))
    return
  }
  loading.value = true
  try {
    await auth.login(username.value, password.value, autoLogin.value)
    savePrefs()
    ElMessage.success(t('login.msg.loginSuccess'))
    router.push({ name: 'instances' })
  } catch (e) {
    ElMessage.error(e.message || t('login.msg.loginFailed'))
  } finally {
    loading.value = false
  }
}

onMounted(loadPrefs)
</script>

<style scoped>
.login-page {
  --el-color-primary: #d97b34;
  --el-color-primary-light-3: #e59a5f;
  --el-color-primary-light-5: #edb48a;
  --el-color-primary-light-7: #f4cfb3;
  --el-color-primary-light-8: #f8ddc9;
  --el-color-primary-light-9: #fbeee4;
  --el-color-primary-dark-2: #b96526;

  position: relative;
  min-height: 100vh;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 36px 20px 24px;
  overflow-x: hidden;
  overflow-y: auto;
  background:
    radial-gradient(circle at 12% 18%, rgba(35, 86, 120, 0.55), transparent 42%),
    radial-gradient(circle at 88% 82%, rgba(120, 82, 38, 0.30), transparent 42%),
    linear-gradient(135deg, #07131f 0%, #0b1d2c 55%, #081520 100%);
}

.bg-layer {
  position: absolute;
  inset: 0;
  overflow: hidden;
  pointer-events: none;
}

.bg-grid {
  position: absolute;
  inset: 0;
  pointer-events: none;
  background-image:
    linear-gradient(rgba(255, 255, 255, 0.035) 1px, transparent 1px),
    linear-gradient(90deg, rgba(255, 255, 255, 0.035) 1px, transparent 1px);
  background-size: 46px 46px;
  -webkit-mask-image: radial-gradient(circle at center, #000 10%, transparent 78%);
  mask-image: radial-gradient(circle at center, #000 10%, transparent 78%);
}

.bg-glow {
  position: absolute;
  border-radius: 50%;
  filter: blur(80px);
  pointer-events: none;
}
.glow-a {
  width: 460px;
  height: 460px;
  top: -160px;
  left: -140px;
  background: rgba(31, 95, 139, 0.55);
}
.glow-b {
  width: 380px;
  height: 380px;
  right: -120px;
  bottom: -150px;
  background: rgba(217, 123, 52, 0.22);
}

.lang-corner {
  position: absolute;
  top: 22px;
  right: 26px;
  z-index: 3;
}
.lang-corner :deep(.lang-btn) {
  color: #dbe4ee;
  padding: 8px;
  border-radius: 10px;
  background: rgba(255, 255, 255, 0.06);
  border: 1px solid rgba(255, 255, 255, 0.10);
  transition: background 0.2s ease, color 0.2s ease;
}
.lang-corner :deep(.lang-btn:hover) {
  background: rgba(255, 255, 255, 0.14);
  color: #ffffff;
}

.login-shell {
  position: relative;
  z-index: 1;
  display: grid;
  grid-template-columns: 1.05fr 1fr;
  width: min(1040px, 100%);
  min-height: 580px;
  border-radius: 26px;
  overflow: hidden;
  background: #ffffff;
  box-shadow:
    0 40px 100px rgba(0, 0, 0, 0.50),
    0 0 0 1px rgba(255, 255, 255, 0.06);
}

.brand-panel {
  position: relative;
  display: flex;
  flex-direction: column;
  padding: 46px 48px 38px;
  color: #eaf2fb;
  overflow: hidden;
  background:
    radial-gradient(circle at 88% 10%, rgba(240, 178, 122, 0.20), transparent 42%),
    linear-gradient(160deg, #16324f 0%, #0c2233 58%, #081724 100%);
}
.brand-panel::before {
  content: '';
  position: absolute;
  inset: 0;
  background-image:
    linear-gradient(rgba(255, 255, 255, 0.04) 1px, transparent 1px),
    linear-gradient(90deg, rgba(255, 255, 255, 0.04) 1px, transparent 1px);
  background-size: 36px 36px;
  opacity: 0.45;
}
.brand-panel::after {
  content: '';
  position: absolute;
  right: -120px;
  bottom: -150px;
  width: 320px;
  height: 320px;
  border-radius: 50%;
  border: 1px solid rgba(240, 178, 122, 0.16);
  box-shadow:
    0 0 0 44px rgba(240, 178, 122, 0.035),
    0 0 0 88px rgba(240, 178, 122, 0.018);
}
.brand-panel > * {
  position: relative;
  z-index: 1;
}

.brand-top {
  display: flex;
  align-items: center;
  gap: 16px;
}
.logo-mark {
  flex: 0 0 auto;
  width: 54px;
  height: 54px;
  display: grid;
  place-items: center;
  border-radius: 15px;
  background: linear-gradient(135deg, #f3c08f 0%, #d97b34 100%);
  color: #1d1309;
  font-size: 19px;
  font-weight: 800;
  letter-spacing: 0.04em;
  box-shadow: 0 12px 26px rgba(217, 123, 52, 0.34);
}
.brand-copy {
  min-width: 0;
}
.brand-kicker {
  display: block;
  margin-bottom: 5px;
  font-size: 10px;
  font-weight: 700;
  letter-spacing: 0.20em;
  color: rgba(240, 178, 122, 0.88);
}
.brand-copy h1 {
  margin: 0;
  font-size: 26px;
  line-height: 1.2;
  font-weight: 700;
  color: #ffffff;
}

.brand-lead {
  margin: 30px 0 0;
  max-width: 380px;
  font-size: 14px;
  line-height: 1.75;
  color: rgba(226, 238, 250, 0.66);
}

.feature-list {
  list-style: none;
  margin: 34px 0 0;
  padding: 0;
  display: grid;
  gap: 20px;
}
.feature-list li {
  display: flex;
  align-items: flex-start;
  gap: 14px;
}
.feature-icon {
  flex: 0 0 auto;
  width: 40px;
  height: 40px;
  border-radius: 12px;
  display: grid;
  place-items: center;
  font-size: 18px;
  color: #f0b27a;
  background: rgba(255, 255, 255, 0.07);
  border: 1px solid rgba(255, 255, 255, 0.10);
}
.feature-list strong {
  display: block;
  margin-bottom: 3px;
  font-size: 14px;
  font-weight: 600;
  color: #ffffff;
}
.feature-list span {
  display: block;
  font-size: 12px;
  line-height: 1.55;
  color: rgba(226, 238, 250, 0.55);
}

.brand-footer {
  margin-top: auto;
  padding-top: 34px;
  display: flex;
  align-items: center;
  gap: 10px;
  font-size: 10px;
  font-weight: 600;
  letter-spacing: 0.16em;
  color: rgba(226, 238, 250, 0.40);
}
.status-dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: #5bd67c;
  box-shadow: 0 0 0 4px rgba(91, 214, 124, 0.12);
  animation: pulse 2.4s ease-in-out infinite;
}
@keyframes pulse {
  0%, 100% { opacity: 1; }
  50% { opacity: 0.45; }
}

.form-panel {
  display: flex;
  flex-direction: column;
  justify-content: center;
  padding: 50px 48px 42px;
  background: #ffffff;
}

.form-head {
  position: relative;
  margin-bottom: 28px;
}
.form-eyebrow {
  display: block;
  font-size: 10px;
  font-weight: 700;
  letter-spacing: 0.20em;
  color: #b06a2e;
}
.secure-badge {
  position: absolute;
  top: -2px;
  right: 0;
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 4px 9px;
  border-radius: 999px;
  font-size: 10px;
  font-weight: 600;
  color: #6b7280;
  background: #f4f6f9;
  border: 1px solid #e6ebf1;
}
.form-head h2 {
  margin: 8px 0 6px;
  font-size: 27px;
  line-height: 1.2;
  font-weight: 700;
  color: #102033;
}
.form-sub {
  margin: 0;
  font-size: 13px;
  line-height: 1.5;
  color: #7b8794;
}

.login-form :deep(.el-form-item) {
  margin-bottom: 18px;
}
.login-form :deep(.el-form-item__label) {
  padding-bottom: 6px;
  font-size: 12px;
  font-weight: 600;
  line-height: 1.2;
  color: #374151;
}
.login-form :deep(.el-input__wrapper) {
  border-radius: 10px;
  padding: 2px 12px;
  box-shadow: 0 0 0 1px #dfe5ec inset;
  transition: box-shadow 0.2s ease;
}
.login-form :deep(.el-input__wrapper.is-focus) {
  box-shadow:
    0 0 0 1px var(--el-color-primary) inset,
    0 0 0 3px rgba(217, 123, 52, 0.12);
}
.login-form :deep(.el-input__prefix) {
  color: #9aa5b1;
}

.login-options {
  display: flex;
  flex-wrap: wrap;
  gap: 6px 16px;
  margin: 2px 0 20px;
  line-height: 1.4;
}
.login-options :deep(.el-checkbox) {
  height: 22px;
  margin-right: 0;
}
.login-options :deep(.el-checkbox__label) {
  font-size: 12px;
  color: #5b6572;
}

.submit-btn {
  width: 100%;
  height: 44px;
  border: 0;
  border-radius: 10px;
  font-size: 14px;
  font-weight: 600;
  letter-spacing: 0.04em;
  box-shadow: 0 12px 26px rgba(201, 107, 39, 0.24);
  transition: transform 0.18s ease, box-shadow 0.18s ease, filter 0.18s ease;
}
.submit-btn:hover {
  transform: translateY(-1px);
  filter: brightness(1.04);
  box-shadow: 0 14px 30px rgba(201, 107, 39, 0.30);
}
.submit-btn:active {
  transform: translateY(0);
}

.first-start-tip {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  margin-top: 24px;
  padding: 11px 12px;
  border-radius: 10px;
  font-size: 12px;
  line-height: 1.55;
  color: #6b7280;
  background: #f6f8fb;
  border: 1px solid #e8edf3;
}
.first-start-tip .el-icon {
  flex: 0 0 auto;
  margin-top: 2px;
  color: #9aa5b1;
}

.page-foot {
  position: relative;
  z-index: 1;
  margin-top: 18px;
  font-size: 10px;
  letter-spacing: 0.10em;
  color: rgba(226, 238, 250, 0.32);
}

@media (max-width: 900px) {
  .login-shell {
    grid-template-columns: 1fr;
    max-width: 470px;
    min-height: 0;
  }
  .brand-panel {
    padding: 26px 30px 24px;
  }
  .brand-lead,
  .feature-list,
  .brand-footer {
    display: none;
  }
  .brand-copy h1 {
    font-size: 21px;
  }
  .brand-kicker {
    font-size: 9px;
  }
  .logo-mark {
    width: 46px;
    height: 46px;
    border-radius: 13px;
    font-size: 16px;
  }
  .form-panel {
    padding: 32px 30px 34px;
  }
}

@media (max-width: 520px) {
  .login-page {
    padding: 18px 12px 16px;
  }
  .login-shell {
    border-radius: 18px;
  }
  .brand-panel {
    padding: 22px 22px 20px;
  }
  .form-panel {
    padding: 26px 20px 30px;
  }
  .form-head h2 {
    font-size: 23px;
  }
  .secure-badge {
    display: none;
  }
  .lang-corner {
    top: 12px;
    right: 14px;
  }
}
</style>
