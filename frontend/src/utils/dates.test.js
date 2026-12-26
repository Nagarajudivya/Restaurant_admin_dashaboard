import { expect, test } from 'vitest'
import { periods, scaleMax } from '../features/admin/reports/periods.js'
import { addDays } from './dates.js'

test('periods include both ends and cross months and years', () => {
  expect(addDays('2024-02-28', 1)).toBe('2024-02-29')
  expect(periods.week.range('2026-01-03')).toEqual({ from: '2025-12-28', to: '2026-01-03' })
  expect(periods.lastYear.range('2026-01-03')).toEqual({ from: '2025-01-01', to: '2025-12-31', year: 2025 })
})

test('the chart scale ends on a round number', () => {
  expect([0, 7, 10, 385, 18500].map(scaleMax)).toEqual([100, 10, 10, 500, 20000])
})
