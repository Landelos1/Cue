<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { api } from '../api'
import { useAppStore } from '../stores/app'
import { getOrderAttempt, finishOrderAttempt } from '../utils/orderAttempt'

const route = useRoute()
const router = useRouter()
const store = useAppStore()
const event = ref(null)
const sessions = ref([])
const holders = ref(store.user ? [toHolder(store.user)] : [])
const phoneQuery = ref('')
const candidate = ref(null)
const searching = ref(false)
const loading = ref(true)
const submitting = ref(false)
const error = ref('')
const session = computed(() => sessions.value.find((item) => String(item.id) === String(route.query.sessionId)) || sessions.value[0] || null)
const totalCents = computed(() => session.value ? session.value.ticketPriceCents * holders.value.length : 0)
const canAdd = computed(() => holders.value.length < Math.min(3, session.value?.purchaseLimit || 3))
const candidateSelected = computed(() => candidate.value
  && holders.value.some((holder) => holder.userId === candidate.value.userId))
onMounted(load)
async function load() {
  if (!store.user) { store.loginDialog = true; loading.value = false; return }
  try {
    const eventId = String(route.query.eventId || '')
    if (!eventId) throw new Error('请先选择演出和场次')
    const values = await Promise.all([api.getEvent(eventId), api.getSessions(eventId)])
    event.value = values[0]
    sessions.value = values[1]
  } catch (cause) { error.value = cause.message || '订单信息加载失败' }
  finally { loading.value = false }
}
function toHolder(user) {
  const phone = user.phone || ''
  return {
    userId: String(user.userId ?? user.id),
    nickName: user.nickName || user.nickname || '现场观众',
    icon: user.icon || '',
    maskedPhone: user.maskedPhone || (/^1[3-9]\d{9}$/.test(phone) ? phone.slice(0, 3) + '****' + phone.slice(7) : ''),
  }
}
async function searchHolder() {
  const phone = phoneQuery.value.trim()
  if (!/^1[3-9]\d{9}$/.test(phone)) { error.value = '请输入完整的 11 位手机号'; return }
  searching.value = true
  candidate.value = null
  error.value = ''
  try { candidate.value = await api.lookupTicketHolder(phone) }
  catch (cause) { error.value = cause.message || '没有找到该手机号对应的用户' }
  finally { searching.value = false }
}
function addCandidate() {
  if (!candidate.value || candidateSelected.value) return
  if (!canAdd.value) { error.value = '已达到本场次限购数量'; return }
  holders.value.push(candidate.value)
  candidate.value = null
  phoneQuery.value = ''
  error.value = ''
}
function removeHolder(index) { holders.value.splice(index, 1) }
async function submit() {
  if (submitting.value) return
  error.value = ''
  const ids = holders.value.map((holder) => holder.userId)
  if (!session.value) { error.value = '请先选择一个场次'; return }
  if (!ids.length) { error.value = '请至少选择一位持票人'; return }
  if (ids.some((id) => !/^\d+$/.test(id) || BigInt(id) <= 0n || BigInt(id) > 9223372036854775807n)) { error.value = '持票人信息无效，请重新查找'; return }
  const normalizedIds = ids.map((id) => BigInt(id).toString())
  if (new Set(normalizedIds).size !== ids.length) { error.value = '同一用户不能重复添加'; return }
  if (ids.length > (session.value.purchaseLimit || 3)) { error.value = '超过该场次限购数量'; return }
  submitting.value = true
  try {
    // 相同买家、场次、持票人的失败重试和页面刷新复用请求标识。
    const attempt = getOrderAttempt(store.user.id, session.value.id, normalizedIds)
    const result = await api.createOrder({
      sessionId: session.value.id,
      holderUserIds: normalizedIds,
      idempotencyKey: attempt.idempotencyKey,
    })
    // 真实接口返回订单号字符串；演示模式返回订单对象
    const orderNo = typeof result === 'string'
      ? result
      : (result?.orderNo || result?.id)
    if (!orderNo) throw new Error('请求已受理，但没有收到订单号，请使用原请求重试')
    finishOrderAttempt(attempt)
    store.syncSource()
    store.notify('购票请求已受理，正在创建订单')
    await router.push('/orders/' + encodeURIComponent(orderNo))
  } catch (cause) { error.value = cause.message || '下单失败，请重试' }
  finally { submitting.value = false }
}
function money(cents) { return (Number(cents || 0) / 100).toFixed(2) }
function dateText(value) { const date = new Date(value); return Number.isNaN(date.getTime()) ? value : new Intl.DateTimeFormat('zh-CN', { dateStyle: 'full', timeStyle: 'short' }).format(date) }
</script>

<template>
  <section class="page-wrap checkout-page">
    <RouterLink class="back-link" :to="event ? '/events/' + event.id : '/'">← 返回演出详情</RouterLink>
    <header class="page-heading"><div><span class="eyebrow">SECURE YOUR LIVE MOMENT</span><h1>确认购票</h1><p>核对场次信息，按手机号查找并选择每张票的持票人。</p></div><span class="checkout-step">01 / 02</span></header>
    <div v-if="loading" class="loading-state"><strong>正在读取场次信息…</strong></div>
    <div v-else-if="!store.user" class="empty-state"><strong>登录后继续购票</strong><p>请先登录，再填写持票人信息。</p><button class="button button-dark" @click="store.loginDialog = true">登录 / 注册</button></div>
    <div v-else-if="event && session" class="checkout-layout">
      <form class="checkout-form card-surface" @submit.prevent="submit">
        <div class="checkout-event-summary"><div class="summary-poster">✳</div><div><span class="eyebrow">{{ event.category }} · {{ event.city }}</span><h2>{{ event.title }}</h2><p>{{ session.venueName || event.venue }}</p><p>{{ dateText(session.startTime) }}</p></div></div>
        <div class="form-section-title"><span>02</span><div><strong>持票人信息</strong><small>每张门票绑定一位已注册用户</small></div></div>
        <div class="holder-lookup">
          <label class="holder-lookup-label" for="holderPhone">查找持票人</label>
          <div class="holder-lookup-input"><input id="holderPhone" v-model.trim="phoneQuery" inputmode="numeric" autocomplete="off" maxlength="11" placeholder="输入对方注册手机号" @keyup.enter.prevent="searchHolder"><button type="button" class="button button-outline" :disabled="searching" @click="searchHolder">{{ searching ? '查找中…' : '查找用户' }}</button></div>
          <small class="holder-lookup-hint">输入完整手机号精确查找，页面只显示脱敏号码。</small>
          <div v-if="candidate" class="holder-candidate"><span class="holder-avatar"><img v-if="candidate.icon" :src="candidate.icon" alt=""><span v-else>{{ candidate.nickName.slice(0, 1) }}</span></span><span class="holder-candidate-info"><b>{{ candidate.nickName }}</b><small>{{ candidate.maskedPhone }}</small></span><button type="button" class="button button-dark" :disabled="candidateSelected || !canAdd" @click="addCandidate">{{ candidateSelected ? '已添加' : canAdd ? '添加为持票人' : '已达限购' }}</button></div>
        </div>
        <div class="holder-list">
          <div v-for="(holder, index) in holders" :key="holder.userId" class="holder-card"><span class="holder-index">0{{ index + 1 }}</span><span class="holder-avatar"><img v-if="holder.icon" :src="holder.icon" alt=""><span v-else>{{ holder.nickName.slice(0, 1) }}</span></span><span class="holder-card-info"><b>{{ holder.nickName }} <i v-if="holder.userId === String(store.user.id)">本人</i></b><small>{{ holder.maskedPhone }}</small></span><button type="button" class="remove-holder" aria-label="移除持票人" @click="removeHolder(index)">×</button></div>
          <div v-if="!holders.length" class="holder-empty">还没有选择持票人，请通过手机号查找并添加。</div>
        </div>
        <p class="holder-limit-note">已选 {{ holders.length }} / {{ Math.min(3, session.purchaseLimit || 3) }} 位持票人{{ !canAdd ? ' · 已达到限购数量' : '' }}</p>
        <p class="rule-note">下单人：{{ store.user.nickName }}。下单人同场次累计限购 {{ session.purchaseLimit || 3 }} 张；同一持票人同场次只能持有一张有效票。</p>
        <p v-if="error" class="form-error" role="alert">{{ error }}</p>
        <button class="button button-dark checkout-submit" type="submit" :disabled="submitting || !holders.length || session.availableStock < holders.length">{{ submitting ? '正在提交…' : '确认并创建待支付订单' }} <span>↗</span></button>
      </form>
      <aside class="checkout-summary card-surface"><span class="eyebrow">ORDER SUMMARY</span><h2>订单摘要</h2><div class="summary-row"><span>场次</span><b>{{ dateText(session.startTime) }}</b></div><div class="summary-row"><span>单价</span><b>¥{{ money(session.ticketPriceCents) }}</b></div><div class="summary-row"><span>数量</span><b>{{ holders.length }} 张</b></div><div class="summary-row"><span>余票</span><b>{{ session.availableStock }} 张</b></div><div class="summary-total"><span>应付金额</span><strong>¥{{ money(totalCents) }}</strong></div><p>创建订单后请在支付截止时间前完成支付。库存和购票资格以服务端确认为准。</p></aside>
    </div>
    <div v-else-if="error" class="error-state"><strong>无法进入确认页</strong><p>{{ error }}</p><RouterLink class="button button-dark" to="/">返回发现</RouterLink></div>
  </section>
</template>
