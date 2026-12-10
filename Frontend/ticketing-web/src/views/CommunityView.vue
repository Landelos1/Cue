<script setup>
import { onMounted, ref, watch } from 'vue'
import { api } from '../api'
import { useAppStore } from '../stores/app'

const store = useAppStore()
const tab = ref('recommended')
const posts = ref([])
const loading = ref(true)
const error = ref('')
const content = ref('')
const eventId = ref('')
const mediaUrls = ref([])
const mediaInput = ref(null)
const uploadingMedia = ref(false)
const commentDrafts = ref({})
const commentPages = ref({})
const commentHasMore = ref({})
const commentsOpen = ref({})
const busyId = ref('')
const page = ref(1)
const cursor = ref({ max: null, offset: 0 })
const hasMore = ref(false)
const loadingMore = ref(false)
let loadVersion = 0
onMounted(load)
watch(tab, load)
watch(() => store.user?.id, load)
async function load() {
  const version = ++loadVersion
  loading.value = true
  error.value = ''
  page.value = 1
  cursor.value = { max: null, offset: 0 }
  posts.value = []
  hasMore.value = false
  commentPages.value = {}
  commentsOpen.value = {}
  if (tab.value === 'following' && !store.user) { loading.value = false; return }
  try { await fetchPage(false, version); store.syncSource() }
  catch (cause) { if (version === loadVersion) error.value = cause.message || '社区动态加载失败' }
  finally { if (version === loadVersion) loading.value = false }
}
async function fetchPage(append, version) {
  const following = tab.value === 'following'
  const result = following
    ? await api.getFollowingFeed(cursor.value.max, cursor.value.offset)
    : await api.getCommunityPosts(append ? page.value + 1 : 1)
  if (version !== loadVersion) return
  const rows = following ? result.list : result
  const seen = new Set(append ? posts.value.map((post) => String(post.id)) : [])
  posts.value = [...(append ? posts.value : []), ...rows.filter((post) => !seen.has(String(post.id)))]
  hasMore.value = following ? result.hasMore : rows.length === 10
  if (following) cursor.value = { max: result.minTime, offset: result.offset }
  else if (append) page.value++
}
async function loadMore() {
  if (loadingMore.value || !hasMore.value) return
  loadingMore.value = true
  try { await fetchPage(true, loadVersion) }
  catch (cause) { store.notify(cause.message || '加载失败，请重试') }
  finally { loadingMore.value = false }
}
async function loadComments(post, more = false) {
  busyId.value = 'comments-' + post.id
  try {
    const current = more ? (commentPages.value[post.id] || 1) + 1 : 1
    const rows = await api.getPostComments(post.id, current)
    post.comments = more ? [...(post.comments || []), ...rows] : rows
    commentPages.value[post.id] = current
    commentHasMore.value[post.id] = rows.length === 10
    commentsOpen.value[post.id] = true
  } catch (cause) { store.notify(cause.message || '评论加载失败') }
  finally { busyId.value = '' }
}
function author(post) { return post.author?.nickname || post.nickname || ('用户 ' + (post.author?.id || post.userId || '')) }
function authorId(post) { return post.author?.id || post.userId }
function comments(post) { return post.comments || [] }
async function publish() {
  if (!store.user) { store.loginDialog = true; return }
  const value = content.value.trim()
  if (!value) { error.value = '先写一点现场感受吧'; return }
  if (uploadingMedia.value) { store.notify('图片还在上传，请稍候'); return }
  busyId.value = 'publish'
  try {
    await api.createPost({ content: value, eventId: eventId.value ? Number(eventId.value) : null, mediaUrls: mediaUrls.value })
    content.value = ''
    eventId.value = ''
    mediaUrls.value = []
    store.notify('动态已发布')
    await load()
  } catch (cause) { error.value = cause.message || '发布失败' }
  finally { busyId.value = '' }
}
function chooseMedia() {
  if (!store.user) { store.loginDialog = true; return }
  mediaInput.value?.click()
}
async function uploadMedia(event) {
  const files = [...(event.target.files || [])]
  event.target.value = ''
  const remain = 9 - mediaUrls.value.length
  if (!remain) { store.notify('一条动态最多上传 9 张图片'); return }
  const selected = files.slice(0, remain)
  if (files.length > remain) store.notify('一条动态最多上传 9 张图片')
  const valid = selected.filter((file) => {
    if (!['image/jpeg', 'image/png'].includes(file.type)) {
      store.notify('仅支持 JPG、PNG 图片')
      return false
    }
    if (file.size > 5 * 1024 * 1024) {
      store.notify('单张图片不能超过 5MB')
      return false
    }
    return true
  })
  uploadingMedia.value = true
  try {
    for (const file of valid) mediaUrls.value.push(await api.uploadImage(file))
  } catch (cause) {
    store.notify(cause.message || '图片上传失败')
  } finally {
    uploadingMedia.value = false
  }
}
function removeMedia(index) { mediaUrls.value.splice(index, 1) }
async function toggleLike(post) {
  if (!store.user) { store.loginDialog = true; return }
  busyId.value = String(post.id)
  try {
    const like = !post.likedByMe
    await api.likePost(post.id, like)
    post.likedByMe = like
    post.likeCount = Math.max(0, post.likeCount + (like ? 1 : -1))
  }
  catch (cause) { store.notify(cause.message || '点赞失败') }
  finally { busyId.value = '' }
}
async function sendComment(post) {
  if (!store.user) { store.loginDialog = true; return }
  const value = (commentDrafts.value[post.id] || '').trim()
  if (!value) return
  busyId.value = 'comment-' + post.id
  try {
    await api.commentPost(post.id, value)
    commentDrafts.value[post.id] = ''
    post.commentCount = (post.commentCount || 0) + 1
    await loadComments(post)
  } catch (cause) { store.notify(cause.message || '评论失败') }
  finally { busyId.value = '' }
}
async function toggleFollow(post) {
  if (!store.user) { store.loginDialog = true; return }
  busyId.value = 'follow-' + authorId(post)
  try {
    const follow = !post.followedByMe
    await api.followUser(authorId(post), follow)
    posts.value.forEach((item) => { if (String(authorId(item)) === String(authorId(post))) item.followedByMe = follow })
    if (!follow && tab.value === 'following') posts.value = posts.value.filter((item) => String(authorId(item)) !== String(authorId(post)))
    store.notify(follow ? '已关注，将收到对方之后发布的动态' : '已取消关注')
  } catch (cause) { store.notify(cause.message || '关注失败') }
  finally { busyId.value = '' }
}
async function removePost(post) {
  if (!window.confirm('确定删除这条动态吗？')) return
  busyId.value = 'delete-' + post.id
  try {
    await api.deletePost(post.id)
    posts.value = posts.value.filter((item) => item.id !== post.id)
    store.notify('动态已删除')
  } catch (cause) { store.notify(cause.message || '删除失败') }
  finally { busyId.value = '' }
}
async function removeComment(post, comment) {
  busyId.value = 'delete-comment-' + comment.id
  try {
    await api.deleteComment(post.id, comment.id)
    post.comments = post.comments.filter((item) => item.id !== comment.id)
    post.commentCount = Math.max(0, post.commentCount - 1)
  } catch (cause) { store.notify(cause.message || '删除失败') }
  finally { busyId.value = '' }
}
function dateText(value) {
  const date = new Date(value)
  return Number.isNaN(date.getTime()) ? value : new Intl.DateTimeFormat('zh-CN', { month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit' }).format(date)
}
</script>

<template>
  <section class="page-wrap community-page">
    <header class="page-heading community-heading"><div><span class="eyebrow">LIVE PEOPLE, LIVE STORIES</span><h1>现场社区 <span class="heading-star">✳</span></h1><p>分享演出记忆，关注同好，让现场之外也有故事发生。</p></div><span class="pill">真实互动 · 关注 Feed</span></header>
    <div class="community-layout">
      <main class="community-main">
        <form class="compose-card card-surface" @submit.prevent="publish">
          <div class="compose-avatar"><img v-if="store.user?.icon" :src="store.user.icon" alt=""><span v-else>{{ (store.user?.nickName || '我').slice(0, 1) }}</span></div>
          <div class="compose-fields"><textarea v-model="content" maxlength="2000" :disabled="!store.user" :placeholder="store.user ? '最近哪场演出让你记住了？' : '登录后分享你的现场故事'" @focus="!store.user && (store.loginDialog = true)"></textarea><div v-if="mediaUrls.length" class="compose-media-preview"><div v-for="(url, index) in mediaUrls" :key="url" class="compose-media-item"><img :src="url" alt="待发布图片"><button type="button" class="compose-media-remove" aria-label="移除图片" @click="removeMedia(index)">×</button></div></div><div class="compose-footer"><div class="compose-tools"><label>关联演出 <select v-model="eventId"><option value="">不关联</option><option v-for="event in store.events" :key="event.id" :value="event.id">{{ event.title }}</option></select></label><button type="button" class="compose-upload" :disabled="uploadingMedia || mediaUrls.length >= 9" @click="chooseMedia">＋ 图片{{ uploadingMedia ? '上传中…' : '' }}</button><input ref="mediaInput" class="visually-hidden" type="file" accept="image/jpeg,image/png" multiple @change="uploadMedia"></div><button class="button button-dark" type="submit" :disabled="busyId === 'publish' || uploadingMedia">{{ busyId === 'publish' ? '发布中…' : '发布动态 ↗' }}</button></div></div>
        </form>
        <div class="feed-toolbar"><div class="feed-tabs"><button :class="{ active: tab === 'recommended' }" @click="tab = 'recommended'">推荐</button><button :class="{ active: tab === 'following' }" @click="tab = 'following'">关注</button></div><span>演出体验与观众讨论</span></div>
        <div v-if="loading" class="loading-state"><strong>正在加载动态…</strong></div>
        <div v-else-if="error" class="error-state"><strong>社区暂时不可用</strong><p>{{ error }}</p><button class="button button-dark" @click="load">重试</button></div>
        <div v-else-if="posts.length" class="feed-list">
          <article v-for="post in posts" :key="post.id" class="post-card card-surface">
            <header class="post-head"><span class="post-avatar"><img v-if="post.icon" :src="post.icon" alt=""><span v-else>{{ author(post).slice(0, 1) }}</span></span><div class="post-author"><strong>{{ author(post) }}</strong><small>{{ post.author?.tagline || '现场爱好者' }} · {{ dateText(post.createdAt) }}</small></div><button v-if="Number(authorId(post)) !== Number(store.user?.id)" class="follow-action" :disabled="busyId === 'follow-' + authorId(post)" @click="toggleFollow(post)">{{ post.followedByMe ? '已关注' : '+ 关注' }}</button><button v-else class="follow-action" :disabled="busyId === 'delete-' + post.id" @click="removePost(post)">删除动态</button></header>
            <p class="post-copy">{{ post.content }}</p>
            <div v-if="post.mediaUrls?.length" class="post-media-grid"><img v-for="url in post.mediaUrls" :key="url" :src="url" alt="动态图片" loading="lazy"></div>
            <RouterLink v-if="post.eventId" class="post-event-link" :to="'/events/' + post.eventId"><span>✳</span><span><small>正在讨论</small><b>{{ post.event?.title || post.eventTitle || '查看关联演出' }}</b></span><i>↗</i></RouterLink>
            <div class="post-actions"><button :class="{ liked: post.likedByMe }" :disabled="busyId === String(post.id)" @click="toggleLike(post)">{{ post.likedByMe ? '♥' : '♡' }} {{ post.likeCount || 0 }} 赞</button><button :disabled="busyId === 'comments-' + post.id" @click="commentsOpen[post.id] ? (commentsOpen[post.id] = false) : loadComments(post)">▱ {{ post.commentCount || 0 }} 条评论 {{ commentsOpen[post.id] ? '收起' : '展开' }}</button></div>
            <div v-if="commentsOpen[post.id]" class="comment-list"><div v-for="comment in comments(post)" :key="comment.id" class="comment-item"><b>{{ comment.author?.nickname || comment.nickname || '观众' }}</b><span>{{ comment.content || comment.text }}</span><button v-if="Number(comment.userId) === Number(store.user?.id)" class="comment-delete" :disabled="busyId === 'delete-comment-' + comment.id" @click="removeComment(post, comment)">删除</button></div><button v-if="commentHasMore[post.id]" class="text-link comment-more" :disabled="busyId === 'comments-' + post.id" @click="loadComments(post, true)">加载更多评论</button><span v-if="!comments(post).length" class="comment-empty">还没有评论，聊聊你的期待吧。</span></div>
            <form class="comment-form" @submit.prevent="sendComment(post)"><input v-model="commentDrafts[post.id]" maxlength="600" :placeholder="store.user ? '写下你的现场感受…' : '登录后参与讨论'" @focus="!store.user && (store.loginDialog = true)"><button type="submit" :disabled="busyId === 'comment-' + post.id">发送</button></form>
          </article>
        </div>
        <div v-else class="empty-state"><strong>{{ tab === 'following' ? (store.user ? '关注的人还没有发布新动态' : '登录后查看关注动态') : '社区还没有动态' }}</strong><p>{{ tab === 'following' ? '关注后，对方发布的新动态会推送到这里。' : '成为第一个分享现场故事的人。' }}</p><button v-if="tab === 'following' && !store.user" class="button button-dark" @click="store.loginDialog = true">登录 / 注册</button><button v-else-if="tab === 'following'" class="button button-dark" @click="tab = 'recommended'">看看推荐</button></div>
        <div v-if="!loading && !error && hasMore" class="feed-more"><button class="button button-outline" :disabled="loadingMore" @click="loadMore">{{ loadingMore ? '加载中…' : '加载更多动态' }}</button></div>
      </main>
      <aside class="community-aside">
        <section class="card-surface aside-card"><span class="eyebrow">COMMUNITY NOTES</span><h2>让现场之后，<br>还有故事发生。</h2><p>关注观众、聊聊期待的场次，也可以分享散场后的真实感受。</p><RouterLink to="/ranking" class="text-link">发现正在升温的演出 →</RouterLink></section>
        <section class="card-surface aside-card"><span class="eyebrow">COMMUNITY RULES</span><h3>友善交流</h3><p>尊重不同的演出体验，不发布个人隐私、广告和不实信息。</p></section>
      </aside>
    </div>
  </section>
</template>
