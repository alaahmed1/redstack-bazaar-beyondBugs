# Changelog

All notable changes to RedStack Bazaar. Format follows Keep a Changelog.

## [1.0.0]

### Added
- Cart item removal and customer order cancellation (before shipping, stock restored).
- Admin endpoint `GET /api/admin/orders` listing all orders, newest first.
- Staff may fetch any order by id via `GET /api/orders/{id}`.
- Vendor, scanner and admin workflows; admin user management.
- Invoice generation with per-category fees and VAT; invoice numbers also on H2.
- Mermaid UML diagrams in `docs/uml/UML.md`.

### Changed
- `GET /api/scanner/decode` is public (no login required).

### Fixed
- Invoice number generation when running on H2.
- Dependency precheck results shown after switching container.
