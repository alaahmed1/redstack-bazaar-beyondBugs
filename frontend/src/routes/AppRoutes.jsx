import { lazy, Suspense } from 'react'
import { Navigate, Route, Routes } from 'react-router-dom'
import { LoadingState } from '../components/States'
import { DashboardLayout } from '../layouts/DashboardLayout'
import { PublicLayout } from '../layouts/PublicLayout'
import { RequireRole } from './guards'
import { HomePage } from '../pages/HomePage'
import { CatalogPage } from '../pages/CatalogPage'
import { ProductDetailPage } from '../pages/ProductDetailPage'
import { CartPage } from '../pages/CartPage'
import { CheckoutPage } from '../pages/CheckoutPage'
import { OrderConfirmationPage } from '../pages/OrderConfirmationPage'
import { MyOrdersPage } from '../pages/MyOrdersPage'
import { OrderDetailPage } from '../pages/OrderDetailPage'
import { AccountPage } from '../pages/AccountPage'
import { NoAccessPage, NotFoundPage } from '../pages/StatusPages'
import { VendorDashboardPage } from '../pages/vendor/VendorDashboardPage'
import { VendorOrdersPage } from '../pages/vendor/VendorOrdersPage'
import { ManageProductsPage } from '../pages/ManageProductsPage'
import { ProductFormPage } from '../pages/ProductFormPage'
import { StaffOrdersPage } from '../pages/StaffOrdersPage'
const ScannerPage = lazy(() => import('../pages/ScannerPage').then((m) => ({ default: m.ScannerPage })))
const AdminDashboardPage = lazy(() => import('../pages/admin/AdminDashboardPage').then((m) => ({ default: m.AdminDashboardPage })))
const AdminReportsPage = lazy(() => import('../pages/admin/AdminReportsPage').then((m) => ({ default: m.AdminReportsPage })))
import { AdminVendorsPage } from '../pages/admin/AdminVendorsPage'

export function AppRoutes() {
  return (
    <Suspense fallback={<LoadingState />}>
    <Routes>
      <Route element={<PublicLayout />}>
        <Route index element={<HomePage />} />
        <Route path="login" element={<HomePage />} />
        <Route path="register" element={<HomePage initialMode="register" />} />
        <Route path="catalog" element={<CatalogPage />} />
        <Route path="products/:id" element={<ProductDetailPage />} />
        <Route path="cart" element={<CartPage />} />
        <Route path="no-access" element={<NoAccessPage />} />

        <Route element={<RequireRole roles={['CUSTOMER']} />}>
          <Route path="checkout" element={<CheckoutPage />} />
          <Route path="orders" element={<MyOrdersPage />} />
          <Route path="orders/:id" element={<OrderDetailPage />} />
          <Route path="orders/:id/confirmation" element={<OrderConfirmationPage />} />
        </Route>
        <Route element={<RequireRole />}>
          <Route path="account" element={<AccountPage />} />
        </Route>
        <Route path="*" element={<NotFoundPage />} />
      </Route>

      <Route element={<RequireRole roles={['VENDOR']} />}>
        <Route path="vendor" element={<DashboardLayout />}>
          <Route index element={<VendorDashboardPage />} />
          <Route path="products" element={<ManageProductsPage scope="vendor" />} />
          <Route path="products/new" element={<ProductFormPage scope="vendor" />} />
          <Route path="products/:id/edit" element={<ProductFormPage scope="vendor" />} />
          <Route path="orders" element={<VendorOrdersPage />} />
        </Route>
      </Route>

      <Route element={<RequireRole roles={['STAFF']} />}>
        <Route path="staff" element={<DashboardLayout />}>
          <Route index element={<Navigate to="orders" replace />} />
          <Route path="orders" element={<StaffOrdersPage />} />
          <Route path="scanner" element={<ScannerPage />} />
        </Route>
      </Route>

      <Route element={<RequireRole roles={['ADMIN']} />}>
        <Route path="admin" element={<DashboardLayout />}>
          <Route index element={<AdminDashboardPage />} />
          <Route path="reports" element={<AdminReportsPage />} />
          <Route path="vendors" element={<AdminVendorsPage />} />
          <Route path="products" element={<ManageProductsPage scope="admin" />} />
          <Route path="products/new" element={<ProductFormPage scope="admin" />} />
          <Route path="products/:id/edit" element={<ProductFormPage scope="admin" />} />
          <Route path="orders" element={<StaffOrdersPage />} />
          <Route path="scanner" element={<ScannerPage />} />
        </Route>
      </Route>
    </Routes>
    </Suspense>
  )
}
