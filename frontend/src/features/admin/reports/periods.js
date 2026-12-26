import { addDays } from '../../../utils/dates.js'

/** Each entry turns today's date at the restaurant into a period. A year shows months, not days. */
export const periods = {
  today: { label: 'Today', range: (today) => ({ from: today, to: today }) },
  week: { label: 'Last 7 days', range: (today) => ({ from: addDays(today, -6), to: today }) },
  month: { label: 'Last 30 days', range: (today) => ({ from: addDays(today, -29), to: today }) },
  quarter: { label: 'Last 90 days', range: (today) => ({ from: addDays(today, -89), to: today }) },
  thisYear: { label: 'This year', range: (today) => wholeYear(Number(today.slice(0, 4))) },
  lastYear: { label: 'Last year', range: (today) => wholeYear(Number(today.slice(0, 4)) - 1) },
}

const wholeYear = (year) => ({ from: `${year}-01-01`, to: `${year}-12-31`, year })

/** The smallest of 1, 2, 5, 10, 20, 50 … that covers the value, for a scale with round numbers. */
export function scaleMax(value) {
  if (value <= 0) return 100
  const power = 10 ** Math.floor(Math.log10(value))
  return [1, 2, 5, 10].map((step) => step * power).find((max) => max >= value)
}
