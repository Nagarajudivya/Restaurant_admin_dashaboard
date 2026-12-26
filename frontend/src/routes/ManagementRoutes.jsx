import { Link, Outlet, Route, Routes } from 'react-router'
import { AuthProvider } from '../context/AuthContext.jsx'
import AdminLayout from '../features/admin/AdminLayout.jsx'
import CategoriesPage from '../features/admin/CategoriesPage.jsx'
import DashboardPage from '../features/admin/DashboardPage.jsx'
import HoursPage from '../features/admin/HoursPage.jsx'
import ItemEditorPage from '../features/admin/ItemEditorPage.jsx'
import ItemsPage from '../features/admin/ItemsPage.jsx'
import NewRestaurantPage from '../features/admin/NewRestaurantPage.jsx'
import LiveOrdersPage from '../features/admin/orders/LiveOrdersPage.jsx'
import OrderHistoryPage from '../features/admin/orders/OrderHistoryPage.jsx'
import ProfilePage from '../features/admin/ProfilePage.jsx'
import QrCodesPage from '../features/admin/QrCodesPage.jsx'
import QrPrintPage from '../features/admin/QrPrintPage.jsx'
import ReportsPage from '../features/admin/reports/ReportsPage.jsx'
import SettingsPage from '../features/admin/SettingsPage.jsx'
import StaffPage from '../features/admin/StaffPage.jsx'
import TablesPage from '../features/admin/TablesPage.jsx'
import AccountPage from '../features/auth/AccountPage.jsx'
import LoginPage from '../features/auth/LoginPage.jsx'
import RegisterPage from '../features/auth/RegisterPage.jsx'
import PlatformLayout from '../features/platform/PlatformLayout.jsx'
import RestaurantsPage from '../features/platform/RestaurantsPage.jsx'
import UsersPage from '../features/platform/UsersPage.jsx'
import { AreaRoute, GuestRoute, HomeRedirect, MemberRoute, OwnerRoute, ProtectedRoute } from './guards.jsx'

/** Everything that uses a login. Customers never download this file. */
export default function ManagementRoutes() {
  return (
    <Routes>
      <Route element={<WithLogin />}>
        <Route element={<GuestRoute />}>
          <Route path="/login" element={<LoginPage />} />
          <Route path="/register" element={<RegisterPage />} />
        </Route>

        <Route element={<ProtectedRoute />}>
          <Route path="/" element={<HomeRedirect />} />
          <Route path="/account" element={<AccountPage />} />

          <Route element={<AreaRoute />}>
            <Route path="/admin" element={<AdminLayout />}>
              <Route index element={<DashboardPage />} />
              <Route path="restaurants/new" element={<NewRestaurantPage />} />
              <Route element={<MemberRoute />}>
                <Route path="orders" element={<LiveOrdersPage />} />
                <Route path="orders/history" element={<OrderHistoryPage />} />
              </Route>
              <Route element={<OwnerRoute />}>
                <Route path="reports" element={<ReportsPage />} />
                <Route path="categories" element={<CategoriesPage />} />
                <Route path="items" element={<ItemsPage />} />
                <Route path="items/new" element={<ItemEditorPage key="new" />} />
                <Route path="items/:itemId" element={<ItemEditorPage />} />
                <Route path="tables" element={<TablesPage />} />
                <Route path="qr" element={<QrCodesPage />} />
                <Route path="qr/print" element={<QrPrintPage />} />
                <Route path="profile" element={<ProfilePage />} />
                <Route path="hours" element={<HoursPage />} />
                <Route path="staff" element={<StaffPage />} />
                <Route path="settings" element={<SettingsPage />} />
              </Route>
            </Route>
          </Route>

          <Route element={<AreaRoute platform />}>
            <Route path="/platform" element={<PlatformLayout />}>
              <Route index element={<RestaurantsPage />} />
              <Route path="users" element={<UsersPage />} />
            </Route>
          </Route>
        </Route>
      </Route>

      <Route path="*" element={<NotFound />} />
    </Routes>
  )
}

function WithLogin() {
  return (
    <AuthProvider>
      <Outlet />
    </AuthProvider>
  )
}

function NotFound() {
  return (
    <main className="grid min-h-dvh place-content-center gap-3 px-4 text-center">
      <h1 className="text-3xl font-semibold">Page not found</h1>
      <Link to="/" className="font-medium text-brand-700 underline">
        Go to the home page
      </Link>
    </main>
  )
}
