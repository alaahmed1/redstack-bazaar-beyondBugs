# Beyond Bazaar: API integration reference

Checked against the source in `bazaar/src/main`. The frontend calls `/api/*`; the Vite dev server proxies it to `http://localhost:8080` (the backend has no CORS config). Set `BAZAAR_API_URL` to use another backend address.

## Authentication
HTTP Basic only (stateless, no JWT, **no login endpoint**). The frontend signs in by calling `GET /api/me` with `Authorization: Basic base64(email:password)`; a 200 means the credentials are valid and returns the role and vendor status. Base64 is an encoding, not encryption, so production traffic needs HTTPS. The value is kept in `sessionStorage` and cleared on sign-out or any 401.

Roles: `ADMIN`, `STAFF`, `VENDOR`, `CUSTOMER`. Vendor status: `PENDING`, `APPROVED`, `BLOCKED`.

## Errors
Handled errors use `{status, code, message, path}`, including invalid scan sequences (400). The frontend shows the server `message` for 4xx responses when present, a fallback per status otherwise, and a generic message for 5xx.

## Endpoints
| Method and path | Access | Body / params | Response | Used by the frontend |
|---|---|---|---|---|
| POST `/api/auth/signup` | public | `{email, password (min 8, max 72 bytes), accountType: CUSTOMER\|VENDOR, shopName (vendor)}` | `{id,email,role,vendorStatus}` (201); 409 if the email exists | yes |
| GET `/api/me` | any signed-in | | `{id,email,role,vendorStatus}` | yes |
| GET `/api/products` | public | `category,q,minPrice,maxPrice,page,size,sort` (sort fields: id,name,description,price,stock,category,size,warrantyMonths,material,minAge) | Spring `Page<Product>` | yes |
| GET `/api/products/{id}` | public | `currency` (default OMR) | Product | yes |
| GET `/api/products/mine` | VENDOR (any status) | | Product[] (this vendor only) | yes |
| POST `/api/products` | ADMIN, approved VENDOR | `{name,description,price,stock>=0,category,size,warrantyMonths,material,minAge,vendorId (admin only, required)}`; `price` is above 0, at most `999999999999.999`, at most 3 decimals (trailing zeros ignored) | Product (201) | yes |
| PUT `/api/products/{id}` | ADMIN, owning approved VENDOR | same; `stock` and `vendorId` are ignored on update | Product | yes |
| DELETE `/api/products/{id}` | ADMIN, owning approved VENDOR | | 204 | yes |
| POST `/api/orders` | CUSTOMER | `{items:[{productId, quantity>=1}]}` (max 10000 per product); 404 unknown product, 409 insufficient stock | Order (201) | yes |
| GET `/api/orders` | CUSTOMER | | Order[] (own) | yes |
| GET `/api/orders/vendor` | VENDOR | | VendorLine[] (this vendor only, cancelled orders excluded) | yes |
| GET `/api/orders/{id}` | owner or ADMIN | | Order | yes |
| GET `/api/orders/{id}/invoice` | owner or ADMIN | | Invoice | yes |
| PATCH `/api/orders/{id}/status` | STAFF, ADMIN | `{status}` | Order | yes |
| POST `/api/orders/{id}/cancel` | CUSTOMER (owner) | Cancels the whole order while PLACED or PAID and returns its items to stock; the invoice is unchanged. 403 not your order, 404 unknown order, 409 already cancelled, shipped or delivered, or stock changed concurrently (retry) | Order | yes |
| GET `/api/invoices/{number}` | owner or ADMIN | | Invoice | no screen calls it |
| GET `/api/invoices/{number}/file` | owner or ADMIN | | `text/plain` download; 404 if the file is not available | yes |
| GET `/api/admin/reports/top-products` | ADMIN | | `{productId,productName,quantitySold}[]` | yes |
| GET `/api/admin/reports/revenue/vendors` | ADMIN | | `{vendorId,shopName,quantitySold,itemsRevenue,lineFees,revenue}[]` (`vendorId` and `shopName` can be null) | yes |
| GET `/api/admin/reports/revenue/categories` | ADMIN | | `{category,quantitySold,itemsRevenue,lineFees,revenue}[]` | yes |
| GET `/api/admin/reports/low-stock` | ADMIN | | `{productId,name,stock}[]` (stock < 5) | yes |
| GET `/api/admin/vendors` | ADMIN | `status` (optional) | `{id,userId,email,shopName,status}[]` | yes |
| PATCH `/api/admin/vendors/{id}/status` | ADMIN | `{status: APPROVED\|BLOCKED}`; `id` is the vendor profile ID. Rejecting an application is `BLOCKED`. 400 for PENDING or if the account's role is not VENDOR, 404 unknown vendor | `{id,userId,email,shopName,status}` | yes |
| PATCH `/api/admin/users/{id}/role` | ADMIN | `{role}`; 409 if it would remove the last administrator | `{id,email,role,vendorStatus}` | no: nothing lists users |
| POST `/api/inventory/scans` | STAFF, ADMIN | `{productId, sequence (max 2000)}`; 400 invalid sequence, 404 unknown product | `{scanId,boxes,unitsAdded,stockNow,scannedBy}` (201) | yes |
| GET `/api/inventory/scans`, `/{id}` | STAFF, ADMIN | | scan history | no |
| PATCH `/api/inventory/scans/{id}`, DELETE `/api/inventory/scans` | ADMIN | `{correctedUnits}` for PATCH | | no |
| GET `/api/scanner/decode` | public | `input` | `number[]` | yes, on `/decode` |

Product: `{id,name,description,price,stock,category,size,warrantyMonths,material,minAge,currency}`.
Order: `{orderId,customerEmail,status,createdAt,items:[{productId,productName,category,quantity,unitPrice,lineSubtotal,lineFee}],invoiceNumber,subtotal,feesTotal,vatTotal,grandTotal}`.
Invoice: `{invoiceNumber,orderId,customerEmail,issuedAt,lines,subtotal,feesTotal,vatTotal,grandTotal}`.
VendorLine: `{orderId,orderedAt,productId,productName,category,quantity,unitPrice,lineSubtotal,lineFee,orderStatus}`.

Category rules: CLOTHES size in XS..XXL; ELECTRONICS warranty >= 1 (2% fee); FURNITURE material required (5 OMR fee per line); TOYS minAge 0..18. The server calculates fees and 5% VAT.
Status transitions: PLACED to PAID or CANCELLED; PAID to SHIPPED or CANCELLED; SHIPPED to DELIVERED.

## Screens limited by the backend
- **Staff and admin orders.** Orders are updated by order ID. Staff cannot read an order, so only admins can look one up first.
- **Scanner.** The product code is the product ID; the backend has no barcode field. Submitting the same receipt twice adds its units twice.
- **Scan history.** The API provides it, but no screen shows it.

## Missing contracts
| Needed | Suggested endpoint | Unblocks |
|---|---|---|
| List users | `GET /api/admin/users` | role management |
| List orders for staff and admin, and staff read of one order | `GET /api/admin/orders`, widen `GET /api/orders/{id}` | order queue |

Not provided at all: partial (single item) cancellation, payment, delivery address, server-side cart, wishlist, profile, product images, barcode field, report date filters.

## Other notes
- Invoice download is a `.txt` file and only works if the file still exists on the server.
- A wrong password returns 401 with `WWW-Authenticate: Basic`; some browsers may show their own sign-in dialog. This has not been checked against a running backend.

## Testing
CI (`.github/workflows/ci.yml`) runs `./mvnw test` against a disposable Oracle service and rehearses the price column migration on another. Do not run the backend tests against a database whose data matters: some of them commit rows.

Frontend: `npm test` (unit), `npm run lint`, `npm run build`, and `npm run test:e2e` (browser journeys). The browser journeys create and change data, so run them only against a disposable backend started with demo data.
