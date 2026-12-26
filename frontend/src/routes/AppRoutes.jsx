import { lazy, Suspense } from 'react'
import { Route, Routes } from 'react-router'
import ErrorBoundary from '../components/ErrorBoundary.jsx'
import PageLoader from '../components/ui/PageLoader.jsx'

// Two separate downloads: a customer's phone never loads the dashboard code.
const customerPage = (name) =>
  lazy(() => import('../features/customer/pages.js').then((pages) => ({ default: pages[name] })))
const TableLayout = customerPage('TableLayout')
const MenuPage = customerPage('MenuPage')
const CartPage = customerPage('CartPage')
const CheckoutPage = customerPage('CheckoutPage')
const OrderPage = customerPage('OrderPage')
const ManagementRoutes = lazy(() => import('./ManagementRoutes.jsx'))

export default function AppRoutes() {
  return (
    <ErrorBoundary>
      <Suspense fallback={<PageLoader />}>
        <Routes>
          {/* Customers never log in, so their pages have no AuthProvider. */}
          <Route path="/r/:slug/t/:token" element={<TableLayout />}>
            <Route index element={<MenuPage />} />
            <Route path="cart" element={<CartPage />} />
            <Route path="checkout" element={<CheckoutPage />} />
          </Route>
          <Route path="/orders/:publicId" element={<OrderPage />} />
          <Route path="*" element={<ManagementRoutes />} />
        </Routes>
      </Suspense>
    </ErrorBoundary>
  )
}
