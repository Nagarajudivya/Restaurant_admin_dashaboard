import { useEffect, useRef, useState } from 'react'
import { changeOrderStatus, listOrders } from '../../../api/orderApi.js'
import Alert from '../../../components/ui/Alert.jsx'
import LoadState from '../../../components/ui/LoadState.jsx'
import { usePolling } from '../../../hooks/usePolling.js'
import { useRestaurant } from '../../../hooks/useRestaurant.js'
import { parseApiError } from '../../../utils/apiError.js'
import { enableSound, playChime } from '../../../utils/chime.js'
import { ACTIVE_STATUSES } from '../../../utils/orderStatus.js'
import OrderCard from './OrderCard.jsx'
import OrderTabs from './OrderTabs.jsx'

const columns = [
  { title: 'New', statuses: ['NEW'], empty: 'No new orders.' },
  { title: 'In the kitchen', statuses: ['ACCEPTED', 'PREPARING'], empty: 'Nothing is being prepared.' },
  { title: 'Ready and served', statuses: ['READY', 'SERVED'], empty: 'Nothing is waiting.' },
]

/** Every order that still needs work. It refreshes itself, also while another browser tab is open. */
export default function LiveOrdersPage() {
  const { restaurantId } = useRestaurant().current
  const request = usePolling(
    (signal) => listOrders(restaurantId, { status: ACTIVE_STATUSES, size: 100 }, signal),
    [restaurantId],
    { whenHidden: true },
  )
  const [sound, setSound] = useState(false)
  const [busyId, setBusyId] = useState(null)
  const [actionError, setActionError] = useState(null)
  useNewOrderAlert(request.data?.content, sound)

  async function change(order, status, reason = null) {
    setBusyId(order.id)
    setActionError(null)
    try {
      await changeOrderStatus(restaurantId, order.id, { status, reason, version: order.version })
    } catch (e) {
      setActionError(parseApiError(e).message)
    }
    await request.reload() // after a failure too, because the order may have changed meanwhile
    setBusyId(null)
  }

  return (
    <section className="space-y-6">
      <OrderTabs />
      <label className="flex w-fit items-center gap-2 text-sm font-medium">
        <input
          type="checkbox"
          checked={sound}
          onChange={(e) => {
            setSound(e.target.checked)
            if (e.target.checked) {
              enableSound()
              playChime()
            }
          }}
          className="size-4 accent-brand-600"
        />
        Play a sound for new orders
      </label>
      {actionError && <Alert>{actionError}</Alert>}
      {request.stale && <Alert>These orders may be out of date. {request.stale}</Alert>}
      <LoadState request={request}>
        {({ content, totalElements }) => (
          <>
            {totalElements > content.length && (
              <Alert>
                Only the newest {content.length} of {totalElements} open orders are shown. Complete old orders to see
                all.
              </Alert>
            )}
            <div className="grid items-start gap-6 lg:grid-cols-3">
              {columns.map(({ title, statuses, empty }) => {
                // The server sends the newest first; the kitchen needs the longest waiting first.
                const orders = content.filter((order) => statuses.includes(order.status)).reverse()
                return (
                  <section key={title} aria-label={title} className="space-y-3">
                    <h2 className="px-1 text-lg font-semibold">
                      {title} ({orders.length})
                    </h2>
                    {orders.length === 0 && <p className="text-ink-600">{empty}</p>}
                    {orders.map((order) => (
                      <OrderCard
                        key={`${order.id}-${order.status}`}
                        order={order}
                        busy={busyId === order.id}
                        onChange={(status, reason) => change(order, status, reason)}
                      />
                    ))}
                  </section>
                )
              })}
            </div>
          </>
        )}
      </LoadState>
    </section>
  )
}

/** Shows the number of new orders in the browser tab, and plays the sound once for each arrival. */
function useNewOrderAlert(orders, sound) {
  const known = useRef(null)
  useEffect(() => {
    if (!orders) return
    const waiting = orders.filter((order) => order.status === 'NEW').map((order) => order.id)
    document.title = waiting.length > 0 ? `(${waiting.length}) New orders` : 'Orders'
    if (sound && known.current && waiting.some((id) => !known.current.has(id))) playChime()
    known.current = new Set(waiting)
  }, [orders, sound])
  useEffect(() => () => void (document.title = 'Restaurant QR'), [])
}
