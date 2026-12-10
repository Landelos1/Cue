<script setup>
defineProps({ event: { type: Object, required: true }, rank: { type: Number, default: 0 } })
function money(cents) { return (Number(cents || 0) / 100).toFixed(0) }
function dateText(value) {
  if (!value) return '场次待公布'
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return value
  return new Intl.DateTimeFormat('zh-CN', { month: '2-digit', day: '2-digit', weekday: 'short' }).format(date)
}
</script>

<template>
  <RouterLink class="event-card" :to="'/events/' + event.id">
    <div class="event-poster" :class="'poster-tone-' + (rank % 4)">
      <img v-if="event.coverUrl" :src="event.coverUrl" :alt="event.title" loading="lazy">
      <span class="poster-orbit"></span><span class="poster-star">✳</span>
      <span class="poster-code">{{ event.category }} · LIVE</span>
      <span class="poster-word">{{ event.title }}</span>
      <span class="poster-meta">{{ event.city }} / {{ dateText(event.firstSessionTime) }}</span>
    </div>
    <div class="event-card-body">
      <div class="event-card-title"><h3>{{ event.title }}</h3><strong>¥{{ money(event.startingPriceCents) }}<small> 起</small></strong></div>
      <p>{{ event.subtitle || event.venue || event.city }}</p>
      <div class="event-card-foot"><span>{{ event.city }} · {{ dateText(event.firstSessionTime) }}</span><span class="event-hot">热度 {{ Math.round(event.heatScore || 0) }}°</span></div>
    </div>
  </RouterLink>
</template>