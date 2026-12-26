import { useState } from 'react'
import { useLocation, useParams } from 'react-router'
import { cancelOrder, getOrder } from '../../api/publicApi.js'
import Alert from '../../components/ui/Alert.jsx'
import ConfirmButton from '../../components/ui/ConfirmButton.jsx'
import LoadState from '../../components/ui/LoadState.jsx'
import { usePolling } from '../../hooks/usePolling.js'
import { parseApiError } from '../../utils/apiError.js'
import { formatTime } from '../../utils/dates.js'
import { formatMoney } from '../../utils/money.js'
import SubPage from './SubPage.jsx'
import Totals from './Totals.jsx'

const statusText = {
  NEW: 'Sent, waiting for the restaurant',
  ACCEPTED: 'Accepted by the restaurant',
  PREPARING: 'Being prepared',
  READY: 'Ready',
  SERVED: 'Served',
  COMPLETED: 'Completed',
  REJECTED: 'Not accepted by the restaurant',
  CANCELLED: 'Cancelled',
}
const steps = [
  { status: 'NEW', label: 'Sent' },
  { status: 'ACCEPTED', label: 'Accepted' },
  { status: 'PREPARING', label: 'Preparing' },
  { status: 'READY', label: 'Ready' },
  { status: 'SERVED', label: 'Served' },
]
const isFinished = (order) => ['COMPLETED', 'REJECTED', 'CANCELLED'].includes(order.status)

/** Confirmation and tracking. It has its own address, so it survives a refresh. */
export default function OrderPage() {
  const { publicId } = useParams()
  const { state } = useLocation()
  const request = usePolling((signal) => getOrder(publicId, signal), [publicId], { isFinished })
  const [cancelling, setCancelling] = useState(false)
  const [error, setError] = useState(null)

  async function cancel() {
    setCancelling(true)
    setError(null)
    try {
      await cancelOrder(publicId)
    } catch (e) {
      setError(parseApiError(e).message)
    }
    await request.reload()
    setCancelling(false)
  }

  return (
    <main className="mx-auto min-h-dvh max-w-2xl px-4 pt-4 pb-12">
      <LoadState request={request}>
        {(order) => (
          <SubPage title={`Order ${order.orderNumber}`} backTo={state?.menuPath} backLabel="Order something else">
            <p className="text-ink-700">
              {order.restaurantName}, table {order.tableNumber}
            </p>
            {error && (
              <div className="mt-4">
                <Alert>{error}</Alert>
              </div>
            )}
            <Status order={order} />
            {request.stale && (
              <p className="mt-2 text-sm text-ink-700">Trying to reconnect. The status may be out of date.</p>
            )}
            {order.status === 'NEW' && (
              <div className="mt-4">
                <ConfirmButton
                  label="Cancel order"
                  question="Cancel this order?"
                  confirmLabel="Yes, cancel"
                  cancelLabel="Keep it"
                  loading={cancelling}
                  onConfirm={cancel}
                />
              </div>
            )}
            {state?.differs && (
              <p className="mt-3 rounded-xl border border-brand-200 bg-brand-50 px-4 py-3 text-ink-900">
                Your first attempt had already arrived, so this is that order. If you changed your cart after it, please
                order the missing dishes again.
              </p>
            )}
            <div className="ticket mt-5 p-5">
              <ul className="space-y-2">
                {order.items.map((item, index) => (
                  <li key={index} className="flex justify-between gap-4">
                    <span className="min-w-0 break-words">
                      {item.quantity} × {item.name}
                      {item.specialInstructions && (
                        <span className="block text-sm text-ink-600">{item.specialInstructions}</span>
                      )}
                    </span>
                    <span>{formatMoney(item.lineTotal, order.currency)}</span>
                  </li>
                ))}
              </ul>
              {order.specialInstructions && (
                <p className="mt-4 break-words text-ink-700">Note: {order.specialInstructions}</p>
              )}
              <Totals
                subtotal={order.subtotal}
                taxPercent={order.taxPercent}
                tax={order.taxAmount}
                total={order.totalAmount}
                currency={order.currency}
              />
            </div>
            {!isFinished(order) && <p className="mt-4 text-ink-700">You pay at the restaurant.</p>}
          </SubPage>
        )}
      </LoadState>
    </main>
  )
}

/** The current status, then the way there. */
function Status({ order }) {
  const latest = order.history.at(-1)
  const refused = order.status === 'REJECTED' || order.status === 'CANCELLED'
  return (
    <>
      <div
        role="status"
        className={`mt-4 rounded-3xl px-5 py-5 ${refused ? 'bg-red-50 text-red-900' : 'dark-food text-white'}`}
      >
        <p className="font-display text-3xl leading-tight font-semibold">{statusText[order.status]}</p>
        {latest.reason && <p className="mt-1 break-words">{latest.reason}</p>}
        {!isFinished(order) && <p className="mt-1 text-night-100">This page updates by itself.</p>}
      </div>
      {!refused && <Progress order={order} />}
      {refused && order.history.length > 1 && (
        <ol aria-label="Earlier steps" className="mt-3 space-y-1 px-4 text-sm text-ink-700">
          {order.history.slice(0, -1).map((step) => (
            <li key={step.status}>
              {formatTime(step.at)}: {statusText[step.status].split(',')[0]}
            </li>
          ))}
        </ol>
      )}
    </>
  )
}

/** All steps from sending to serving. Reached steps show their time. */
function Progress({ order }) {
  const times = Object.fromEntries(order.history.map((step) => [step.status, step.at]))
  return (
    <ol aria-label="Progress" className="mt-4 rounded-3xl bg-white p-5 shadow-[0_1px_2px_rgb(60_30_10/0.1)]">
      {steps.map(({ status, label }, index) => {
        const reached = Boolean(times[status])
        const nextReached = Boolean(times[steps[index + 1]?.status])
        return (
          <li
            key={status}
            aria-current={status === order.status ? 'step' : undefined}
            className="relative flex items-center gap-3 pb-5 last:pb-0"
          >
            {index < steps.length - 1 && (
              <span
                aria-hidden="true"
                className={`absolute top-6 bottom-0 left-[11px] w-0.5 ${nextReached ? 'bg-night-900' : 'bg-ink-200'}`}
              />
            )}
            <span
              aria-hidden="true"
              className={`grid size-6 shrink-0 place-items-center rounded-full border-2 text-xs font-bold ${status === order.status ? 'border-brand-600 bg-brand-600 text-white' : reached ? 'border-night-900 bg-night-900 text-white' : 'border-ink-300 bg-white'}`}
            >
              {reached && '✓'}
            </span>
            <span
              className={`flex-1 ${status === order.status ? 'font-semibold' : ''} ${reached ? 'text-ink-900' : 'text-ink-600'}`}
            >
              {label}
              {!reached && <span className="sr-only"> (not yet)</span>}
            </span>
            {reached && <span className="text-sm text-ink-600">{formatTime(times[status])}</span>}
          </li>
        )
      })}
    </ol>
  )
}
