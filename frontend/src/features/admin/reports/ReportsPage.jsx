import { useState } from 'react'
import {
  getCategorySales,
  getDailySales,
  getMonthlySales,
  getPopularItems,
  getSummary,
} from '../../../api/reportApi.js'
import { getSettings } from '../../../api/restaurantApi.js'
import Figure from '../../../components/ui/Figure.jsx'
import LoadState from '../../../components/ui/LoadState.jsx'
import TextField from '../../../components/ui/TextField.jsx'
import { useApi } from '../../../hooks/useApi.js'
import { useRestaurant } from '../../../hooks/useRestaurant.js'
import { formatDate, todayIn } from '../../../utils/dates.js'
import { formatMoney } from '../../../utils/money.js'
import { periods } from './periods.js'
import SalesChart from './SalesChart.jsx'

export default function ReportsPage() {
  const { restaurantId } = useRestaurant().current
  const request = useApi((signal) => getSettings(restaurantId, signal), [restaurantId])
  return (
    <section className="space-y-6">
      <h1 className="text-3xl font-semibold">Reports</h1>
      <LoadState request={request}>
        {({ currency, timezone }) => (
          <Reports restaurantId={restaurantId} currency={currency} today={todayIn(timezone)} />
        )}
      </LoadState>
    </section>
  )
}

function Reports({ restaurantId, currency, today }) {
  const [period, setPeriod] = useState('week')
  const [custom, setCustom] = useState(periods.month.range(today))
  const range = period === 'custom' ? custom : periods[period].range(today)
  return (
    <>
      <div className="grid max-w-2xl gap-5 sm:grid-cols-3">
        <TextField as="select" label="Period" value={period} onChange={(e) => setPeriod(e.target.value)}>
          {Object.entries(periods).map(([value, { label }]) => (
            <option key={value} value={value}>
              {label}
            </option>
          ))}
          <option value="custom">Choose dates</option>
        </TextField>
        {period === 'custom' &&
          ['from', 'to'].map((name) => (
            <TextField
              key={name}
              label={name === 'from' ? 'From' : 'To'}
              type="date"
              required
              value={custom[name]}
              // Clearing a date gives an empty value, which is not a period.
              onChange={(e) => e.target.value && setCustom({ ...custom, [name]: e.target.value })}
            />
          ))}
      </div>
      <Results restaurantId={restaurantId} currency={currency} range={range} />
    </>
  )
}

async function loadReports(restaurantId, { from, to, year }, signal) {
  const dates = { from, to }
  const overTime = year
    ? getMonthlySales(restaurantId, { year }, signal).then((rows) =>
        rows.map(({ month, ...row }) => ({
          ...row,
          key: month,
          label: formatDate(`${month}-01`, { month: 'long', year: 'numeric' }),
        })),
      )
    : getDailySales(restaurantId, dates, signal).then((rows) =>
        rows.map(({ date, ...row }) => ({ ...row, key: date, label: formatDate(date) })),
      )
  const [summary, sales, items, categories] = await Promise.all([
    getSummary(restaurantId, dates, signal),
    overTime,
    getPopularItems(restaurantId, dates, signal),
    getCategorySales(restaurantId, dates, signal),
  ])
  return { summary, sales, items, categories, byMonth: Boolean(year) }
}

function Results({ restaurantId, currency, range }) {
  const request = useApi(
    (signal) => loadReports(restaurantId, range, signal),
    [restaurantId, range.from, range.to, range.year],
  )
  const money = (amount) => formatMoney(amount, currency)
  return (
    <LoadState request={request}>
      {({ summary, sales, items, categories, byMonth }) => (
        <div aria-busy={request.loading} className={`space-y-6 ${request.loading ? 'opacity-60' : ''}`}>
          <dl className="grid gap-x-8 gap-y-5 panel p-5 sm:grid-cols-3">
            <Figure label="Sales with tax" value={money(summary.sales)} />
            <Figure label="Completed orders" value={summary.completed} />
            <Figure label="Average order" value={money(summary.averageOrderValue)} />
          </dl>
          <p className="text-ink-700">
            Orders placed: {summary.orders}. Cancelled: {summary.cancelled}. Rejected: {summary.rejected}. Sales count
            only completed orders.
          </p>

          <section className="panel p-5 sm:p-6">
            <h2 className="mb-5 text-lg font-semibold">{byMonth ? 'Sales by month' : 'Sales by day'}</h2>
            {summary.completed === 0 ? (
              <p className="text-ink-600">No completed orders in this period.</p>
            ) : (
              <>
                <SalesChart key={sales[0].key + sales.length} rows={sales} currency={currency} />
                <details className="mt-4">
                  <summary className="w-fit cursor-pointer font-medium text-brand-700">Show as a table</summary>
                  <Table
                    headings={[byMonth ? 'Month' : 'Day', 'Orders', 'Sales with tax']}
                    rows={sales.map((row) => [row.label, row.orders, money(row.sales)])}
                  />
                </details>
              </>
            )}
          </section>

          {items.length > 0 && (
            <div className="grid gap-6 md:grid-cols-2">
              <section className="panel p-5 sm:p-6">
                <h2 className="text-xl font-semibold">Most ordered dishes</h2>
                <Table
                  headings={['Dish', 'Sold', 'Sales before tax']}
                  rows={items.map((item) => [item.name, item.quantity, money(item.sales)])}
                />
              </section>
              <section className="panel p-5 sm:p-6">
                <h2 className="text-xl font-semibold">Categories</h2>
                <Table
                  headings={['Category', 'Sold', 'Sales before tax']}
                  rows={categories.map((row) => [row.category, row.quantity, money(row.sales)])}
                />
              </section>
            </div>
          )}
        </div>
      )}
    </LoadState>
  )
}

/** The first column is text, the others are numbers. */
function Table({ headings, rows }) {
  const align = (index) => (index === 0 ? 'text-left' : 'text-right tabular-nums')
  return (
    <table className="mt-3 w-full text-sm">
      <thead>
        <tr className="border-b border-ink-300 text-ink-600">
          {headings.map((heading, index) => (
            <th key={heading} scope="col" className={`py-2 pl-3 font-medium first:pl-0 ${align(index)}`}>
              {heading}
            </th>
          ))}
        </tr>
      </thead>
      <tbody className="divide-y divide-ink-200">
        {rows.map((cells, row) => (
          <tr key={row}>
            {cells.map((cell, index) => (
              <td key={index} className={`py-2 pl-3 break-words first:pl-0 ${align(index)}`}>
                {cell}
              </td>
            ))}
          </tr>
        ))}
      </tbody>
    </table>
  )
}
