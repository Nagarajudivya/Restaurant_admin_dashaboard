import { Link, Outlet } from 'react-router'
import AppLayout from '../../components/layout/AppLayout.jsx'
import { RestaurantProvider } from '../../context/RestaurantContext.jsx'
import { useRestaurant } from '../../hooks/useRestaurant.js'

const links = [
  { to: '/admin', label: 'Overview', icon: 'overview', end: true },
  { to: '/admin/orders', label: 'Orders', icon: 'orders', member: true },
  { to: '/admin/reports', label: 'Reports', icon: 'reports', owner: true },
  { to: '/admin/items', label: 'Menu items', icon: 'items', owner: true },
  { to: '/admin/categories', label: 'Categories', icon: 'categories', owner: true },
  { to: '/admin/tables', label: 'Tables', icon: 'tables', group: 'setup', owner: true },
  { to: '/admin/qr', label: 'QR codes', icon: 'qr', group: 'setup', owner: true },
  { to: '/admin/profile', label: 'Profile', icon: 'store', group: 'setup', owner: true },
  { to: '/admin/hours', label: 'Opening hours', icon: 'hours', group: 'setup', owner: true },
  { to: '/admin/staff', label: 'Staff', icon: 'staff', group: 'setup', owner: true },
  { to: '/admin/settings', label: 'Settings', icon: 'settings', group: 'setup', owner: true },
]

export default function AdminLayout() {
  return (
    <RestaurantProvider>
      <AdminFrame />
    </RestaurantProvider>
  )
}

function AdminFrame() {
  const { current, isOwner } = useRestaurant()
  return (
    <AppLayout
      links={links.filter((link) => (!link.owner || isOwner) && (!link.member || current))}
      switcher={<RestaurantSwitcher />}
    >
      {/* The key rebuilds the page when another restaurant is chosen, so no old form values stay. */}
      <Outlet key={current?.restaurantId} />
    </AppLayout>
  )
}

function RestaurantSwitcher() {
  const { current, memberships, select } = useRestaurant()
  if (!current) return null
  return (
    <div className="flex min-w-0 flex-wrap items-center gap-x-4 gap-y-1">
      {memberships.length > 1 ? (
        <select
          aria-label="Restaurant"
          value={current.restaurantId}
          onChange={(e) => select(Number(e.target.value))}
          className="max-w-full rounded-full border border-ink-300 bg-white px-3 py-2 font-medium"
        >
          {memberships.map((m) => (
            <option key={m.restaurantId} value={m.restaurantId}>
              {m.restaurantName}
            </option>
          ))}
        </select>
      ) : (
        <p className="text-lg leading-tight font-semibold break-words">{current.restaurantName}</p>
      )}
      {memberships.some((m) => m.role === 'OWNER') && (
        <Link to="/admin/restaurants/new" className="text-sm font-medium text-brand-700 hover:underline">
          Add restaurant
        </Link>
      )}
    </div>
  )
}
