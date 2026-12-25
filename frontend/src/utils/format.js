export const pad2 = (n) => String(n).padStart(2, '0')

/** 以本地时区输出 YYYY-MM-DD，避免 new Date('YYYY-MM-DD').toISOString() 的时区偏移。 */
export function toDateStr(date = new Date()) {
  return `${date.getFullYear()}-${pad2(date.getMonth() + 1)}-${pad2(date.getDate())}`
}

export function todayStr() {
  return toDateStr()
}

export function addDays(dateStr, days) {
  const [y, m, d] = String(dateStr).split('-').map(Number)
  const date = new Date(y, m - 1, d)
  date.setDate(date.getDate() + days)
  return toDateStr(date)
}

export function parseDate(dateStr) {
  if (!dateStr) return null
  const [y, m, d] = String(dateStr).slice(0, 10).split('-').map(Number)
  return new Date(y, m - 1, d)
}

export function weekdayOf(dateStr) {
  const names = ['周日', '周一', '周二', '周三', '周四', '周五', '周六']
  const date = parseDate(dateStr)
  return date ? names[date.getDay()] : ''
}

/** 2026-12-21 → 12月21日 */
export function shortDate(dateStr) {
  if (!dateStr) return ''
  const [, m, d] = String(dateStr).slice(0, 10).split('-').map(Number)
  return `${m}月${d}日`
}

/** 2026-12-21 → 2026年12月21日 */
export function longDate(dateStr) {
  if (!dateStr) return ''
  const [y, m, d] = String(dateStr).slice(0, 10).split('-').map(Number)
  return `${y}年${m}月${d}日`
}

export function shortDateTime(value) {
  if (!value) return '—'
  const str = String(value).replace('T', ' ')
  return str.length >= 16 ? str.slice(5, 16) : str
}

export function dateTime(value) {
  if (!value) return '—'
  return String(value).replace('T', ' ').slice(0, 19)
}

export function hourLabel(hour) {
  return `${pad2(Number(hour))}:00`
}

export function hourRange(hour, duration = 1) {
  const end = Number(hour) + Number(duration)
  if (end <= 24) return `${pad2(hour)}:00 – ${pad2(end)}:00`
  return `${pad2(hour)}:00 – 次日 ${pad2(end - 24)}:00`
}

export function money(value, digits = 0) {
  const n = Number(value ?? 0)
  if (!Number.isFinite(n)) return '—'
  return `¥${n.toFixed(digits)}`
}

export function priceText(value) {
  const n = Number(value ?? 0)
  if (!Number.isFinite(n)) return '—'
  return `¥${Number.isInteger(n) ? n : n.toFixed(2).replace(/0$/, '')}`
}

export function distanceText(meters) {
  const m = Number(meters) || 0
  if (m < 1000) return `${m} 米`
  const km = m / 1000
  return `${km >= 10 ? km.toFixed(0) : km.toFixed(1)} 公里`
}

export function percent(rate) {
  return `${Math.round((Number(rate) || 0) * 100)}%`
}

export function dayTypeText(dayType) {
  return { HOLIDAY: '法定节假日', WEEKEND: '周末休息日', WORKDAY: '工作日', ADJUSTED_WORKDAY: '调休上班日' }[dayType] || '未知日期'
}

export const DAY_TYPE_OPTIONS = [
  { value: 'HOLIDAY', label: '法定节假日' },
  { value: 'WEEKEND', label: '周末休息日' },
  { value: 'WORKDAY', label: '工作日' },
  { value: 'ADJUSTED_WORKDAY', label: '调休上班日' },
]

export const REPORT_STATUS = {
  PENDING: { label: '待审核', type: 'warning' },
  APPROVED: { label: '已采纳', type: 'success' },
  REJECTED: { label: '未采纳', type: 'danger' },
}

export const LOT_STATUS = {
  OPEN: { label: '正常开放', type: 'success' },
  CLOSED: { label: '暂停开放', type: 'info' },
  MAINTENANCE: { label: '维护中', type: 'warning' },
}

export function crowdLabel(free, total) {
  if (!total) return { label: '暂无数据', key: 'unknown' }
  const ratio = free / total
  if (ratio >= 0.45) return { label: '车位宽裕', key: 'ample' }
  if (ratio >= 0.2) return { label: '较为适中', key: 'medium' }
  return { label: '较为紧张', key: 'tight' }
}

export function truncate(text, max = 24) {
  if (!text) return ''
  return text.length > max ? `${text.slice(0, max)}…` : text
}
