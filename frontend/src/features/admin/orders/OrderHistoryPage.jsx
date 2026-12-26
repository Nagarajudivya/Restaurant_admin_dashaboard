import { useState } from 'react'
import { getOrderDetails, listOrders } from '../../../api/orderApi.js'
import Button from '../../../components/ui/Button.jsx'
import LoadState from '../../../components/ui/LoadState.jsx'
import Pagination from '../../../components/ui/Pagination.jsx'
import TextField from '../../../components/ui/TextField.jsx'
import { useApi } from '../../../hooks/useApi.js'
import { useRestaurant } from '../../../hooks/useRestaurant.js'
import { formatDate, formatTime } from '../../../utils/dates.js'
import { formatMoney } from '../../../utils/money.js'
import { statusLabels } from '../../../utils/orderStatus.js'
import OrderLines from './OrderLines.jsx'
import OrderTabs from './OrderTabs.jsx'

export default function OrderHistoryPage() {
  const { restaurantId } = useRestaurant().current
  const [filters, setFilters] = useState({ from: '', to: '', status: '' })
  const [page, setPage] = useState(0)
  const [openId, setOpenId] = useState(null)
  const request = useApi(
    (signal) => {
      const chosen = Object.fromEntries(Object.entries(filters).filter(([, value]) => value))
      return listOrders(restaurantId, { ...chosen, page }, signal)
    },
    [restaurantId, filters, page],
  )
  const filter = (name) => ({
    value: filters[name],
    onChange: (e) => {
      setFilters({ ...filters, [name]: e.target.value })
      setPage(0)
    },
  })

  return (
    <section className="space-y-6">
      <OrderTabs />
      <div className="grid max-w-2xl gap-5 sm:grid-cols-3">
        <TextField label="From" type="date" {...filter('from')} />
        <TextField label="To" type="date" {...filter('to')} />
        <TextField as="select" label="Status" {...filter('status')}>
          <option value="">All</option>
          {Object.entries(statusLabels).map(([value, label]) => (
            <option key={value} value={value}>
              {label}
            </option>
          ))}
        </TextField>
      </div>
      <LoadState request={request}>
        {({ content, page: current, totalPages }) =>
          content.length === 0 ? (
            <p className="py-8 text-ink-600">No orders found.</p>
          ) : (
            <>
              <ul className="divide-y divide-ink-200 panel">
                {content.map((order) => (
                  <li key={order.id} className="px-5 py-4">
                    <div className="flex flex-wrap items-center justify-between gap-4">
                      <div className="min-w-0">
                        <p className="font-medium break-words">
                          Order {order.orderNumber}, table {order.tableNumber}
                        </p>
                        <p className="text-sm text-ink-600">
                          {formatDate(order.businessDate)}, {formatTime(order.createdAt)}
                        </p>
                      </div>
                      <div className="flex items-center gap-4">
                        <span className="text-sm">{statusLabels[order.status]}</span>
                        <span className="font-semibold">{formatMoney(order.totalAmount, order.currency)}</span>
                        <Button
                          variant="secondary"
                          aria-expanded={openId === order.id}
                          aria-label={`Details of order ${order.orderNumber}`}
                          onClick={() => setOpenId(openId === order.id ? null : order.id)}
                        >
                          {openId === order.id ? 'Hide' : 'Details'}
                        </Button>
                      </div>
                    </div>
                    {openId === order.id && <Details restaurantId={restaurantId} id={order.id} />}
                  </li>
                ))}
              </ul>
              <Pagination page={current} totalPages={totalPages} onChange={setPage} />
            </>
          )
        }
      </LoadState>
    </section>
  )
}

function Details({ restaurantId, id }) {
  const request = useApi((signal) => getOrderDetails(restaurantId, id, signal), [restaurantId, id])
  return (
    <div className="mt-4 border-t border-ink-200 pt-4">
      <LoadState request={request}>
        {({ order, history }) => (
          <div className="grid gap-6 md:grid-cols-2">
            <div className="space-y-3">
              <OrderLines order={order} />
              {(order.customerName || order.customerPhone) && (
                <p className="text-sm break-words">
                  Customer: {[order.customerName, order.customerPhone].filter(Boolean).join(', ')}
                </p>
              )}
            </div>
            <ol className="space-y-2 text-sm">
              {history.map((step, index) => (
                <li key={index}>
                  <span className="font-medium">{statusLabels[step.to]}</span> at {formatTime(step.at)} by{' '}
                  {step.changedBy ?? 'the customer'}
                  {step.reason && <span className="block break-words text-ink-600">{step.reason}</span>}
                </li>
              ))}
            </ol>
          </div>
        )}
      </LoadState>
    </div>
  )
}
