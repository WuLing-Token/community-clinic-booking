const TZ = 'Asia/Shanghai'

function bag(date) {
  const fmt = new Intl.DateTimeFormat('en-US', {
    timeZone: TZ,
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
    second: '2-digit',
    hourCycle: 'h23'
  })
  const out = {}
  for (const part of fmt.formatToParts(date)) out[part.type] = part.value
  if (out.hour === '24') out.hour = '00'
  return out
}

function z(value) {
  return String(value).padStart(2, '0')
}

/** 上海时区的今天，yyyy-MM-dd。 */
export function todayStr(date = new Date()) {
  const p = bag(date)
  return `${p.year}-${p.month}-${p.day}`
}

export function nowDateTime(date = new Date()) {
  const p = bag(date)
  return `${p.year}-${p.month}-${p.day}T${p.hour}:${p.minute}:${p.second}`
}

/** 把没有时区的上海墙钟时间转成时间戳。 */
export function parseShanghai(text) {
  if (!text) return new Date(NaN)
  const [date, time = '00:00:00'] = String(text).split('T')
  const [y, m, d] = date.split('-').map(Number)
  const [hh = 0, mm = 0, ss = 0] = time.split(':').map(Number)
  return new Date(Date.UTC(y, m - 1, d, hh - 8, mm, ss))
}

export function formatShanghai(date) {
  return nowDateTime(date)
}

export function addDays(dateStr, days) {
  const [y, m, d] = dateStr.split('-').map(Number)
  const utc = new Date(Date.UTC(y, m - 1, d + days))
  return `${utc.getUTCFullYear()}-${z(utc.getUTCMonth() + 1)}-${z(utc.getUTCDate())}`
}

/** 周一为 1，周日为 7。按公历日期计算，不涉及时区偏移。 */
export function weekdayOf(dateStr) {
  const [y, m, d] = dateStr.split('-').map(Number)
  const day = new Date(Date.UTC(y, m - 1, d)).getUTCDay()
  return day === 0 ? 7 : day
}

export function weekdayLabel(day) {
  return ['', '周一', '周二', '周三', '周四', '周五', '周六', '周日'][day] || ''
}

export function addMinutes(text, minutes) {
  const date = parseShanghai(text)
  date.setTime(date.getTime() + minutes * 60 * 1000)
  return formatShanghai(date)
}

export function eachDate(from, to) {
  const out = []
  if (!from || !to || from > to) return out
  let cursor = from
  while (cursor <= to && out.length < 40) {
    out.push(cursor)
    cursor = addDays(cursor, 1)
  }
  return out
}

export function hm(time) {
  return String(time || '').slice(0, 5)
}

export function shortDate(dateStr) {
  if (!dateStr) return ''
  const today = todayStr()
  const [, month, day] = dateStr.split('-')
  if (dateStr === today) return `${Number(month)}月${Number(day)}日 今天`
  if (dateStr === addDays(today, 1)) return `${Number(month)}月${Number(day)}日 明天`
  return `${Number(month)}月${Number(day)}日 ${weekdayLabel(weekdayOf(dateStr))}`
}

/** 支付倒计时。超过 1 小时时带上小时。 */
export function countdown(expireText) {
  if (!expireText) return { text: '--:--', expired: false, ms: 0 }
  const ms = parseShanghai(expireText).getTime() - Date.now()
  if (!Number.isFinite(ms) || ms <= 0) return { text: '00:00', expired: true, ms: 0 }
  const total = Math.floor(ms / 1000)
  const hours = Math.floor(total / 3600)
  const minutes = Math.floor((total % 3600) / 60)
  const seconds = total % 60
  const text = hours > 0
    ? `${z(hours)}:${z(minutes)}:${z(seconds)}`
    : `${z(minutes)}:${z(seconds)}`
  return { text, expired: false, ms }
}

export function money(value) {
  return `¥${Number(value || 0).toFixed(2)}`
}
