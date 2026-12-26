import { NavLink } from 'react-router'

const tabs = [
  { to: '/admin/orders', label: 'Live' },
  { to: '/admin/orders/history', label: 'History' },
]

export default function OrderTabs() {
  return (
    <div className="flex flex-wrap items-center justify-between gap-4">
      <h1 className="text-3xl font-semibold">Orders</h1>
      <nav aria-label="Orders" className="flex gap-2">
        {tabs.map(({ to, label }) => (
          <NavLink
            key={to}
            to={to}
            end
            className="rounded-full border border-ink-300 bg-white px-4 py-2 text-sm font-semibold hover:bg-ink-100 aria-[current=page]:border-night-900 aria-[current=page]:bg-night-900 aria-[current=page]:text-white"
          >
            {label}
          </NavLink>
        ))}
      </nav>
    </div>
  )
}
