const API_BASE = import.meta.env.VITE_API_BASE || '/api'
const CONFIGURED_MODE = import.meta.env.VITE_DATA_MODE || 'auto'
let activeMode = CONFIGURED_MODE === 'demo' ? 'demo' : 'api'
let sourceError = ''

const demoEvent = {
  id: '1',
  title: '未来声场·冬日现场',
  subtitle: '独立音乐现场',
  description: '在城市边缘搭一座临时舞台，把冬天唱成一场盛大的相遇。两场演出、八组新声，以及一片属于现场的夜空。',
  category: '演唱会',
  city: '杭州',
  venue: '杭州演出中心（演示）',
  coverUrl: '',
  status: 1,
  heatScore: 98,
  startingPriceCents: 38000,
  firstSessionTime: '2027-01-23T19:30:00',
  sessions: [
    { id: '1', eventId: '1', venueId: '1', venueName: '杭州演出中心（演示）', city: '杭州', startTime: '2027-01-23T19:30:00', saleStartTime: '2026-12-01T10:00:00', saleEndTime: '2027-01-23T19:30:00', ticketPriceCents: 38000, totalStock: 300, availableStock: 300, purchaseLimit: 3, status: 1 },
    { id: '2', eventId: '1', venueId: '1', venueName: '杭州演出中心（演示）', city: '杭州', startTime: '2027-01-24T19:30:00', saleStartTime: '2026-12-01T10:00:00', saleEndTime: '2027-01-24T19:30:00', ticketPriceCents: 38000, totalStock: 300, availableStock: 300, purchaseLimit: 3, status: 1 },
  ],
}
const demoEvents = [
  demoEvent,
  {
    ...demoEvent, id: '2', title: '光盒：一场关于光的漫游', subtitle: '沉浸式数字艺术展',
    description: '进入由光影与声音共同构成的空间，在不同展厅里完成一场缓慢的城市漫游。',
    category: '展览', city: '上海', venue: '西岸穹顶艺术中心', heatScore: 94, startingPriceCents: 9800, firstSessionTime: '2026-12-18T14:00:00',
    sessions: [
      { id: '3', eventId: '2', venueId: '2', venueName: '西岸穹顶艺术中心', city: '上海', startTime: '2026-12-18T14:00:00', saleStartTime: '2026-11-20T10:00:00', saleEndTime: '2027-01-18T18:00:00', ticketPriceCents: 9800, totalStock: 500, availableStock: 500, purchaseLimit: 3, status: 1 },
      { id: '4', eventId: '2', venueId: '2', venueName: '西岸穹顶艺术中心', city: '上海', startTime: '2026-12-19T19:00:00', saleStartTime: '2026-11-20T10:00:00', saleEndTime: '2027-01-18T18:00:00', ticketPriceCents: 12800, totalStock: 260, availableStock: 260, purchaseLimit: 3, status: 1 },
    ],
  },
  {
    ...demoEvent, id: '3', title: '长日将尽·新剧场计划', subtitle: '原野剧团年度新作',
    description: '一个关于离开与返回的故事。演出结束后将有现场交流，把故事留在散场之后。',
    category: '戏剧', city: '北京', venue: '蜂巢实验剧场', heatScore: 89, startingPriceCents: 16000, firstSessionTime: '2027-01-09T19:30:00',
    sessions: [
      { id: '5', eventId: '3', venueId: '3', venueName: '蜂巢实验剧场', city: '北京', startTime: '2027-01-09T19:30:00', saleStartTime: '2026-12-01T10:00:00', saleEndTime: '2027-01-09T19:30:00', ticketPriceCents: 16000, totalStock: 180, availableStock: 180, purchaseLimit: 3, status: 1 },
      { id: '6', eventId: '3', venueId: '3', venueName: '蜂巢实验剧场', city: '北京', startTime: '2027-01-10T14:30:00', saleStartTime: '2026-12-01T10:00:00', saleEndTime: '2027-01-10T14:30:00', ticketPriceCents: 18000, totalStock: 180, availableStock: 180, purchaseLimit: 3, status: 1 },
    ],
  },
  {
    ...demoEvent, id: '4', title: '屋顶之上·爵士夜航', subtitle: '城市天台爵士四重奏',
    description: '在城市灯火亮起时，听一场不设固定曲目的即兴爵士。现场含一杯特调饮品。',
    category: 'Livehouse', city: '杭州', venue: '天台 17 Live', heatScore: 87, startingPriceCents: 12800, firstSessionTime: '2026-12-18T20:00:00',
    sessions: [
      { id: '7', eventId: '4', venueId: '4', venueName: '天台 17 Live', city: '杭州', startTime: '2026-12-18T20:00:00', saleStartTime: '2026-11-25T10:00:00', saleEndTime: '2026-12-18T20:00:00', ticketPriceCents: 12800, totalStock: 120, availableStock: 120, purchaseLimit: 3, status: 1 },
    ],
  },
  {
    ...demoEvent, id: '5', title: '山海之间·城市巡回现场', subtitle: '海岸线乐队 2027 TOUR',
    description: '把公路、海风和没有说完的话带到舞台上，这是海岸线乐队新一轮城市巡演。',
    category: '演唱会', city: '成都', venue: '成都东郊记忆演艺中心', heatScore: 84, startingPriceCents: 28000, firstSessionTime: '2027-01-27T19:30:00',
    sessions: [
      { id: '8', eventId: '5', venueId: '5', venueName: '成都东郊记忆演艺中心', city: '成都', startTime: '2027-01-27T19:30:00', saleStartTime: '2026-12-02T10:00:00', saleEndTime: '2027-01-27T19:30:00', ticketPriceCents: 28000, totalStock: 420, availableStock: 420, purchaseLimit: 3, status: 1 },
    ],
  },
  {
    ...demoEvent, id: '6', title: '微光计划·独立音乐现场', subtitle: '三组乐队 / 一个完整夜晚',
    description: '给新乐队一个被听见的晚上。三组独立音乐人，开放式舞台，没有多余距离。',
    category: 'Livehouse', city: '上海', venue: '育音堂音乐公园', heatScore: 78, startingPriceCents: 8800, firstSessionTime: '2027-01-16T20:00:00',
    sessions: [
      { id: '9', eventId: '6', venueId: '6', venueName: '育音堂音乐公园', city: '上海', startTime: '2027-01-16T20:00:00', saleStartTime: '2026-12-05T10:00:00', saleEndTime: '2027-01-16T20:00:00', ticketPriceCents: 8800, totalStock: 220, availableStock: 220, purchaseLimit: 3, status: 1 },
    ],
  },
]
const demoUsers = [
  { id: 1001, phone: '13800000001', nickName: '阿开', icon: '' },
  { id: 1002, phone: '13800000002', nickName: '小满', icon: '' },
  { id: 1003, phone: '13800000003', nickName: '林林', icon: '' },
  { id: 1004, phone: '13800000004', nickName: '周周', icon: '' },
]
const demoPosts = [
  { id: 'post-1', userId: 1002, nickname: '小满', content: '今年第一次认真蹲音乐节。未来声场的两场都很想去，准备约朋友一起等日落。', eventId: '1', createdAt: '2026-12-02T19:20:00', likeCount: 28, commentCount: 2, likedByMe: false, followedByMe: false, comments: [{ id: 'c1', nickname: '林林', content: '我也准备去，已经把日期记下了。' }] },
  { id: 'post-2', userId: 1003, nickname: '林林', content: '最近在找杭州的独立现场。小场地的声音和距离感，总会让人记很久。', eventId: '1', createdAt: '2026-12-02T18:10:00', likeCount: 16, commentCount: 0, likedByMe: false, followedByMe: false, comments: [] },
]

const read = (key, fallback) => {
  try {
    const value = localStorage.getItem(key)
    return value ? JSON.parse(value) : fallback
  } catch {
    return fallback
  }
}
const write = (key, value) => {
  try { localStorage.setItem(key, JSON.stringify(value)) } catch {}
}
const makeId = (prefix) => prefix + Date.now().toString(36) + Math.random().toString(36).slice(2, 7)
const toEvent = (raw) => ({
  id: String(raw.id),
  title: raw.title || raw.name || '未命名演出',
  subtitle: raw.subtitle || '',
  description: raw.description || '',
  category: raw.categoryName || raw.category || '演出',
  city: raw.city || (raw.venue && raw.venue.city) || '杭州',
  venue: raw.venueName || (raw.venue && raw.venue.name) || '',
  coverUrl: raw.coverUrl || raw.cover_url || '',
  status: raw.status ?? 1,
  heatScore: Number(raw.heatScore || 0),
  followedByMe: Boolean(raw.followedByMe),
  startingPriceCents: Number(raw.startingPriceCents ?? raw.startingPrice ?? 0),
  firstSessionTime: raw.firstSessionTime || raw.startTime || '',
})
const toSession = (raw) => ({
  id: String(raw.id),
  eventId: String(raw.eventId || ''),
  venueId: raw.venueId,
  venueName: raw.venueName || (raw.venue && raw.venue.name) || '',
  city: raw.city || (raw.venue && raw.venue.city) || '',
  startTime: raw.startTime || '',
  saleStartTime: raw.saleStartTime || '',
  saleEndTime: raw.saleEndTime || '',
  ticketPriceCents: Number(raw.ticketPriceCents ?? raw.ticketPrice ?? 0),
  totalStock: Number(raw.totalStock || 0),
  availableStock: Number(raw.availableStock ?? raw.totalStock ?? 0),
  purchaseLimit: Number(raw.purchaseLimit || 3),
  status: raw.status ?? 0,
})
const toPost = (raw) => ({
  ...raw,
  id: String(raw.id),
  userId: raw.userId ?? raw.user_id,
  nickname: raw.nickname || raw.nickName || raw.author?.nickname || '现场用户',
  icon: raw.icon || raw.author?.icon || '',
  eventTitle: raw.eventTitle || raw.event?.title || '',
  mediaUrls: Array.isArray(raw.mediaUrls) ? raw.mediaUrls : [],
  likeCount: Number(raw.likeCount || 0),
  commentCount: Number(raw.commentCount || 0),
  likedByMe: Boolean(raw.likedByMe),
  followedByMe: Boolean(raw.followedByMe),
})
const toTicketHolder = (raw) => ({
  userId: String(raw.userId ?? raw.id),
  nickName: raw.nickName || raw.nickname || '现场观众',
  icon: raw.icon || '',
  maskedPhone: raw.maskedPhone || maskPhone(raw.phone || ''),
})
const maskPhone = (phone) => /^1[3-9]\d{9}$/.test(phone)
  ? phone.slice(0, 3) + '****' + phone.slice(7)
  : ''
const getRows = (payload) => Array.isArray(payload) ? payload : (payload && (payload.records || payload.list) || [])
const normalizeOrderStatus = (status) => ({ 0: 'PENDING_PAYMENT', 1: 'PAID', 2: 'CANCELLED', 3: 'EXPIRED', 4: 'REFUNDED' })[status] || status
const toOrder = (order) => ({
  id: String(order.orderNo || order.id),
  orderNo: String(order.orderNo || order.id),
  buyerUserId: order.buyerUserId,
  eventTitle: order.eventTitle || '演出订单',
  sessionLabel: order.sessionStartTime || order.startTime || '',
  venueName: order.venueName || '',
  quantity: Number(order.quantity || 0),
  totalAmountCents: Number(order.totalAmountCents ?? order.totalAmount ?? 0),
  unitPriceCents: Number(order.unitPriceCents ?? order.unitPrice ?? ((Number(order.totalAmountCents ?? order.totalAmount ?? 0) / Number(order.quantity || 1)))),
  status: normalizeOrderStatus(order.status),
  buyer: order.buyer ?? order.isBuyer ?? (Number(order.buyerUserId) === Number(getDemoUser()?.id)),
  createdAt: order.createdAt || '',
  payDeadline: order.payDeadline || '',
  tickets: (order.tickets || []).map((ticket) => ({
    ...ticket,
    holderNickname: ticket.holderNickname || ticket.nickname || '',
    maskedPhone: ticket.maskedPhone || '',
    status: normalizeOrderStatus(ticket.status),
  })),
})

async function request(path, options = {}) {
  const controller = new AbortController()
  const timeout = setTimeout(() => controller.abort(), 10000)
  const token = localStorage.getItem('ticketing.auth.token')
  const headers = new Headers(options.headers || {})
  headers.set('Accept', 'application/json')
  // FormData 会自动携带 boundary，不能手动设置 JSON 类型。
  if (options.body && !(options.body instanceof FormData)) headers.set('Content-Type', 'application/json')
  if (token) headers.set('authorization', token)
  try {
    const response = await fetch(API_BASE + path, { ...options, headers, signal: controller.signal })
    let payload = null
    try { payload = await response.json() } catch {}
    if (!response.ok) {
      const requestError = new Error((payload && (payload.errorMsg || payload.message)) || ('接口请求失败（' + response.status + '）'))
      requestError.status = response.status
      throw requestError
    }
    if (payload && payload.success === false) throw new Error(payload.errorMsg || '请求未成功')
    return payload && Object.prototype.hasOwnProperty.call(payload, 'data') ? payload.data : payload
  } catch (error) {
    if (error.name === 'AbortError') throw new Error('请求超时，请稍后重试')
    throw error
  } finally {
    clearTimeout(timeout)
  }
}

async function useSource(real, mock, allowFallback = true) {
  if (activeMode === 'demo') return mock()
  try {
    return await real()
  } catch (error) {
    sourceError = error.message || '接口暂不可用'
    const mayUsePreview = error.name === 'TypeError' || [404, 502, 503, 504].includes(error.status)
    if (allowFallback && CONFIGURED_MODE === 'auto' && mayUsePreview) {
      activeMode = 'demo'
      return mock()
    }
    throw error
  }
}

function getDemoEvents(filters = {}) {
  const q = (filters.query || '').trim().toLowerCase()
  return demoEvents.filter((event) => {
    const cityOk = !filters.city || filters.city === '全部' || event.city === filters.city
    const categoryOk = !filters.category || filters.category === '全部' || event.category === filters.category
    const queryOk = !q || (event.title + event.subtitle + event.venue + event.city).toLowerCase().includes(q)
    return cityOk && categoryOk && queryOk
  })
}
function getDemoOrders() {
  const orders = read('ticketing.demo.orders.v1', [])
  let changed = false
  const now = Date.now()
  for (const order of orders) {
    if (order.status === 'PENDING_PAYMENT' && order.payDeadline && now >= new Date(order.payDeadline).getTime()) {
      order.status = 'EXPIRED'
      for (const ticket of order.tickets || []) ticket.status = 'EXPIRED'
      changed = true
    }
  }
  if (changed) write('ticketing.demo.orders.v1', orders)
  return orders
}
function getDemoUser() { return read('ticketing.demo.user.v1', null) }

export const api = {
  get mode() { return activeMode },
  get modeError() { return sourceError },
  async initialize(filters = {}) {
    return useSource(
      async () => this.listEvents(filters),
      async () => getDemoEvents(filters),
    )
  },
  async listEvents(filters = {}) {
    return useSource(async () => {
      const params = new URLSearchParams()
      if (filters.city && filters.city !== '全部') params.set('city', filters.city)
      if (filters.category && filters.category !== '全部') params.set('category', filters.category)
      if (filters.sort) params.set('sort', filters.sort)
      if (filters.query) params.set('keyword', filters.query)
      const payload = await request('/v1/events?' + params.toString())
      return getRows(payload).map(toEvent)
    }, async () => getDemoEvents(filters))
  },
  async hotEvents(filters = {}) {
    return useSource(async () => {
      const params = new URLSearchParams()
      if (filters.city && filters.city !== '全部') params.set('city', filters.city)
      if (filters.period) params.set('period', filters.period)
      const payload = await request('/v1/events/hot?' + params.toString())
      return getRows(payload).map(toEvent)
    }, async () => getDemoEvents(filters).sort((a, b) => b.heatScore - a.heatScore), false)
  },
  async getEvent(id) {
    return useSource(async () => toEvent(await request('/v1/events/' + encodeURIComponent(id))), async () => {
      const event = demoEvents.find((item) => String(item.id) === String(id))
      if (!event) throw new Error('没有找到这场演出')
      const followed = read('ticketing.demo.followed-events.v1', []).map(String).includes(String(id))
      return { ...event, followedByMe: followed }
    })
  },
  async getSessions(eventId) {
    return useSource(async () => {
      const payload = await request('/v1/events/' + encodeURIComponent(eventId) + '/sessions')
      return getRows(payload).map(toSession)
    }, async () => {
      const event = demoEvents.find((item) => String(item.id) === String(eventId))
      if (!event) return []
      const activeOrders = getDemoOrders().filter((order) => ['PENDING_PAYMENT', 'PAID'].includes(order.status))
      return event.sessions.map((session) => ({
        ...session,
        availableStock: Math.max(0, session.totalStock - activeOrders.filter((order) => String(order.sessionId) === String(session.id)).reduce((sum, order) => sum + order.quantity, 0)),
      }))
    })
  },
  async followEvent(eventId, follow) {
    return useSource(
      () => request('/v1/events/' + encodeURIComponent(eventId) + '/follow', { method: follow ? 'PUT' : 'DELETE' }),
      () => {
        const ids = read('ticketing.demo.followed-events.v1', [])
        const next = follow ? [...new Set([...ids, String(eventId)])] : ids.filter((id) => String(id) !== String(eventId))
        write('ticketing.demo.followed-events.v1', next)
        return { followed: follow }
      }, false,
    )
  },
  async getEventFollow(eventId) {
    return useSource(
      () => request('/v1/events/' + encodeURIComponent(eventId) + '/follow'),
      () => read('ticketing.demo.followed-events.v1', []).map(String).includes(String(eventId)),
      false,
    )
  },
  async lookupTicketHolder(phone) {
    const exactPhone = phone.trim()
    return useSource(
      () => request('/v1/users/ticket-holder?phone=' + encodeURIComponent(exactPhone)),
      () => {
        const users = [...demoUsers, getDemoUser()].filter(Boolean)
        const user = users.find((item) => item.phone === exactPhone)
        if (!user) throw new Error('未找到该手机号对应的已注册用户')
        return toTicketHolder(user)
      },
      false,
    ).then(toTicketHolder)
  },
  async uploadImage(file) {
    if (!file) throw new Error('请选择要上传的图片')
    const form = new FormData()
    form.append('file', file)
    return request('/upload/image', { method: 'POST', body: form })
  },
  async getCurrentUser() {
    return useSource(
      async () => request('/user/me'),
      async () => getDemoUser(),
    )
  },
  async sendCode(phone) {
    return useSource(
      () => request('/user/code?phone=' + encodeURIComponent(phone), { method: 'POST' }),
      () => ({ demoCode: '246810' }),
    )
  },
  async login(phone, code) {
    return useSource(async () => {
      const token = await request('/user/login', { method: 'POST', body: JSON.stringify({ phone, code }) })
      localStorage.setItem('ticketing.auth.token', String(token))
      return request('/user/me')
    }, async () => {
      if (code !== '246810') throw new Error('演示验证码为 246810')
      let user = demoUsers.find((item) => item.phone === phone)
      if (!user) user = { id: Date.now(), phone, nickName: '现场用户', icon: '' }
      write('ticketing.demo.user.v1', user)
      return user
    })
  },
  async logout() {
    if (activeMode === 'api') {
      try { await request('/user/logout', { method: 'POST' }) } catch {}
      localStorage.removeItem('ticketing.auth.token')
    }
    localStorage.removeItem('ticketing.demo.user.v1')
    localStorage.removeItem('ticketing.auth.token')
  },
  async getOrders() {
    return useSource(async () => getRows(await request('/v1/orders?limit=50')).map(toOrder), async () => {
      const user = getDemoUser()
      if (!user) return []
      return getDemoOrders().filter((order) => Number(order.buyerUserId) === Number(user.id) || (order.holderUserIds || []).map(Number).includes(Number(user.id)))
    })
  },
  async getOrder(orderNo) {
    return useSource(
      async () => toOrder(await request('/v1/orders/' + encodeURIComponent(orderNo))),
      async () => {
        const order = getDemoOrders().find((item) => String(item.orderNo || item.id) === String(orderNo))
        if (!order) throw new Error('没有找到该订单，或当前账号无权查看')
        return toOrder(order)
      },
      false, // 尚未落库或真实查询失败时，不能自动切换为演示订单。
    )
  },
  async createOrder(input) {
    if (!input.idempotencyKey) throw new Error('缺少本次购票请求标识，请刷新后重试')
    return useSource(async () => request('/v1/orders', {
      method: 'POST',
      headers: { 'Idempotency-Key': input.idempotencyKey },
      body: JSON.stringify({ sessionId: input.sessionId, holderUserIds: input.holderUserIds }),
    }), async () => {
      const user = getDemoUser()
      if (!user) throw new Error('请先登录')
      const event = demoEvents.find((item) => item.sessions.some((session) => String(session.id) === String(input.sessionId)))
      const session = event?.sessions.find((item) => String(item.id) === String(input.sessionId))
      if (!session) throw new Error('场次不存在')
      const orders = getDemoOrders()
      const active = orders.filter((order) => ['PENDING_PAYMENT', 'PAID'].includes(order.status))
      const alreadyBought = active.filter((order) => Number(order.buyerUserId) === Number(user.id) && String(order.sessionId) === String(session.id)).reduce((sum, order) => sum + order.quantity, 0)
      if (alreadyBought + input.holderUserIds.length > session.purchaseLimit) throw new Error('超过该场次每位买家限购数量')
      if (active.reduce((sum, order) => sum + (String(order.sessionId) === String(session.id) ? order.quantity : 0), 0) + input.holderUserIds.length > session.totalStock) throw new Error('余票不足')
      for (const holderId of input.holderUserIds) {
        const exists = Number(holderId) === Number(user.id) || demoUsers.some((item) => Number(item.id) === Number(holderId))
        if (!exists) throw new Error('持票人账号 ' + holderId + ' 不存在')
        if (active.some((order) => String(order.sessionId) === String(session.id) && order.holderUserIds.map(Number).includes(Number(holderId)))) throw new Error('持票人 ' + holderId + ' 已有该场次有效票')
      }
      const orderNo = 'KC' + Date.now().toString().slice(-10) + Math.floor(Math.random() * 90 + 10)
      const order = {
        id: orderNo, orderNo, buyerUserId: user.id, sessionId: session.id,
        eventId: event.id, eventTitle: event.title, sessionLabel: session.startTime, venueName: session.venueName,
        quantity: input.holderUserIds.length, totalAmountCents: session.ticketPriceCents * input.holderUserIds.length,
        status: 'PENDING_PAYMENT', createdAt: new Date().toISOString(), payDeadline: new Date(Date.now() + 15 * 60 * 1000).toISOString(),
        holderUserIds: input.holderUserIds.map(Number),
        tickets: input.holderUserIds.map((holderUserId) => {
          const holder = [...demoUsers, user].find((item) => Number(item.id) === Number(holderUserId))
          return {
            holderUserId,
            holderNickname: holder?.nickName || '现场观众',
            maskedPhone: maskPhone(holder?.phone || ''),
            status: 'PENDING_PAYMENT',
          }
        }),
      }
      write('ticketing.demo.orders.v1', [order, ...orders])
      return order
    }, false) // 真实下单超时不能转为演示订单，同 key 重试后由服务端判断是否已创建。
  },
  async payOrder(orderNo) {
    return useSource(
      () => request('/v1/orders/' + encodeURIComponent(orderNo) + '/mock-payment', { method: 'POST' }),
      () => {
        const orders = getDemoOrders()
        const order = orders.find((item) => String(item.orderNo || item.id) === String(orderNo))
        const user = getDemoUser()
        if (!order || order.status !== 'PENDING_PAYMENT') throw new Error('订单状态已变化')
        if (!user || Number(order.buyerUserId) !== Number(user.id)) throw new Error('只有下单人可以支付')
        order.status = 'PAID'
        for (const ticket of order.tickets || []) ticket.status = 'PAID'
        write('ticketing.demo.orders.v1', orders)
        return order
      },
    )
  },
  async cancelOrder(orderNo) {
    return useSource(
      () => request('/v1/orders/' + encodeURIComponent(orderNo) + '/cancel', { method: 'POST' }),
      () => {
        const orders = getDemoOrders()
        const order = orders.find((item) => String(item.orderNo || item.id) === String(orderNo))
        const user = getDemoUser()
        if (!order || order.status !== 'PENDING_PAYMENT') throw new Error('当前订单不能取消')
        if (!user || Number(order.buyerUserId) !== Number(user.id)) throw new Error('只有下单人可以取消')
        order.status = 'CANCELLED'
        for (const ticket of order.tickets || []) ticket.status = 'CANCELLED'
        write('ticketing.demo.orders.v1', orders)
        return order
      },
    )
  },
  async getCommunityPosts(current = 1, limit = 10) {
    return useSource(
      async () => getRows(await request('/v1/community/posts/hot?current=' + current + '&limit=' + limit)).map(toPost),
      () => read('ticketing.demo.posts.v1', demoPosts).map((post) => ({ ...post,
        followedByMe: read('ticketing.demo.following-users.v1', []).includes(Number(post.userId)),
        mediaUrls: Array.isArray(post.mediaUrls) ? post.mediaUrls : [],
      })).sort((a, b) => b.likeCount - a.likeCount).slice((current - 1) * limit, current * limit).map(toPost),
      false,
    )
  },
  async getFollowingFeed(max, offset = 0, limit = 10) {
    return useSource(
      async () => {
        const params = new URLSearchParams({ offset, limit })
        if (max != null) params.set('max', max)
        const result = await request('/v1/community/feed?' + params)
        return { ...result, list: (result?.list || []).map(toPost) }
      },
      () => {
        const following = read('ticketing.demo.following-users.v1', [])
        const bound = max ?? Date.now()
        const rows = read('ticketing.demo.posts.v1', demoPosts)
          .filter((post) => following.includes(Number(post.userId)) && new Date(post.createdAt).getTime() <= bound)
          .sort((a, b) => new Date(b.createdAt) - new Date(a.createdAt))
          .slice(offset, offset + limit).map((post) => ({ ...post, followedByMe: true }))
        const minTime = rows.length ? new Date(rows.at(-1).createdAt).getTime() : bound
        const sameTime = rows.filter((post) => new Date(post.createdAt).getTime() === minTime).length
        return { list: rows.map(toPost), minTime, offset: minTime === bound ? offset + sameTime : sameTime, hasMore: rows.length === limit }
      },
      false,
    )
  },
  async createPost(input) {
    return useSource(
      () => request('/v1/community/posts', { method: 'POST', body: JSON.stringify(input) }),
      () => {
        const posts = read('ticketing.demo.posts.v1', demoPosts)
        const user = getDemoUser()
        if (!user) throw new Error('请先登录')
        const post = { id: makeId('post-'), userId: user.id, nickname: user.nickName, icon: user.icon || '', content: input.content, eventId: input.eventId || null, mediaUrls: input.mediaUrls || [], createdAt: new Date().toISOString(), likeCount: 0, commentCount: 0, likedByMe: false, comments: [] }
        write('ticketing.demo.posts.v1', [post, ...posts])
        return post
      }, false,
    )
  },
  async likePost(postId, like) {
    return useSource(
      () => request('/v1/community/posts/' + encodeURIComponent(postId) + '/like', { method: like ? 'PUT' : 'DELETE' }),
      () => {
        const posts = read('ticketing.demo.posts.v1', demoPosts)
        const post = posts.find((item) => String(item.id) === String(postId))
        if (!post) throw new Error('动态不存在')
        post.likedByMe = like
        post.likeCount = Math.max(0, post.likeCount + (like ? 1 : -1))
        write('ticketing.demo.posts.v1', posts)
        return post
      }, false,
    )
  },
  async getPostComments(postId, current = 1, limit = 10) {
    return useSource(
      async () => getRows(await request('/v1/community/posts/' + encodeURIComponent(postId) + '/comments?current=' + current + '&limit=' + limit)),
      () => (read('ticketing.demo.posts.v1', demoPosts).find((post) => String(post.id) === String(postId))?.comments || [])
        .slice().reverse().slice((current - 1) * limit, current * limit),
      false,
    )
  },
  async deletePost(postId) {
    return useSource(
      () => request('/v1/community/posts/' + encodeURIComponent(postId), { method: 'DELETE' }),
      () => write('ticketing.demo.posts.v1', read('ticketing.demo.posts.v1', demoPosts).filter((post) => String(post.id) !== String(postId))),
      false,
    )
  },
  async deleteComment(postId, commentId) {
    return useSource(
      () => request('/v1/community/posts/' + encodeURIComponent(postId) + '/comments/' + encodeURIComponent(commentId), { method: 'DELETE' }),
      () => {
        const posts = read('ticketing.demo.posts.v1', demoPosts)
        const post = posts.find((item) => String(item.id) === String(postId))
        post.comments = (post.comments || []).filter((comment) => String(comment.id) !== String(commentId))
        post.commentCount = post.comments.length
        write('ticketing.demo.posts.v1', posts)
      }, false,
    )
  },
  async commentPost(postId, content) {
    return useSource(
      () => request('/v1/community/posts/' + encodeURIComponent(postId) + '/comments', { method: 'POST', body: JSON.stringify({ content }) }),
      () => {
        const posts = read('ticketing.demo.posts.v1', demoPosts)
        const post = posts.find((item) => String(item.id) === String(postId))
        const user = getDemoUser()
        if (!post || !user) throw new Error('请登录后发表评论')
        post.comments ||= []
        post.comments.push({ id: makeId('comment-'), userId: user.id, nickname: user.nickName, content })
        post.commentCount = post.comments.length
        write('ticketing.demo.posts.v1', posts)
        return post
      }, false,
    )
  },
  async followUser(userId, follow) {
    return useSource(
      () => request('/v1/follows/' + encodeURIComponent(userId), { method: follow ? 'PUT' : 'DELETE' }),
      () => {
        const following = read('ticketing.demo.following-users.v1', [])
        const next = follow ? [...new Set([...following, Number(userId)])] : following.filter((id) => Number(id) !== Number(userId))
        write('ticketing.demo.following-users.v1', next)
        return next
      }, false,
    )
  },
  async updateProfile(input) {
    return useSource(
      () => request('/v1/users/me/profile', { method: 'PUT', body: JSON.stringify(input) }),
      () => {
        const user = getDemoUser()
        if (!user) throw new Error('请先登录')
        const next = { ...user, nickName: input.nickname || user.nickName, icon: input.icon ?? user.icon ?? '' }
        write('ticketing.demo.user.v1', next)
        return next
      },
    )
  },
  async getFollowedEvents() {
    return useSource(async () => {
      const payload = await request('/v1/users/me/followed-events?limit=12')
      return getRows(payload).map(toEvent)
    }, async () => {
      const ids = read('ticketing.demo.followed-events.v1', []).map(String)
      return getDemoEvents({ city: '全部' }).filter((event) => ids.includes(String(event.id)))
    })
  },  async getProfileSummary() {
    return useSource(
      () => request('/v1/users/me/summary'),
      async () => {
        const user = getDemoUser()
        if (!user) return null
        const userOrders = getDemoOrders().filter((order) => Number(order.buyerUserId) === Number(user.id) || (order.holderUserIds || []).map(Number).includes(Number(user.id)))
        const posts = read('ticketing.demo.posts.v1', demoPosts).filter((post) => Number(post.userId) === Number(user.id))
        return { user, orderCount: userOrders.length, followedEventCount: read('ticketing.demo.followed-events.v1', []).length, postCount: posts.length }
      },
    )
  },
}

export function getDataSource() {
  return { mode: activeMode, reason: sourceError }
}
