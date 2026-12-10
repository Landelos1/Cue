<script setup>
import { computed, onMounted, ref } from 'vue'
import { api } from '../api'
import { useAppStore } from '../stores/app'

const store = useAppStore()
const profile = ref(null)
const orders = ref([])
const followedEvents = ref([])
const loading = ref(true)
const saving = ref(false)
const profileEditorOpen = ref(false)
const draftNickname = ref('')
const draftAvatarUrl = ref('')
const avatarInput = ref(null)
const uploadingAvatar = ref(false)
const error = ref('')
const editorError = ref('')
const ticketCount = computed(() => orders.value.reduce((total, order) => total + Number(order.quantity || 0), 0))

onMounted(load)
async function load() {
  if (!store.user) { loading.value = false; return }
  loading.value = true
  error.value = ''
  try {
    const values = await Promise.all([api.getProfileSummary(), api.getOrders(), api.getFollowedEvents()])
    profile.value = values[0]
    orders.value = values[1]
    followedEvents.value = values[2]
    store.syncSource()
  } catch (cause) { error.value = cause.message || '个人资料加载失败' }
  finally { loading.value = false }
}
function openProfileEditor() {
  draftNickname.value = store.user.nickName || ''
  draftAvatarUrl.value = store.user.icon || ''
  editorError.value = ''
  profileEditorOpen.value = true
}
function closeProfileEditor() {
  if (saving.value || uploadingAvatar.value) return
  profileEditorOpen.value = false
}
async function saveProfile() {
  const value = draftNickname.value.trim()
  if (!value) { editorError.value = '昵称不能为空'; return }
  if (value.length > 32) { editorError.value = '昵称不能超过 32 个字符'; return }
  saving.value = true
  editorError.value = ''
  try {
    const updated = await api.updateProfile({ nickname: value, icon: draftAvatarUrl.value })
    store.setUser({ ...store.user, ...updated, nickName: updated.nickName || value })
    profile.value = { ...profile.value, user: store.user }
    store.notify('资料已保存')
    store.syncSource()
    profileEditorOpen.value = false
  } catch (cause) { editorError.value = cause.message || '保存失败' }
  finally { saving.value = false }
}
function chooseAvatar() { avatarInput.value?.click() }
async function uploadAvatar(event) {
  const file = event.target.files?.[0]
  event.target.value = ''
  if (!file) return
  if (!['image/jpeg', 'image/png'].includes(file.type)) { editorError.value = '头像仅支持 JPG、PNG 图片'; return }
  if (file.size > 5 * 1024 * 1024) { editorError.value = '头像不能超过 5MB'; return }
  uploadingAvatar.value = true
  editorError.value = ''
  try {
    draftAvatarUrl.value = await api.uploadImage(file)
  } catch (cause) { editorError.value = cause.message || '头像上传失败' }
  finally { uploadingAvatar.value = false }
}
function money(cents) { return (Number(cents || 0) / 100).toFixed(0) }
function dateText(value) {
  if (!value) return '场次待定'
  const date = new Date(value)
  return Number.isNaN(date.getTime()) ? value : new Intl.DateTimeFormat('zh-CN', { month: 'long', day: 'numeric', weekday: 'short' }).format(date)
}
function statusLabel(status) {
  return ({ PENDING_PAYMENT: '待支付', PAID: '已支付', CANCELLED: '已取消', EXPIRED: '已超时', CHECKED_IN: '已核验' })[status] || '处理中'
}
</script>

<template>
  <section class="page-wrap profile-page">
    <header class="page-heading profile-page-heading">
      <div><span class="eyebrow">YOUR LIVE PROFILE</span><h1>个人中心</h1><p>管理你的账号、关注的演出和每一张现场门票。</p></div>
      <RouterLink class="button button-outline profile-discover-link" to="/">发现新现场 <span>↗</span></RouterLink>
    </header>

    <div v-if="!store.user" class="empty-state"><strong>登录后查看个人中心</strong><p>登录后可以查看订单、更新昵称并管理演出关注。</p><button class="button button-dark" @click="store.loginDialog = true">登录 / 注册</button></div>
    <div v-else-if="loading" class="loading-state"><strong>正在加载个人资料…</strong></div>
    <div v-else-if="error && !profile" class="error-state"><strong>个人资料暂时不可用</strong><p>{{ error }}</p><button class="button button-dark" @click="load">重试</button></div>

    <div v-else class="profile-dashboard">
      <aside class="profile-sidebar">
        <section class="profile-identity card-surface">
          <div class="profile-cover"><span>YOUR LIVE LIFE</span><b>✳</b><i></i></div>
          <div class="profile-identity-body">
            <div class="profile-avatar"><img v-if="store.user.icon" :src="store.user.icon" alt="用户头像"><span v-else>{{ (store.user.nickName || '我').slice(0, 1) }}</span></div>
            <span class="profile-role"><i></i> 现场观众</span>
            <h2>{{ store.user.nickName }}</h2>
            <p class="profile-phone">{{ store.user.phone }}</p>
            <p v-if="error" class="form-error">{{ error }}</p>
            <button type="button" class="button button-outline profile-edit-trigger" @click="openProfileEditor">修改个人信息</button>
          </div>
        </section>
        <nav class="profile-shortcuts card-surface" aria-label="个人中心快捷入口">
          <RouterLink to="/orders"><span class="shortcut-icon">▤</span><span><b>我的票夹</b><small>查看订单与门票</small></span><i>→</i></RouterLink>
          <RouterLink to="/community"><span class="shortcut-icon">✎</span><span><b>我的社区</b><small>分享演出故事</small></span><i>→</i></RouterLink>
          <RouterLink to="/"><span class="shortcut-icon">⌕</span><span><b>发现演出</b><small>找下一场现场</small></span><i>→</i></RouterLink>
        </nav>
      </aside>

      <div class="profile-main-column">
        <section class="profile-welcome">
          <div><span class="eyebrow">WELCOME BACK</span><h2>{{ store.user.nickName }}，<br>下一场现场等你。</h2><p>关注演出、购票和社区动态都会汇总在这里。</p><RouterLink class="profile-welcome-link" to="/">去发现演出 <span>↗</span></RouterLink></div>
          <div class="welcome-art"><span>LIVE</span><b>✳</b><i></i></div>
        </section>

        <section class="profile-stats" aria-label="个人数据">
          <RouterLink class="profile-stat card-surface" to="/orders"><span class="stat-icon">▤</span><span class="stat-label">我的订单</span><strong>{{ profile?.orderCount ?? orders.length }}</strong><small>查看购票记录 <i>→</i></small></RouterLink>
          <RouterLink class="profile-stat card-surface" to="/"><span class="stat-icon">♡</span><span class="stat-label">关注演出</span><strong>{{ profile?.followedEventCount ?? followedEvents.length }}</strong><small>持续关注现场 <i>→</i></small></RouterLink>
          <RouterLink class="profile-stat card-surface" to="/community"><span class="stat-icon">✎</span><span class="stat-label">社区动态</span><strong>{{ profile?.postCount ?? 0 }}</strong><small>分享你的故事 <i>→</i></small></RouterLink>
          <RouterLink class="profile-stat card-surface" to="/orders"><span class="stat-icon">◈</span><span class="stat-label">门票数量</span><strong>{{ ticketCount }}</strong><small>查看我的票夹 <i>→</i></small></RouterLink>
        </section>

        <section class="profile-section card-surface">
          <div class="profile-section-head"><div><span class="eyebrow">FOLLOWED SHOWS</span><h2>关注的演出</h2><p>开售与场次更新，一眼就能看到。</p></div><RouterLink class="text-link" to="/">继续发现 →</RouterLink></div>
          <div v-if="followedEvents.length" class="followed-event-grid">
            <RouterLink v-for="(event, index) in followedEvents" :key="event.id" class="followed-event-card" :to="'/events/' + event.id">
              <div class="followed-event-art" :class="'poster-tone-' + (index % 4)"><span>LIVE · {{ event.category }}</span><b>✳</b><strong>{{ event.title }}</strong></div>
              <div class="followed-event-info"><span>{{ event.city }} · {{ dateText(event.firstSessionTime) }}</span><b>¥{{ money(event.startingPriceCents) }} 起 <i>↗</i></b></div>
            </RouterLink>
          </div>
          <div v-else class="profile-empty-inline"><span class="inline-empty-icon">♡</span><div><b>还没有关注演出</b><small>收藏感兴趣的演出，开售信息会在这里集中显示。</small></div><RouterLink class="button button-outline" to="/">去发现</RouterLink></div>
        </section>

        <section class="profile-section card-surface profile-recent">
          <div class="profile-section-head"><div><span class="eyebrow">RECENT ORDERS</span><h2>最近订单</h2><p>最近的购票记录和支付状态。</p></div><RouterLink class="text-link" to="/orders">全部订单 →</RouterLink></div>
          <div v-if="orders.length" class="recent-order-list">
            <RouterLink v-for="order in orders.slice(0, 4)" :key="order.orderNo || order.id" :to="'/orders/' + encodeURIComponent(order.orderNo || order.id)">
              <span class="recent-order-symbol">✳</span><span class="recent-order-copy"><b>{{ order.eventTitle }}</b><small>{{ dateText(order.sessionLabel) }} · {{ order.quantity }} 张</small></span><span class="recent-order-status">{{ statusLabel(order.status) }}</span><strong>¥{{ (Number(order.totalAmountCents || 0) / 100).toFixed(2) }}</strong><i>→</i>
            </RouterLink>
          </div>
          <div v-else class="profile-empty-inline"><span class="inline-empty-icon">▤</span><div><b>还没有订单</b><small>选好场次和持票人后，订单会出现在这里。</small></div><RouterLink class="button button-dark" to="/">发现演出</RouterLink></div>
        </section>
      </div>
    </div>

    <Transition name="fade">
      <div v-if="profileEditorOpen" class="modal-backdrop" @click.self="closeProfileEditor">
        <section class="login-modal profile-edit-modal" role="dialog" aria-modal="true" aria-labelledby="profileEditorTitle">
          <button type="button" class="modal-close" aria-label="关闭" :disabled="saving || uploadingAvatar" @click="closeProfileEditor">×</button>
          <span class="eyebrow">YOUR PROFILE</span>
          <h2 id="profileEditorTitle">修改个人信息</h2>
          <p>头像和昵称一起保存，点击保存后才会更新你的账号资料。</p>
          <form @submit.prevent="saveProfile">
            <label>头像</label>
            <div class="profile-editor-avatar-row">
              <div class="profile-editor-avatar"><img v-if="draftAvatarUrl" :src="draftAvatarUrl" alt="头像预览"><span v-else>{{ (draftNickname || '我').slice(0, 1) }}</span></div>
              <div class="profile-editor-avatar-actions">
                <button type="button" class="button button-outline" :disabled="uploadingAvatar || saving" @click="chooseAvatar">{{ uploadingAvatar ? '上传中…' : '上传头像' }}</button>
                <small>支持 JPG、PNG，单张不超过 5MB</small>
              </div>
              <input ref="avatarInput" class="visually-hidden" type="file" accept="image/jpeg,image/png" @change="uploadAvatar">
            </div>
            <label for="profileNickname">昵称</label>
            <input id="profileNickname" v-model="draftNickname" maxlength="32" placeholder="请输入昵称">
            <small class="profile-editor-note">手机号 {{ store.user.phone }} 用于登录，暂不支持修改。</small>
            <p v-if="editorError" class="form-error" role="alert">{{ editorError }}</p>
            <div class="profile-editor-actions">
              <button type="button" class="button button-outline" :disabled="saving || uploadingAvatar" @click="closeProfileEditor">取消</button>
              <button type="submit" class="button button-dark" :disabled="saving || uploadingAvatar">{{ saving ? '保存中…' : '保存修改' }}</button>
            </div>
          </form>
        </section>
      </div>
    </Transition>
  </section>
</template>
