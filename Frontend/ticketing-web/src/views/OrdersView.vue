<script setup>
import { computed, onMounted, ref } from 'vue'
import { api } from '../api'
import { useAppStore } from '../stores/app'

const store = useAppStore()
const orders = ref([])
const loading = ref(true)
const error = ref('')
const filter = ref('全部')
// 按订单记录正在执行的操作，同时禁用该订单的支付和取消按钮。
const pendingActions = ref({})
const filtered = computed(() => orders.value.filter((order) => filter.value === '全部' || statusLabel(order.status) === filter.value))
const pendingCount = computed(() => orders.value.filter((order) => ['PENDING_PAYMENT', 0].includes(order.status)).length)
const paidCount = computed(() => orders.value.filter((order) => ['PAID', 'CHECKED_IN', 1].includes(order.status)).length)
const filters = ['全部', '待支付', '已支付', '已取消', '已超时']
onMounted(load)
async function load() {
  if (!store.user) { loading.value = false; return }
  try { orders.value = await api.getOrders(); store.syncSource() }
  catch (cause) { error.value = cause.message || '订单加载失败' }
  finally { loading.value = false }
}
function statusLabel(status) {
  const labels = { PENDING_PAYMENT: '待支付', PAID: '已支付', CANCELLED: '已取消', EXPIRED: '已超时', CHECKED_IN: '已核验', 0: '待支付', 1: '已支付', 2: '已取消', 3: '已超时' }
  return labels[status] || String(status || '处理中')
}
function money(cents) { return (Number(cents || 0) / 100).toFixed(2) }
function dateText(value) {
  if (!value) return '—'
  const date = new Date(value)
  return Number.isNaN(date.getTime()) ? value : new Intl.DateTimeFormat('zh-CN', { dateStyle: 'medium', timeStyle: 'short' }).format(date)
}
async function act(order, action) {
  const orderNo = order.orderNo || order.id
  if (pendingActions.value[orderNo]) return
  pendingActions.value[orderNo] = action
  try {
    if (action === 'pay') await api.payOrder(orderNo)
    else await api.cancelOrder(orderNo)
    store.notify(action === 'pay' ? '支付成功' : '订单已取消')
    await load()
  } catch (cause) { store.notify(cause.message || '操作失败') }
  finally { delete pendingActions.value[orderNo] }
}
</script>

<template>
  <section class="page-wrap orders-page">
    <header class="page-heading"><div><span class="eyebrow">YOUR LIVE MOMENTS</span><h1>我的票夹 <span class="heading-star">✳</span></h1><p>管理你的演出订单，随时查看场次和持票信息。</p></div><RouterLink v-if="store.user" class="button button-outline" to="/">发现演出 ↗</RouterLink></header>
    <div v-if="!store.user" class="empty-state"><strong>登录后查看你的票夹</strong><p>登录后可以管理订单、查看持票人信息和支付状态。</p><button class="button button-dark" @click="store.loginDialog = true">登录 / 注册</button></div>
    <template v-else>
      <div class="order-overview" aria-label="订单概览">
        <article><span>全部订单</span><strong>{{ orders.length }}</strong></article>
        <article><span>待支付</span><strong>{{ pendingCount }}</strong></article>
        <article><span>已完成</span><strong>{{ paidCount }}</strong></article>
      </div>
      <div class="filter-bar"><button v-for="item in filters" :key="item" :class="{ active: filter === item }" @click="filter = item">{{ item }}</button></div>
      <div v-if="loading" class="loading-state"><strong>正在加载你的订单…</strong></div>
      <div v-else-if="error" class="error-state"><strong>订单暂时无法加载</strong><p>{{ error }}</p><button class="button button-dark" @click="load">重试</button></div>
      <div v-else-if="filtered.length" class="order-list">
        <article v-for="order in filtered" :key="order.orderNo || order.id" class="order-card">
          <div class="order-card-top"><span class="order-reference"><span class="order-reference-mark">票</span>订单号 <b>{{ order.orderNo || order.id }}</b></span><span class="order-status" :class="'status-' + statusLabel(order.status)">{{ statusLabel(order.status) }}</span></div>
          <RouterLink class="order-main" :to="'/orders/' + encodeURIComponent(order.orderNo || order.id)"><div class="order-thumbnail"><span>LIVE<br>PASS</span><i>✳</i></div><div class="order-info"><h2>{{ order.eventTitle || '演出门票' }}</h2><p>{{ order.venueName || '演出场馆' }}<span>·</span>{{ dateText(order.sessionLabel) }}</p><small>共 {{ order.quantity || 0 }} 张 · 进入查看持票人信息</small></div><div class="order-price"><small>订单金额</small><strong>¥{{ money(order.totalAmountCents) }}</strong></div><span class="order-arrow">↗</span></RouterLink>
          <div class="order-actions">
            <RouterLink class="text-link" :to="'/orders/' + encodeURIComponent(order.orderNo || order.id)">查看订单详情 <span>→</span></RouterLink>
            <button
              v-if="order.buyer && (order.status === 'PENDING_PAYMENT' || order.status === 0)"
              class="button button-dark small-action"
              :disabled="Boolean(pendingActions[order.orderNo || order.id])"
              :aria-busy="pendingActions[order.orderNo || order.id] === 'pay'"
              @click="act(order, 'pay')"
            >{{ pendingActions[order.orderNo || order.id] === 'pay' ? '支付中…' : '立即支付' }}</button>
            <button
              v-if="order.buyer && (order.status === 'PENDING_PAYMENT' || order.status === 0)"
              class="button button-outline small-action"
              :disabled="Boolean(pendingActions[order.orderNo || order.id])"
              :aria-busy="pendingActions[order.orderNo || order.id] === 'cancel'"
              @click="act(order, 'cancel')"
            >{{ pendingActions[order.orderNo || order.id] === 'cancel' ? '取消中…' : '取消订单' }}</button>
          </div>
        </article>
      </div>
      <div v-else class="empty-state"><strong>{{ orders.length ? '没有符合筛选条件的订单' : '票夹还空着' }}</strong><p>去发现下一场值得期待的现场吧。</p><RouterLink class="button button-dark" to="/">发现演出 ↗</RouterLink></div>
    </template>
  </section>
</template>
