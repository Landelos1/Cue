<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { api } from '../api'
import { useAppStore } from '../stores/app'

const route = useRoute()
const router = useRouter()
const store = useAppStore()
const event = ref(null)
const sessions = ref([])
const selectedId = ref(String(route.query.sessionId || ''))
const loading = ref(true)
const error = ref('')
const savingFollow = ref(false)
const followed = ref(false)
const checkoutAfterLogin = ref(false)
const selected = computed(() => sessions.value.find((session) => String(session.id) === selectedId.value) || sessions.value[0] || null)
const price = computed(() => selected.value ? (Number(selected.value.ticketPriceCents) / 100).toFixed(0) : '—')
const stockText = computed(() => selected.value ? Number(selected.value.availableStock).toLocaleString('zh-CN') : '—')

onMounted(load)
watch(() => store.user?.id, async (userId) => {
  // 登录、退出或切换账号时，单独刷新个人关注状态，不重载演出与场次
  if (!userId) followed.value = false
  else if (event.value) {
    try {
      const status = await api.getEventFollow(event.value.id)
      if (store.user?.id === userId) followed.value = status
    } catch (cause) { store.notify(cause.message || '关注状态加载失败') }
  }
  if (userId && checkoutAfterLogin.value) { checkoutAfterLogin.value = false; checkout() }
})
async function load() {
  loading.value = true
  error.value = ''
  try {
    const [eventData, sessionData] = await Promise.all([api.getEvent(route.params.id), api.getSessions(route.params.id)])
    event.value = eventData
    sessions.value = sessionData
    if (!selectedId.value && sessionData.length) selectedId.value = String(sessionData[0].id)
    followed.value = Boolean(eventData.followedByMe)
    store.syncSource()
  } catch (cause) {
    error.value = cause.message || '演出详情暂时不可用'
  } finally { loading.value = false }
}
async function toggleFollow() {
  if (!store.user) { store.loginDialog = true; return }
  savingFollow.value = true
  try {
    await api.followEvent(event.value.id, !followed.value)
    followed.value = !followed.value
    store.notify(followed.value ? '已关注这场演出' : '已取消关注')
    store.syncSource()
  } catch (cause) { store.notify(cause.message || '操作失败') }
  finally { savingFollow.value = false }
}
function checkout() {
  if (!selected.value) return
  if (!store.user) { checkoutAfterLogin.value = true; store.loginDialog = true; return }
  router.push({ name: 'checkout', query: { eventId: event.value.id, sessionId: selected.value.id } })
}
function formatDate(value) {
  if (!value) return '时间待公布'
  const date = new Date(value)
  return Number.isNaN(date.getTime()) ? value : new Intl.DateTimeFormat('zh-CN', { year: 'numeric', month: 'long', day: 'numeric', weekday: 'long', hour: '2-digit', minute: '2-digit' }).format(date)
}
</script>

<template>
  <div class="page-wrap detail-page">
    <RouterLink class="back-link" to="/">← 返回发现</RouterLink>
    <div v-if="loading" class="detail-skeleton"><div class="skeleton"></div><div class="skeleton"></div></div>
    <div v-else-if="error" class="error-state"><strong>暂时无法打开演出详情</strong><p>{{ error }}</p><button class="button button-dark" @click="load">重试</button></div>
    <template v-else-if="event">
      <section class="detail-hero">
        <div class="detail-poster poster-tone-0"><img v-if="event.coverUrl" :src="event.coverUrl" :alt="event.title"><span class="poster-orbit"></span><span class="poster-star">✳</span><span class="detail-poster-title">{{ event.title }}</span><span class="detail-poster-sub">LIVE IN {{ event.city }}</span></div>
        <div class="detail-copy">
          <span class="eyebrow">{{ event.category }} · {{ event.city }}</span>
          <h1>{{ event.title }}</h1>
          <p class="detail-subtitle">{{ event.subtitle }}</p>
          <p class="detail-description">{{ event.description || '演出详情即将更新，先收藏起来，关注开售动态。' }}</p>
          <div class="detail-facts">
            <div><small>演出时间</small><strong>{{ selected ? formatDate(selected.startTime) : '场次待公布' }}</strong></div>
            <div><small>演出场馆</small><strong>{{ selected?.venueName || event.venue || '场馆待公布' }}</strong></div>
            <div><small>票价</small><strong>¥{{ price }} <small>起</small></strong></div>
            <div><small>可售余量</small><strong>{{ stockText }} 张</strong></div>
          </div>
          <div class="detail-actions"><button class="button button-dark" :disabled="!selected || selected.availableStock <= 0" @click="checkout">选择场次并购票 <span>↗</span></button><button class="button button-outline" :disabled="savingFollow" @click="toggleFollow">{{ followed ? '♥ 已关注' : '♡ 关注演出' }}</button></div>
        </div>
      </section>
      <section class="session-section">
        <div class="section-head compact-head"><div><span class="eyebrow">CHOOSE YOUR SESSION</span><h2>选择场次</h2><p>一个演出可以有多个场次；场次库存独立计算。</p></div><span class="pill">每位买家最多 {{ selected?.purchaseLimit || 3 }} 张</span></div>
        <div v-if="sessions.length" class="session-grid">
          <button v-for="session in sessions" :key="session.id" class="session-card" :class="{ chosen: String(selectedId) === String(session.id) }" @click="selectedId = String(session.id)">
            <span class="session-choice">{{ String(selectedId) === String(session.id) ? '✓' : '' }}</span>
            <span class="session-date">{{ formatDate(session.startTime) }}</span>
            <span class="session-venue">{{ session.venueName || event.venue }} · {{ session.city || event.city }}</span>
            <span class="session-bottom"><strong>¥{{ (session.ticketPriceCents / 100).toFixed(0) }}</strong><small>余 {{ session.availableStock }} 张</small></span>
          </button>
        </div>
        <div v-else class="empty-state"><strong>场次还未公布</strong><p>关注演出后，可以回来查看开售安排。</p></div>
      </section>
      <section class="detail-notice"><span>✳</span><div><strong>购票规则</strong><p>需要登录购票；每位买家同一场次累计限购 3 张。每张票需绑定一位已注册的持票人。</p></div></section>
    </template>
  </div>
</template>
