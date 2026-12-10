<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { RouterLink, RouterView, useRoute } from 'vue-router'
import { api } from './api'
import { useAppStore } from './stores/app'

const store = useAppStore()
const route = useRoute()
const userMenuOpen = ref(false)
const cityMenuOpen = ref(false)
const cities = ['杭州', '上海', '北京', '成都', '全部']
const loginOpen = computed({ get: () => store.loginDialog, set: (value) => { store.loginDialog = value } })
const phone = ref('')
const code = ref('')
const codeSent = ref(false)
const busy = ref(false)
const loginError = ref('')
const currentNav = computed(() => {
  if (['event', 'checkout'].includes(String(route.name))) return 'discover'
  if (route.name === 'order-detail') return 'orders'
  return String(route.name || 'discover')
})

function closeCityMenuOnOutsideClick(event) {
  if (!event.target.closest('.city-picker')) cityMenuOpen.value = false
}
onMounted(() => {
  store.initialize()
  document.addEventListener('click', closeCityMenuOnOutsideClick)
})
onBeforeUnmount(() => document.removeEventListener('click', closeCityMenuOnOutsideClick))

async function sendCode() {
  loginError.value = ''
  if (!/^1\d{10}$/.test(phone.value)) {
    loginError.value = '请输入有效的 11 位手机号'
    return
  }
  busy.value = true
  try {
    const result = await api.sendCode(phone.value)
    codeSent.value = true
    if (result && result.demoCode) code.value = result.demoCode
    store.notify(result && result.demoCode ? '演示验证码已填入：246810' : '验证码已发送，请注意查收')
  } catch (error) {
    loginError.value = error.message || '验证码发送失败'
  } finally {
    busy.value = false
    store.syncSource()
  }
}
async function submitLogin() {
  loginError.value = ''
  if (!/^1\d{10}$/.test(phone.value) || !/^\d{6}$/.test(code.value)) {
    loginError.value = '请检查手机号和 6 位验证码'
    return
  }
  busy.value = true
  try {
    await store.login(phone.value, code.value)
    loginOpen.value = false
    userMenuOpen.value = false
    phone.value = ''
    code.value = ''
    codeSent.value = false
  } catch (error) {
    loginError.value = error.message || '登录失败，请重试'
  } finally {
    busy.value = false
  }
}
async function logout() {
  await store.logout()
  userMenuOpen.value = false
}
</script>

<template>
  <div class="site-shell">
    <header class="topbar">
      <RouterLink class="brand" to="/" aria-label="开场首页">
        <span class="brand-mark"><i></i><i></i><i></i></span>
        <span class="brand-word">开场<span>.</span></span>
        <span class="brand-caption">LIVE & EVENT</span>
      </RouterLink>
      <nav class="main-nav" aria-label="主导航">
        <RouterLink to="/" :class="{ active: currentNav === 'discover' }">发现</RouterLink>
        <RouterLink to="/community" :class="{ active: currentNav === 'community' }">社区</RouterLink>
        <RouterLink to="/ranking" :class="{ active: currentNav === 'ranking' }">热度榜</RouterLink>
        <RouterLink to="/orders" :class="{ active: currentNav === 'orders' }">我的票夹</RouterLink>
      </nav>
      <div class="top-actions">
        <div class="city-picker">
          <button class="city-trigger" type="button" :aria-expanded="cityMenuOpen" aria-haspopup="listbox" @click.stop="cityMenuOpen = !cityMenuOpen">
            <span class="city-pin" aria-hidden="true">⌖</span><span>{{ store.city }}</span><span class="city-chevron" :class="{ open: cityMenuOpen }">⌄</span>
          </button>
          <div v-if="cityMenuOpen" class="city-menu" role="listbox" aria-label="选择城市">
            <span class="city-menu-heading">选择演出城市</span>
            <button v-for="city in cities" :key="city" type="button" role="option" :aria-selected="store.city === city" :class="{ selected: store.city === city }" @click="store.setCity(city); store.refreshEvents(); cityMenuOpen = false">
              <span>{{ city }}</span><i v-if="store.city === city">✓</i>
            </button>
          </div>
        </div>
        <button v-if="!store.user" class="button button-dark login-trigger" @click="loginOpen = true">登录 / 注册</button>
        <div v-else class="account-wrap">
          <button class="account-button" :aria-expanded="userMenuOpen" @click="userMenuOpen = !userMenuOpen">
            <span class="avatar-mini"><img v-if="store.user.icon" :src="store.user.icon" alt=""><span v-else>{{ (store.user.nickName || '我').slice(0, 1) }}</span></span>
            <span>{{ store.user.nickName || '现场用户' }}</span><span class="chevron">⌄</span>
          </button>
          <div v-if="userMenuOpen" class="account-menu">
            <RouterLink to="/me" @click="userMenuOpen = false">个人中心</RouterLink>
            <RouterLink to="/orders" @click="userMenuOpen = false">我的订单</RouterLink>
            <button @click="logout">退出登录</button>
          </div>
        </div>
      </div>
    </header>

    <div v-if="store.isDemo" class="source-banner">
      <span class="source-dot"></span>
      当前显示本地体验数据。页面刷新时会重新检测后端接口并优先加载实时数据。
      <span v-if="store.dataModeReason" class="source-reason">接口状态：{{ store.dataModeReason }}</span>
    </div>

    <main class="main-content">
      <RouterView v-slot="{ Component }">
        <Transition name="page" mode="out-in">
          <component :is="Component" :key="route.fullPath" />
        </Transition>
      </RouterView>
    </main>

    <footer class="site-footer">
      <RouterLink class="brand footer-brand" to="/"><span class="brand-mark"><i></i><i></i><i></i></span><span class="brand-word">开场<span>.</span></span></RouterLink>
      <span>给热爱一个现场。</span>
      <span>演出发现 · 现场社区 · 在线票夹</span>
    </footer>

    <Transition name="fade">
      <div v-if="loginOpen" class="modal-backdrop" @click.self="loginOpen = false">
        <section class="login-modal" role="dialog" aria-modal="true" aria-labelledby="loginTitle">
          <button class="modal-close" aria-label="关闭" @click="loginOpen = false">×</button>
          <span class="eyebrow">WELCOME TO THE SHOW</span>
          <h2 id="loginTitle">好现场，值得入场。</h2>
          <p>手机号验证后即可关注演出、发布动态和管理订单。</p>
          <form @submit.prevent="submitLogin">
            <label for="loginPhone">手机号</label>
            <input id="loginPhone" v-model.trim="phone" autocomplete="tel" inputmode="numeric" maxlength="11" placeholder="请输入手机号">
            <label for="loginCode">短信验证码</label>
            <div class="code-field">
              <input id="loginCode" v-model.trim="code" autocomplete="one-time-code" inputmode="numeric" maxlength="6" placeholder="输入 6 位验证码">
              <button type="button" :disabled="busy" @click="sendCode">{{ codeSent ? '重新获取' : '获取验证码' }}</button>
            </div>
            <p v-if="store.isDemo" class="demo-code">本地体验验证码：246810</p>
            <p v-if="loginError" class="form-error" role="alert">{{ loginError }}</p>
            <button class="button button-dark submit-login" type="submit" :disabled="busy">{{ busy ? '正在验证…' : '手机号快捷登录' }} <span>↗</span></button>
          </form>
          <small class="modal-note">真实短信和账号认证将在对应后端接口接通后启用。</small>
        </section>
      </div>
    </Transition>
    <Transition name="toast"><div v-if="store.toastMessage" class="toast-message" role="status">{{ store.toastMessage }}</div></Transition>
  </div>
</template>
