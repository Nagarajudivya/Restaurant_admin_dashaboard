import { Outlet } from 'react-router'
import AppLayout from '../../components/layout/AppLayout.jsx'

const links = [
  { to: '/platform', label: 'Restaurants', icon: 'store', end: true },
  { to: '/platform/users', label: 'Users', icon: 'staff' },
]

export default function PlatformLayout() {
  return (
    <AppLayout links={links}>
      <Outlet />
    </AppLayout>
  )
}
