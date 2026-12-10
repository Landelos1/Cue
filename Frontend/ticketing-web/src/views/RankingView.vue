<script setup>
import { ref, watch } from 'vue'
import { api } from '../api'
import { useAppStore } from '../stores/app'

const store = useAppStore()
const events = ref([])
const loading = ref(true)
const error = ref('')
const period = ref('week')
const periods = { day: '今日', week: '近 7 天', month: '近一个月' }
let loadVersion = 0
watch([() => store.city, period], load, { immediate: true })
async function load() {
  const version = ++loadVersion
  loading.value = true
  error.value = ''
  try {
    const rows = await api.hotEvents({ city: store.city, period: period.value })
    if (version === loadVersion) events.value = rows
    store.syncSource()
  }
  catch (cause) { if (version === loadVersion) error.value = cause.message || '榜单暂不可用' }
  finally { if (version === loadVersion) loading.value = false }
}
</script>

<template>
  <section class="page-wrap ranking-page">
    <header class="page-heading"><div><span class="eyebrow">TRENDING NOW</span><h1>热度榜 <span class="heading-star">✳</span></h1><p>按所选时间内仍在关注的用户数排序，看看大家正在期待什么。</p></div><span class="pill"><i class="pulse-dot"></i> {{ store.city }} · {{ periods[period] }}</span></header>
    <div class="filters-line"><div class="category-list"><button v-for="(label, value) in periods" :key="value" :class="{ selected: period === value }" @click="period = value">{{ label }}</button></div><button class="text-link" @click="load">刷新榜单 ↻</button></div>
    <div v-if="loading" class="loading-state"><strong>正在整理大家的期待…</strong></div>
    <div v-else-if="error" class="error-state"><strong>榜单暂时加载失败</strong><p>{{ error }}</p><button class="button button-dark" @click="load">重试</button></div>
    <div v-else-if="events.length" class="ranking-grid">
      <RouterLink v-for="(event, index) in events" :key="event.id" :to="'/events/' + event.id" class="ranking-row">
        <span class="rank-big">{{ String(index + 1).padStart(2, '0') }}</span><span class="rank-art" :class="'poster-tone-' + (index % 4)">✳</span><span class="ranking-main"><strong>{{ event.title }}</strong><small>{{ event.city }} · {{ event.category }} · ¥{{ (event.startingPriceCents / 100).toFixed(0) }} 起</small></span><span class="ranking-score">{{ Math.round(event.heatScore || 0) }}°</span><span class="rank-arrow">↗</span>
      </RouterLink>
    </div>
    <div v-else class="empty-state"><strong>当前城市暂无可展示的演出</strong><p>试试切换城市，关注你期待的现场。</p></div>
  </section>
</template>
