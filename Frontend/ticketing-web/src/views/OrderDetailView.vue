<script setup>
import { onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { api } from '../api'
import { useAppStore } from '../stores/app'

const route = useRoute()
const store = useAppStore()
const order = ref(null)
const loading = ref(true)
const error = ref('')
const canManageOrder = ref(false)
const refreshing = ref(false)
const polling = ref(false)
// 支付和取消共用操作状态，等待请求及详情刷新完成后恢复按钮。
const pendingAction = ref('')
let pollTimer = null
let pollAttempts = 0
const maxPollAttempts = 10
onMounted(load)
onBeforeUnmount(() => clearTimeout(pollTimer))
async function load(auto = false) {
  if (refreshing.value) return
  if (!auto) pollAttempts = 0
  refreshing.value = true
  error.value = ''
  loading.value = true
  try {
    order.value = await api.getOrder(route.params.id)
    pollAttempts = 0
    polling.value = false
    clearTimeout(pollTimer)
    canManageOrder.value = Boolean(order.value?.buyer)
  } catch (cause) {
    if (cause.status === 404 && pollAttempts < maxPollAttempts) {
      pollAttempts += 1
      polling.value = true
      error.value = '订单正在异步创建，页面会自动重试…'
      clearTimeout(pollTimer)
      pollTimer = setTimeout(() => load(true), 1000)
    } else {
      polling.value = false
      error.value = cause.status === 404
        ? '暂未查到订单，请稍后点击重新查询。'
        : (cause.message || '订单详情加载失败')
    }
  }
  finally {
    // 订单还在 Kafka 消费落库时保持加载态，避免把短暂的 404 展示成最终失败。
    if (!polling.value) loading.value = false
    refreshing.value = false
  }
}
function money(cents) { return (Number(cents || 0) / 100).toFixed(2) }
function label(status) { return ({ PENDING_PAYMENT: '待支付', PAID: '已支付', VALID: '有效', CANCELLED: '已取消', EXPIRED: '已超时', CHECKED_IN: '已核验' })[status] || status || '处理中' }
function dateText(value) {
  if (!value) return '—'
  const date = new Date(value)
  return Number.isNaN(date.getTime()) ? value : new Intl.DateTimeFormat('zh-CN', { dateStyle: 'medium', timeStyle: 'short' }).format(date)
}
async function act(action) {
  if (pendingAction.value) return
  pendingAction.value = action
  try {
    const orderNo = order.value.orderNo || order.value.id
    if (action === 'pay') await api.payOrder(orderNo)
    else await api.cancelOrder(orderNo)
    store.notify(action === 'pay' ? '支付成功' : '订单已取消')
    await load()
  } catch (cause) { store.notify(cause.message || '操作失败') }
  finally { pendingAction.value = '' }
}
</script>

<template>
  <section class="page-wrap order-detail-page">
    <RouterLink class="back-link" to="/orders">← 返回我的票夹</RouterLink>
    <div v-if="loading" class="loading-state"><strong>{{ polling ? '订单正在异步创建…' : '正在读取订单…' }}</strong></div>
    <div v-else-if="error" class="error-state"><strong>暂时无法查询订单</strong><p>{{ error }}</p><button class="button button-dark" :disabled="refreshing" @click="load">重新查询</button> <RouterLink class="button button-outline" to="/orders">回到票夹</RouterLink></div>
    <template v-else-if="order">
      <header class="page-heading order-detail-heading">
        <div><span class="eyebrow">ORDER DETAIL</span><h1>订单详情</h1><p><span>订单编号</span><b>{{ order.orderNo || order.id }}</b></p></div>
        <span class="order-status" :class="'status-' + label(order.status)">{{ label(order.status) }}</span>
      </header>
      <div class="order-detail-grid">
        <main class="order-detail-main card-surface">
          <div class="detail-event-heading">
            <span class="detail-event-mark">✳</span>
            <div><span class="eyebrow">LIVE PASS</span><h2>{{ order.eventTitle || '演出门票' }}</h2><p>{{ order.venueName || '演出场馆' }}<span>·</span>{{ dateText(order.sessionLabel) }}</p></div>
          </div>
          <section class="ticket-section">
            <div class="ticket-section-heading"><div><span class="eyebrow">YOUR TICKETS</span><h3>持票人信息</h3></div><span>{{ order.quantity || order.tickets?.length || 0 }} 张门票</span></div>
            <div v-if="order.tickets?.length" class="ticket-list">
              <article v-for="(ticket, index) in order.tickets" :key="ticket.id || index" class="ticket-line">
                <div class="ticket-index">{{ String(index + 1).padStart(2, '0') }}</div>
                <div class="ticket-holder"><strong>{{ ticket.holderNickname || '现场观众' }}</strong><span>{{ ticket.maskedPhone || '手机号已隐藏' }}</span></div>
                <span class="ticket-state" :class="'ticket-state-' + label(ticket.status)">{{ label(ticket.status) }}</span>
              </article>
            </div>
            <div v-else class="ticket-empty">门票信息暂未生成，请稍后刷新订单。</div>
          </section>
          <div class="detail-note"><span>i</span><p>请核对场次与持票人信息。入场凭证以订单状态和服务端票夹展示为准。</p></div>
        </main>
        <aside class="order-summary card-surface">
          <div class="summary-heading"><div><span class="eyebrow">PAYMENT SUMMARY</span><h3>订单概览</h3></div><span class="summary-spark">✳</span></div>
          <div class="summary-row"><span>购票数量</span><b>{{ order.quantity }} 张</b></div>
          <div class="summary-row"><span>单张票价</span><b>¥{{ money(order.unitPriceCents) }}</b></div>
          <div class="summary-total"><span>订单金额</span><strong>¥{{ money(order.totalAmountCents) }}</strong></div>
          <div class="summary-meta"><span>下单时间</span><b>{{ dateText(order.createdAt) }}</b></div>
          <div class="summary-meta"><span>订单编号</span><b>{{ order.orderNo || order.id }}</b></div>
          <div v-if="canManageOrder && order.status === 'PENDING_PAYMENT'" class="detail-actions">
            <button class="button button-dark" :disabled="Boolean(pendingAction)" :aria-busy="pendingAction === 'pay'" @click="act('pay')">{{ pendingAction === 'pay' ? '支付中…' : '模拟支付' }}</button>
            <button class="button button-outline" :disabled="Boolean(pendingAction)" :aria-busy="pendingAction === 'cancel'" @click="act('cancel')">{{ pendingAction === 'cancel' ? '取消中…' : '取消订单' }}</button>
          </div>
          <div v-else class="summary-status" :class="'status-' + label(order.status)"><span>●</span>{{ label(order.status) }}</div>
          <p class="summary-hint">支付与取消状态会同步更新到订单和门票信息。</p>
        </aside>
      </div>
    </template>
  </section>
</template>
