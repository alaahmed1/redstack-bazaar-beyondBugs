# RedStack Bazaar UML

## Class diagram

```mermaid
classDiagram
    class Role { <<enumeration>> ADMIN STAFF VENDOR CUSTOMER }
    class VendorStatus { <<enumeration>> PENDING APPROVED BLOCKED }
    class OrderStatus { <<enumeration>> PLACED PAID SHIPPED DELIVERED CANCELLED }
    class AppUser { UUID id; String email; String passwordHash; Role role }
    class VendorProfile { UUID id; String shopName; VendorStatus status }
    class Product { UUID id; String name; String description; BigDecimal price; int stock; Category category; String size; Integer warrantyMonths; String material; Integer minAge; Long version }
    class CustomerOrder { UUID id; String customerEmail; Instant createdAt; OrderStatus status }
    class OrderItem { UUID id; UUID productId; UUID vendorId; String productName; Category category; int quantity; BigDecimal unitPrice; BigDecimal lineFee }
    class Invoice { UUID id; String invoiceNumber; Instant issuedAt; BigDecimal subtotal; BigDecimal feesTotal; BigDecimal vatTotal; BigDecimal grandTotal; String filePath }
    class ScanRecord { UUID id; LocalDateTime timestamp; String sourceIp; String input; List~Integer~ output; String username }
    class CategoryRule { <<interface>> }
    class SequenceDecoder { <<interface>> }

    AppUser --> Role
    AppUser "1" -- "0..1" VendorProfile
    VendorProfile --> VendorStatus
    VendorProfile "1" -- "*" Product
    CustomerOrder "1" *-- "*" OrderItem
    CustomerOrder "1" -- "1" Invoice
    CustomerOrder --> OrderStatus
    ScanRecord "*" --> "0..1" Product
    CategoryRule <|.. ClothesRule
    CategoryRule <|.. ElectronicsRule
    CategoryRule <|.. FurnitureRule
    CategoryRule <|.. ToysRule
    SequenceDecoder <|.. BarcodeSequenceDecoder
```

## Component diagram

```mermaid
flowchart LR
    FE["Frontend (React)"] -->|REST + Basic auth| C
    subgraph C[Controllers]
        OC[OrderController]
        AOC[AdminOrderController]
        OSC[OrderStatusController]
        PC[ProductController]
        SC[ScanController]
        SDC[ScannerController]
        IC[InvoiceController]
        AUC[AdminUserController]
        ARC[AdminReportController]
        ACC[AccountController]
    end
    C --> S
    subgraph S[Services]
        OS[OrderService]
        OSS[OrderStatusService]
        PS[ProductService]
        SS[ScanService]
        IS[InvoiceService]
        AUS[AdminUserService]
        ARS[AdminReportService]
        AS[AccountService]
    end
    S -->|JPA repositories| DB[(Oracle DB)]
    IS --> ERC[ExchangeRateClient]
```

## Sequence diagram: checkout

```mermaid
sequenceDiagram
    actor Customer
    Customer->>OrderController: POST /api/orders
    OrderController->>OrderService: checkout(email, request)
    OrderService->>ProductRepository: lock products, check stock
    OrderService->>CustomerOrderRepository: save order + items
    OrderService->>InvoiceService: build invoice (fees, VAT, number, file)
    OrderService-->>OrderController: OrderResponse
    OrderController-->>Customer: 201 Created
```

## Use case diagram

```mermaid
flowchart LR
    An([Anonymous]) --> U1(Browse products)
    An --> U2(Decode scanner sequence)
    An --> U3(Sign up)
    Cu([Customer]) --> U4(Place / cancel order)
    Cu --> U5(View own orders and invoices)
    Ve([Vendor]) --> U6(Manage own products)
    Ve --> U7(View sold lines)
    St([Staff]) --> U8(Update order status)
    St --> U9(View any order)
    St --> U10(Submit inventory scans)
    Ad([Admin]) --> U11(List all orders)
    Ad --> U12(Manage users and vendors)
    Ad --> U13(View reports)
```
