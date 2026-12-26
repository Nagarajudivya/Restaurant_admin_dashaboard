import { useState } from 'react'
import Button from '../../../components/ui/Button.jsx'
import TextField from '../../../components/ui/TextField.jsx'
import { formatTime, minutesAgo } from '../../../utils/dates.js'
import { nextStep, refusal, statusLabels } from '../../../utils/orderStatus.js'
import OrderLines from './OrderLines.jsx'

/** One order on the live screen. onChange(status, reason) asks the server to change it. */
export default function OrderCard({ order, busy, onChange }) {
  const [refusing, setRefusing] = useState(false)
  const next = nextStep[order.status]
  const refuse = refusal[order.status]
  return (
    <article
      aria-label={`Order ${order.orderNumber}`}
      className="panel space-y-3 p-5"
    >
      <header className="flex items-start justify-between gap-3">
        <div className="min-w-0">
          <h3 className="font-display text-2xl font-semibold break-words">
            Table {order.tableNumber}
          </h3>
          <p className="text-sm text-ink-600">
            Order {order.orderNumber}, {formatTime(order.createdAt)} ({minutesAgo(order.createdAt)})
          </p>
          {(order.customerName || order.customerPhone) && (
            <p className="text-sm break-words text-ink-600">
              {[order.customerName, order.customerPhone].filter(Boolean).join(', ')}
            </p>
          )}
        </div>
        <span
          className={`shrink-0 rounded-full px-3 py-1 text-sm font-semibold ${order.status === 'NEW' ? 'bg-brand-600 text-white' : 'bg-brand-100 text-ink-900'}`}
        >
          {statusLabels[order.status]}
        </span>
      </header>
      <OrderLines order={order} />
      {refusing && refuse ? (
        <RefuseForm
          label={refuse.label}
          busy={busy}
          onBack={() => setRefusing(false)}
          onSubmit={(reason) => onChange(refuse.status, reason)}
        />
      ) : (
        <div className="flex flex-wrap gap-2">
          <Button loading={busy} onClick={() => onChange(next.status)}>
            {next.label}
          </Button>
          {refuse && (
            <Button variant="secondary" disabled={busy} onClick={() => setRefusing(true)}>
              {refuse.label}
            </Button>
          )}
        </div>
      )}
    </article>
  )
}

function RefuseForm({ label, busy, onBack, onSubmit }) {
  const [reason, setReason] = useState('')
  return (
    <form
      className="space-y-3"
      onSubmit={(e) => {
        e.preventDefault()
        onSubmit(reason.trim())
      }}
    >
      <TextField
        autoFocus
        label="Reason"
        hint="The customer can read this."
        maxLength={300}
        value={reason}
        onChange={(e) => setReason(e.target.value)}
      />
      <div className="flex flex-wrap gap-2">
        <Button type="submit" variant="danger" loading={busy} disabled={!reason.trim()}>
          {label}
        </Button>
        <Button variant="secondary" onClick={onBack}>
          Back
        </Button>
      </div>
    </form>
  )
}
