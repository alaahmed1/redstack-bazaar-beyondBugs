# Beyond Bazaar: API integration reference

Checked against the source in `bazaar/src/main` on branch `feature/ui-beyond-bazaar`. The frontend calls `/api/*`; the Vite dev server proxies it to `http://localhost:8080` (the backend has no CORS config).

## Authentication
HTTP Basic only (stateless, no JWT, **no login endpoint**). The frontend signs in by calling `GET /api/me` with `Authorization: Basic base64(email:password)`; a 200 means the credentials are valid and returns the role and vendor status. Base64 is an encoding, not encryption, so production traffic needs HTTPS. The value is kept in `sessionStorage` and cleared on sign-out or any 401.

Roles: `ADMIN`, `STAFF`, `VENDOR`, `CUSTOMER`. Vendor status: `PENDING`, `APPROVED`, `BLOCKED`.

## Errors
Handled errors use `{status, code, message, path}`. Failures the backend does not map (for example, an invalid scan sequence) come back in Spring's default 500 shape. The frontend shows the server `message` for 4xx responses when present, a fallback per status otherwise, and a generic message for 5xx.

## Endpoints
| Method and path | Access | Body / params | Response | Used by the frontend |
|---|---|---|---|---|
| POST `/api/auth/signup` | public | `{email, password (min 8, max 72 bytes), accountType: CUSTOMER\|VENDOR, shopName (vendor)}` | `{id,email,role,vendorStatus}` (201); 409 if the email exists | yes |
| GET `/api/me` | any signed-in | | `{id,email,role,vendorStatus}` | yes |
| GET `/api/products` | public | `category,q,minPrice,maxPrice,page,size,sort` (sort fields: id,name,description,price,stock,category,size,warrantyMonths,material,minAge) | Spring `Page<Product>` | yes |
| GET `/api/products/{id}` | public | `currency` (default OMR) | Product | yes |
| POST `/api/products` | ADMIN, approved VENDOR | `{name,description,price>0,stock>=0,category,size,warrantyMonths,material,minAge,vendorId (admin only, required)}` | Product (201) | yes |
| PUT `/api/products/{id}` | ADMIN, owning approved VENDOR | same; `stock` and `vendorId` are ignored on update | Product | yes |
| DELETE `/api/products/{id}` | ADMIN, owning approved VENDOR | | 204 | yes |
| POST `/api/orders` | CUSTOMER | `{items:[{productId, quantity>=1}]}` (max 10000 per product); 404 unknown product, 409 insufficient stock | Order (201) | yes |
| GET `/api/orders` | CUSTOMER | | Order[] (own) | yes |
| GET `/api/orders/vendor` | VENDOR | | VendorLine[] (this vendor only, cancelled orders excluded) | yes |
| GET `/api/orders/{id}` | owner or ADMIN | | Order | yes |
| GET `/api/orders/{id}/invoice` | owner or ADMIN | | Invoice | yes |
| PATCH `/api/orders/{id}/status` | STAFF, ADMIN | `{status}` | Order | yes |
| GET `/api/invoices/{number}` | owner or ADMIN | | Invoice | no screen calls it |
| GET `/api/invoices/{number}/file` | owner or ADMIN | | `text/plain` download; 404 if the file is not available | yes |
| GET `/api/admin/reports/top-products` | ADMIN | | `{productId,productName,quantitySold}[]` | yes |
| GET `/api/admin/reports/revenue/vendors` | ADMIN | | `{vendorId,shopName,quantitySold,itemsRevenue,lineFees,revenue}[]` (`vendorId` and `shopName` can be null) | yes |
| GET `/api/admin/reports/revenue/categories` | ADMIN | | `{category,quantitySold,itemsRevenue,lineFees,revenue}[]` | yes |
| GET `/api/admin/reports/low-stock` | ADMIN | | `{productId,name,stock}[]` (stock < 5) | yes |
| PATCH `/api/admin/vendors/{id}/status` | ADMIN | `{status: APPROVED\|BLOCKED}`; `id` is the vendor profile ID. 400 for PENDING or if the account's role is not VENDOR, 404 unknown vendor | `{id,userId,email,shopName,status}` | yes |
| PATCH `/api/admin/users/{id}/role` | ADMIN | `{role}` | `{id,email,role,vendorStatus}` | no: nothing lists users |
| POST `/api/inventory/scans` | **any signed-in user** (see Security) | `{productId, sequence}` | `{scanId,productId,boxes,total}` (201); adds `total` to the product's stock | no: held back, see Security |
| GET `/api/scanner/decode` | public | `input` | `number[]` | no |

Product: `{id,name,description,price,stock,category,size,warrantyMonths,material,minAge,currency}`.
Order: `{orderId,customerEmail,status,createdAt,items:[{productId,productName,category,quantity,unitPrice,lineSubtotal,lineFee}],invoiceNumber,subtotal,feesTotal,vatTotal,grandTotal}`.
Invoice: `{invoiceNumber,orderId,customerEmail,issuedAt,lines,subtotal,feesTotal,vatTotal,grandTotal}`.
VendorLine: `{orderId,orderedAt,productId,productName,category,quantity,unitPrice,lineSubtotal,lineFee,orderStatus}`.

Category rules: CLOTHES size in XS..XXL; ELECTRONICS warranty >= 1 (2% fee); FURNITURE material required (5 OMR fee per line); TOYS minAge 0..18. The server calculates fees and 5% VAT.
Status transitions: PLACED to PAID or CANCELLED; PAID to SHIPPED or CANCELLED; SHIPPED to DELIVERED.

## Screens limited by the backend
- **Vendor products.** Products carry no vendor ID. The page lists only products that appear in the vendor's sales (`GET /api/orders/vendor`) plus products created in the current browser session, and says the list is incomplete.
- **Vendor approval.** Only vendors with sales are visible (from the vendor revenue report), so pending vendors cannot be approved from the UI. A vendor's status is not reported until an admin changes it.
- **Staff and admin orders.** Orders are updated by order ID. Staff cannot read an order, so only admins can look one up first.
- **Scanner.** Looks a product up by ID. It does not add stock.

## Missing contracts
| Needed | Suggested endpoint | Unblocks |
|---|---|---|
| List vendors, including pending | `GET /api/admin/vendors?status=` | vendor approval |
| List users | `GET /api/admin/users` | role management, choosing a vendor for an admin-created product |
| List orders for staff and admin, and staff read of one order | `GET /api/admin/orders`, widen `GET /api/orders/{id}` | order queue |
| A vendor's own products | `GET /api/products/mine`, or `vendorId` in the product response | vendor product management |
| Scan history | `GET /api/inventory/scans` | staff intake review |

Not provided at all: customer cancel, payment, delivery address, server-side cart, wishlist, profile, product images, barcode field, report date filters.

## Security: required backend changes
1. `POST /api/inventory/scans` has no role check, so any signed-in account, including a customer or a blocked vendor, can raise stock. Restrict it to `STAFF` and `ADMIN`.
2. The scan request is not validated. Require `productId` and `sequence`, and map decoder errors to 400.
3. The scan record trusts the `X-Forwarded-For` header, which any client can set.
4. The role endpoint lets an admin remove their own admin role.

Stock intake should be added to the scanner page only after items 1 and 2 are done and the barcode format (how a scanned value maps to a product ID and a sequence) is agreed.

## Other notes
- Invoice download is a `.txt` file and only works if the file still exists on the server.
- A wrong password returns 401 with `WWW-Authenticate: Basic`; some browsers may show their own sign-in dialog. This has not been checked against a running backend.

## Testing against a real backend
CI (`.github/workflows/ci.yml`) runs `./mvnw test` against a disposable Oracle service on pull requests and on pushes to `main`. That covers the backend only. Do not run those tests against a database whose data matters: some of them commit rows. The frontend has no automated test suite; `npm run lint` and `npm run build` are the available checks.
