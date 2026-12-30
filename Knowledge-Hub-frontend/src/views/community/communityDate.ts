const dayLength = 86_400_000
const calendar = new Intl.DateTimeFormat('en-CA', {
  timeZone: import.meta.env.VITE_BUSINESS_TIME_ZONE || 'Asia/Shanghai',
  year: 'numeric',
  month: '2-digit',
  day: '2-digit',
})

export function businessDay(now: Date) {
  const parts = calendar.formatToParts(now)
  const part = (type: Intl.DateTimeFormatPartTypes) => Number(parts.find(item => item.type === type)?.value)
  return { year: part('year'), month: part('month'), day: part('day') }
}

export function formatCommunityDate(value: string, today = businessDay(new Date())) {
  // 比较业务时区的日期，并保留接口原有的时分。
  const match = /^(\d{4})-(\d{2})-(\d{2})(?:T(\d{2}:\d{2})(?!\d)|$)/.exec(value)
  if (!match) return value
  const [, yearText, monthText, dayText, time] = match
  const [year, month, day] = [yearText, monthText, dayText].map(Number)
  const monthAndDay = `${month}月${day}日`
  const timeSuffix = time ? ` ${time}` : ''
  if (year !== today.year) return `${year}年${monthAndDay}${timeSuffix}`

  const days = (Date.UTC(today.year, today.month - 1, today.day) - Date.UTC(year, month - 1, day)) / dayLength
  return (['今天', '昨天', '前天'][days] ?? monthAndDay) + timeSuffix
}
