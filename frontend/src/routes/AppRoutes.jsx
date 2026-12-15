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
import { NoAccessPage, NotFoundPage } from '../pages/StatusPages'

// Load secondary pages on demand to keep the storefront bundle smaller.
const page = (load, name) => lazy(() => load().then((module) => ({ default: module[name] })))

const BarcodeDecoderPage = page(() => import('../pages/BarcodeDecoderPage'), 'BarcodeDecoderPage')
const CheckoutPage = page(() => import('../pages/CheckoutPage'), 'CheckoutPage')
const OrderConfirmationPage = page(() => import('../pages/OrderConfirmationPage'), 'OrderConfirmationPage')
const MyOrdersPage = page(() => import('../pages/MyOrdersPage'), 'MyOrdersPage')
const OrderDetailPage = page(() => import('../pages/OrderDetailPage'), 'OrderDetailPage')
const AccountPage = page(() => import('../pages/AccountPage'), 'AccountPage')
const VendorDashboardPage = page(() => import('../pages/vendor/VendorDashboardPage'), 'VendorDashboardPage')
const VendorProductsPage = page(() => import('../pages/vendor/VendorProductsPage'), 'VendorProductsPage')
const VendorOrdersPage = page(() => import('../pages/vendor/VendorOrdersPage'), 'VendorOrdersPage')
const ManageProductsPage = page(() => import('../pages/ManageProductsPage'), 'ManageProductsPage')
const ProductFormPage = page(() => import('../pages/ProductFormPage'), 'ProductFormPage')
const StaffOrdersPage = page(() => import('../pages/StaffOrdersPage'), 'StaffOrdersPage')
const ScannerPage = page(() => import('../pages/ScannerPage'), 'ScannerPage')
const AdminDashboardPage = page(() => import('../pages/admin/AdminDashboardPage'), 'AdminDashboardPage')
const AdminReportsPage = page(() => import('../pages/admin/AdminReportsPage'), 'AdminReportsPage')
const AdminVendorsPage = page(() => import('../pages/admin/AdminVendorsPage'), 'AdminVendorsPage')
const AdminUsersPage = page(() => import('../pages/admin/AdminUsersPage'), 'AdminUsersPage')

export function AppRoutes() {
  return (
    <Suspense fallback={<LoadingState />}>
    <Routes>
      <Route element={<PublicLayout />}>
        <Route index element={<HomePage />} />
        <Route path="login" element={<HomePage />} />
        <Route path="register" element={<HomePage initialMode="register" />} />
        <Route path="catalog" element={<CatalogPage />} />
        <Route path="decode" element={<BarcodeDecoderPage />} />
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
          <Route path="products" element={<VendorProductsPage />} />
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
          <Route path="users" element={<AdminUsersPage />} />
          <Route path="products" element={<ManageProductsPage />} />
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
