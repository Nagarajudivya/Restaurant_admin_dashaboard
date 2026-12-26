import { useState } from 'react'
import { formatMoney } from '../../../utils/money.js'
import { scaleMax } from './periods.js'

const compact = (amount, currency) =>
  new Intl.NumberFormat('en-US', {
    style: 'currency',
    currency,
    notation: amount >= 10_000 ? 'compact' : 'standard',
    maximumFractionDigits: amount >= 10_000 ? 1 : 0,
  }).format(amount)

/**
 * One column per day or month. rows: [{ key, label, orders, sales }]. Point at a column, or use the
 * arrow keys, to read it. The table below holds the same numbers.
 */
export default function SalesChart({ rows, currency }) {
  const [active, setActive] = useState(null)
  const max = scaleMax(Math.max(...rows.map((row) => row.sales)))
  const shown = rows[active]
  const position = ((active ?? 0) + 0.5) / rows.length

  const onKeyDown = (e) => {
    const step = { ArrowRight: 1, ArrowLeft: -1 }[e.key]
    if (!step) return
    e.preventDefault()
    setActive((old) => Math.min(rows.length - 1, Math.max(0, (old ?? (step > 0 ? -1 : rows.length)) + step)))
  }

  return (
    <div>
      <div className="flex gap-3">
        <div className="flex h-56 flex-col justify-between py-0 text-right text-xs text-ink-600 tabular-nums" aria-hidden>
          {[1, 0.5, 0].map((part) => (
            <span key={part} className="-my-2 h-4">
              {compact(max * part, currency)}
            </span>
          ))}
        </div>
        <div
          role="group"
          tabIndex={0}
          aria-label="Sales chart. Use the left and right arrow keys to read each column."
          onKeyDown={onKeyDown}
          onBlur={() => setActive(null)}
          onPointerLeave={() => setActive(null)}
          className="relative h-56 min-w-0 flex-1 focus-visible:outline-2 focus-visible:outline-offset-4 focus-visible:outline-brand-600"
        >
          {[0, 50, 100].map((top) => (
            <div key={top} style={{ top: `${top}%` }} className="absolute inset-x-0 border-t border-ink-200" />
          ))}
          <div className="absolute inset-0 flex">
            {rows.map((row, index) => (
              <div
                key={row.key}
                data-column={row.key}
                onPointerEnter={() => setActive(index)}
                onPointerDown={() => setActive(index)}
                className={`flex min-w-0 flex-1 items-end justify-center ${rows.length > 100 ? '' : 'px-px'}`}
              >
                <div
                  style={{ height: `${(row.sales / max) * 100}%` }}
                  className={`w-full max-w-10 rounded-t-lg ${index === active ? 'bg-night-900' : 'bg-brand-500'}`}
                />
              </div>
            ))}
          </div>
          <div role="status">
            {shown && (
              <div
                style={{ left: `${position * 100}%`, transform: `translateX(-${position * 100}%)` }}
                className="pointer-events-none absolute -top-3 z-10 rounded-xl border border-ink-300 bg-white px-3 py-2 text-sm whitespace-nowrap shadow-md"
              >
                <strong className="block text-base">{formatMoney(shown.sales, currency)}</strong>
                <span className="text-ink-600">
                  {shown.label}, {shown.orders} {shown.orders === 1 ? 'order' : 'orders'}
                </span>
              </div>
            )}
          </div>
        </div>
      </div>
      <p className="mt-2 flex justify-between text-xs text-ink-600" aria-hidden>
        <span>{rows[0].label}</span>
        {rows.length > 1 && <span>{rows.at(-1).label}</span>}
      </p>
    </div>
  )
}
