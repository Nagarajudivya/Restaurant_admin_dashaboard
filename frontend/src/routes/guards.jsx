import { Navigate, Outlet, useLocation } from 'react-router'
import PageLoader from '../components/ui/PageLoader.jsx'
import { useAuth } from '../hooks/useAuth.js'
import { useRestaurant } from '../hooks/useRestaurant.js'

const isPlatformAdmin = (user) => user.platformRole === 'SUPER_ADMIN'
const homeFor = (user) => (isPlatformAdmin(user) ? '/platform' : '/admin')

/**
 * Guards only decide which page to show. They are not security: anyone can edit browser code,
 * so the backend checks permissions on every request.
 */
export function ProtectedRoute() {
  const { user, loading } = useAuth()
  const location = useLocation()
  if (loading) return <PageLoader />
  if (!user) return <Navigate to="/login" replace state={{ from: location.pathname }} />
  if (user.mustChangePassword && location.pathname !== '/account') {
    return <Navigate to="/account" replace />
  }
  return <Outlet />
}

/** Keeps restaurant users and platform administrators on their own pages. Use inside ProtectedRoute. */
export function AreaRoute({ platform = false }) {
  const { user } = useAuth()
  return platform === isPlatformAdmin(user) ? <Outlet /> : <Navigate to={homeFor(user)} replace />
}

/** Pages for the owner and the staff of the selected restaurant. Use inside AdminLayout. */
export function MemberRoute() {
  const { current } = useRestaurant()
  return current ? <Outlet /> : <Navigate to="/admin" replace />
}

/** Pages for the owner of the selected restaurant. Use inside AdminLayout. */
export function OwnerRoute() {
  const { isOwner } = useRestaurant()
  return isOwner ? <Outlet /> : <Navigate to="/admin" replace />
}

export function HomeRedirect() {
  const { user } = useAuth()
  return <Navigate to={homeFor(user)} replace />
}

/** Login and registration: people who are already logged in go to their own page. */
export function GuestRoute() {
  const { user, loading } = useAuth()
  const location = useLocation()
  if (loading) return <PageLoader />
  if (user) return <Navigate to={location.state?.from ?? homeFor(user)} replace />
  return <Outlet />
}
