// 同一次购买在超时、刷新后继续使用原 key；成功后才清除。
const memory = new Map()

export function getOrderAttempt(buyerId, sessionId, holderIds) {
  const holders = holderIds.map((id) => String(BigInt(id))).sort()
  const storageKey = 'ticketing.order.attempt:' + JSON.stringify([String(buyerId), String(sessionId), holders])
  let idempotencyKey = memory.get(storageKey)
  try { idempotencyKey = sessionStorage.getItem(storageKey) || idempotencyKey } catch {}
  if (!idempotencyKey) {
    idempotencyKey = globalThis.crypto?.randomUUID?.()
      || ('cue_' + Date.now().toString(36) + Math.random().toString(36).slice(2))
  }
  memory.set(storageKey, idempotencyKey)
  try { sessionStorage.setItem(storageKey, idempotencyKey) } catch {}
  return { storageKey, idempotencyKey }
}

export function finishOrderAttempt(attempt) {
  memory.delete(attempt.storageKey)
  try { sessionStorage.removeItem(attempt.storageKey) } catch {}
}
