import { useEffect } from 'react'
import { Link, useOutletContext } from 'react-router'
import { useCart } from '../../hooks/useCart.js'
import { formatMoney } from '../../utils/money.js'
import MenuBrowser from './MenuBrowser.jsx'
import OrderingNotice from './OrderingNotice.jsx'
import { recentOrders } from './recentOrders.js'

/** The first page after scanning. */
export default function MenuPage() {
  const { restaurant, table, categories, canOrder, unavailableReason, token, menuPath } = useOutletContext()

  useEffect(() => {
    document.title = `${restaurant.name} menu`
  }, [restaurant.name])

  return (
    <>
      <Header restaurant={restaurant} table={table} />
      <RecentOrders token={token} menuPath={menuPath} />
      <OrderingNotice reason={unavailableReason} />
      {categories.length > 0 ? (
        <MenuBrowser categories={categories} currency={restaurant.currency} canOrder={canOrder} />
      ) : (
        <p className="mt-6 text-ink-700">The menu is not ready yet. Please ask the staff.</p>
      )}
      {restaurant.taxPercent > 0 && categories.length > 0 && (
        <p className="mt-8 text-sm text-ink-600">Prices do not include {restaurant.taxPercent}% tax.</p>
      )}
      {canOrder && <CartBar currency={restaurant.currency} />}
    </>
  )
}

function RecentOrders({ token, menuPath }) {
  const orders = recentOrders(token)
  if (orders.length === 0) return null
  return (
    <nav aria-label="Your orders" className="mt-4 flex flex-wrap gap-x-4 gap-y-1">
      <span className="text-ink-700">Your orders:</span>
      {orders.map((order) => (
        <Link
          key={order.publicId}
          to={`/orders/${order.publicId}`}
          state={{ menuPath }}
          className="font-medium text-brand-700 underline"
        >
          Order {order.orderNumber}
        </Link>
      ))}
    </nav>
  )
}

function CartBar({ currency }) {
  const { count, lines, totals } = useCart()
  if (lines.length === 0) return null
  return (
    <div className="pointer-events-none fixed inset-x-0 bottom-0 z-30 bg-linear-to-t from-[#f3e6df] from-30% to-transparent px-4 pt-8 pb-[max(1rem,env(safe-area-inset-bottom))]">
      <Link
        to="cart"
        className="pointer-events-auto mx-auto flex max-w-2xl items-center justify-between gap-3 rounded-full bg-night-900 py-1.5 pr-1.5 pl-6 font-semibold text-white shadow-lg shadow-night-900/25 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-brand-600"
      >
        <span>
          {count} {count === 1 ? 'dish' : 'dishes'}, {formatMoney(totals.subtotal, currency)}
        </span>
        <span className="rounded-full bg-brand-600 px-5 py-2.5 text-white">View cart</span>
      </Link>
    </div>
  )
}

function Header({ restaurant, table }) {
  return (
    <header className="relative isolate -mx-4 -mt-4 mb-4 flex min-h-48 flex-col justify-end overflow-hidden rounded-b-[2rem] bg-night-900 p-4 text-white sm:mx-0 sm:mt-0 sm:min-h-64 sm:rounded-[2rem] sm:p-6">
      {restaurant.coverUrl && (
        <>
          <img src={restaurant.coverUrl} alt="" className="absolute inset-0 -z-20 size-full object-cover" />
          <div className="absolute inset-0 -z-10 bg-linear-to-t from-night-900 from-10% via-night-900/75 to-night-900/15" />
        </>
      )}
      <div className="flex items-center gap-3">
        {restaurant.logoUrl && (
          <img src={restaurant.logoUrl} alt="" className="size-16 shrink-0 rounded-2xl border-2 border-white object-cover" />
        )}
        {/* The table moves to its own line when a long name needs the space. */}
        <div className="flex min-w-0 flex-1 flex-wrap items-center justify-between gap-x-3 gap-y-1.5">
          <h1 className="min-w-0 text-2xl font-semibold break-words sm:text-4xl">{restaurant.name}</h1>
          <p className="max-w-full rounded-full bg-brand-600 px-3.5 py-1 text-sm font-semibold break-words">
            Table {table.tableNumber}
          </p>
        </div>
      </div>
      {restaurant.description && (
        <p className="mt-2 line-clamp-2 text-sm break-words text-night-100">{restaurant.description}</p>
      )}
    </header>
  )
}
