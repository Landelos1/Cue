<script setup>
import { computed, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { useAppStore } from '../stores/app'
import { api } from '../api'
import EventCard from '../components/EventCard.vue'

const store = useAppStore()
const router = useRouter()
const categories = ['全部', '演唱会', '音乐节', '戏剧', '展览', 'Livehouse']
const category = ref('全部')
const sort = ref('near')
const query = ref('')
const hotEvents = ref([])
let timer
const visibleEvents = computed(() => {
  const list = [...store.events]
  if (sort.value === 'hot') return list.sort((a, b) => Number(b.heatScore || 0) - Number(a.heatScore || 0))
  return list.sort((a, b) => String(a.firstSessionTime || '').localeCompare(String(b.firstSessionTime || '')))
})
watch([category, sort, query], () => {
  clearTimeout(timer)
  timer = setTimeout(() => store.refreshEvents({ category: category.value, sort: sort.value, query: query.value }), query.value ? 250 : 0)
})
let rankVersion = 0
watch(() => store.city, async () => {
  const version = ++rankVersion
  hotEvents.value = []
  try {
    const rows = await api.hotEvents({ city: store.city })
    if (version === rankVersion) hotEvents.value = rows
  } catch {}
}, { immediate: true })
watch(() => store.city, () => store.refreshEvents({ category: category.value, sort: sort.value, query: query.value }))
function searchFromHero() { document.querySelector('#event-list')?.scrollIntoView({ behavior: 'smooth' }) }
</script>

<template>
  <div>
    <section class="home-hero">
      <div class="hero-copy">
        <span class="eyebrow"><i class="pulse-dot"></i> LIVE & EVENT DISCOVERY</span>
        <h1>下一场热爱，<br><em>现在开场。</em></h1>
        <p>发现正在发生的演出、音乐节与现场活动。<br>把好心情，提前放进日程。</p>
        <div class="hero-buttons"><button class="button button-lime" @click="searchFromHero">去发现演出 <span>↗</span></button><RouterLink class="hero-text-link" to="/ranking">看看大家都在期待什么 →</RouterLink></div>
        <div class="hero-stats"><span>当前城市 <b>{{ store.city }}</b></span><i></i><span>精选现场 <b>{{ store.events.length }}</b> 场</span></div>
      </div>
      <div class="hero-art">
        <div class="hero-rings"></div><div class="hero-sun"></div>
        <div class="hero-flyer">
          <div class="flyer-top"><span>本周现场 · 2027</span><span>01 / 02</span></div>
          <div class="flyer-art"><span>FUTURE</span><b>NOISE</b><i>✳</i></div>
          <div class="flyer-bottom"><span>杭州 · 冬日现场</span><strong>LIVE<br>SHOW</strong></div>
        </div>
        <span class="hero-side-note">MAKE<br>IT LIVE</span>
        <span class="hero-floating">✳ <b>给热爱一个现场</b></span>
      </div>
    </section>

    <section id="event-list" class="page-wrap discover-block">
      <div class="section-head">
        <div><span class="eyebrow">FIND YOUR NEXT SHOW</span><h2>发现现场 <span>✳</span></h2><p>为 {{ store.city }} 找一点值得期待的事。</p></div>
        <label class="search-input"><span>⌕</span><input v-model="query" type="search" placeholder="搜演出、艺人或场馆" aria-label="搜索演出"></label>
      </div>
      <div class="filters-line">
        <div class="category-list"><button v-for="item in categories" :key="item" :class="{ selected: category === item }" @click="category = item">{{ item }}</button></div>
        <div class="sort-list"><button :class="{ selected: sort === 'near' }" @click="sort = 'near'">⌖ 附近</button><button :class="{ selected: sort === 'hot' }" @click="sort = 'hot'">↗ 热门</button></div>
      </div>

      <div v-if="store.loading" class="event-grid"><div v-for="n in 3" :key="n" class="event-skeleton"><div class="skeleton"></div><div class="skeleton line"></div><div class="skeleton short"></div></div></div>
      <div v-else-if="store.error" class="error-state"><strong>演出暂时加载失败</strong><p>{{ store.error }}</p><button class="button button-dark" @click="store.refreshEvents({ category, sort, query })">重试</button></div>
      <div v-else-if="visibleEvents.length" class="event-grid"><EventCard v-for="(item, index) in visibleEvents" :key="item.id" :event="item" :rank="index" /></div>
      <div v-else class="empty-state"><strong>暂时没有找到合适的现场</strong><p>试试切换城市、类型或关键词。</p><button class="button button-dark" @click="category = '全部'; query = ''">重置筛选</button></div>
    </section>

    <section class="page-wrap home-rank">
      <div class="home-rank-copy"><span class="eyebrow">THE CROWD PICKS</span><h2>近 7 天热度榜</h2><p>根据近 7 天仍有效的演出关注数排序。</p><RouterLink class="text-link" to="/ranking">查看完整榜单 →</RouterLink></div>
      <div v-if="hotEvents.length" class="home-rank-items">
        <RouterLink v-for="(item, index) in hotEvents.slice(0, 3)" :key="item.id" :to="'/events/' + item.id" class="home-rank-item">
          <span class="rank-number">0{{ index + 1 }}</span><span class="rank-title">{{ item.title }}</span><span class="rank-score">{{ Math.round(item.heatScore || 0) }}°</span>
        </RouterLink>
      </div>
      <div v-else class="home-rank-note">暂无榜单数据，可以前往热度榜查看或切换城市。</div>
    </section>
  </div>
</template>
