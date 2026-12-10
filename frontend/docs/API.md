# Beyond Bazaar: API integration reference

Verified against `bazaar/src/main` on branch `feature/ui-beyond-bazaar`. The frontend calls `/api/*`; the Vite dev server proxies it to `http://localhost:8080` (the backend has no CORS config).

## Authentication
HTTP Basic only (stateless, no JWT, **no login endpoint**). The frontend logs in by calling `GET /api/me` with `Authorization: Basic base64(email:password)`; a 200 means the credentials are valid and returns the role. The encoded token is kept in `sessionStorage` only and cleared on logout or any 401. Errors use `{status, code, message, path}`.
Roles: `ADMIN`, `STAFF`, `VENDOR`, `CUSTOMER`. Vendor status: `PENDING`, `APPROVED`, `BLOCKED`.

## Endpoints
| Method and path | Access | Body / params | Response |
|---|---|---|---|
| POST `/api/auth/signup` | public | `{email, password(min 8), accountType: CUSTOMER\|VENDOR, shopName (vendor)}` | `{id,email,role,vendorStatus}` |
| GET `/api/me` | any signed-in | | `{id,email,role,vendorStatus}` |
| GET `/api/products` | public | `category,q,minPrice,maxPrice,page,size,sort` (sort fields: id,name,description,price,stock,category,size,warrantyMonths,material,minAge) | Spring `Page<Product>` |
| GET `/api/products/{id}` | public | `currency` (default OMR) | Product |
| POST `/api/products` | ADMIN, approved VENDOR | `{name,description,price>0,stock>=0,category,size,warrantyMonths,material,minAge,vendorId (admin only, required)}` | Product (201) |
| PUT `/api/products/{id}` | ADMIN, owning approved VENDOR | same; `stock` and `vendorId` are ignored on update | Product |
| DELETE `/api/products/{id}` | ADMIN, owning approved VENDOR | | 204 |
| POST `/api/orders` | CUSTOMER | `{items:[{productId, quantity>=1}]}` (max 10000 per product) | Order (201) |
| GET `/api/orders` | CUSTOMER | | Order[] (own) |
| GET `/api/orders/vendor` | VENDOR | | `{orderId,orderedAt,productId,productName,category,quantity,unitPrice,lineSubtotal,lineFee,orderStatus}[]` |
| GET `/api/orders/{id}` | owner or ADMIN | | Order |
| GET `/api/orders/{id}/invoice` | owner or ADMIN | | Invoice |
| PATCH `/api/orders/{id}/status` | STAFF, ADMIN | `{status}` | Order |
| GET `/api/invoices/{number}` | owner or ADMIN | | Invoice |
| GET `/api/invoices/{number}/file` | owner or ADMIN | | `text/plain` download |
| GET `/api/admin/reports/top-products` | ADMIN | | `{productId,productName,quantitySold}[]` |
| GET `/api/admin/reports/revenue/vendors` | ADMIN | | `{vendorId,shopName,quantitySold,itemsRevenue,lineFees,revenue}[]` |
| GET `/api/admin/reports/revenue/categories` | ADMIN | | `{category,quantitySold,itemsRevenue,lineFees,revenue}[]` |
| GET `/api/admin/reports/low-stock` | ADMIN | | `{productId,name,stock}[]` (stock < 5) |

Product: `{id,name,description,price,stock,category,size,warrantyMonths,material,minAge,currency}`.
Order: `{orderId,customerEmail,status,createdAt,items:[{productId,productName,category,quantity,unitPrice,lineSubtotal,lineFee}],invoiceNumber,subtotal,feesTotal,vatTotal,grandTotal}`.
Invoice: `{invoiceNumber,orderId,customerEmail,issuedAt,lines,subtotal,feesTotal,vatTotal,grandTotal}`.
Category rules: CLOTHES size in XS..XXL; ELECTRONICS warranty >= 1 (2% fee); FURNITURE material required (5 OMR fee per line); TOYS minAge 0..18.
Status transitions: PLACED to PAID or CANCELLED; PAID to SHIPPED or CANCELLED; SHIPPED to DELIVERED.

## Known limitations (not implemented in the backend)
1. No vendor approval or vendor listing endpoint on this branch, so admin approval is shown as unavailable.
2. No endpoint to list orders for staff or admin; they update by order ID. Staff cannot read orders (`GET /api/orders/{id}` is owner or admin), so only admins can look an order up first.
3. Products carry no vendor ID, so a vendor's own products cannot be listed; the product table shows the whole catalog and the server rejects non-owned changes.
4. No product image field (neutral tiles are used), no barcode field, no scanner endpoint (the scanner reads a product ID and calls `GET /api/products/{id}`).
5. No customer cancel, payment, delivery address, cart, wishlist or profile endpoints.
6. Reports have no date filter and no orders-by-status or revenue-by-day data.
7. Invoice download is a `.txt` file and only works if the file still exists on the server.
8. A wrong password returns 401 with `WWW-Authenticate: Basic`; some browsers may show their own login dialog for same-origin requests.
