# Ministry Website & Administration System — Backend API

Spring Boot 3.5 (Java 21 LTS) modular backend foundation for the Ministry website and administration system.

## Technology Stack

- **Runtime**: Java 21 LTS (Virtual Threads enabled)
- **Framework**: Spring Boot 3.5.16, Spring Web, Spring Security, Spring Data JPA
- **Database**: MySQL 8+ with Hibernate (`ddl-auto: validate`) and Flyway migrations
- **Authentication**: Stateless JWT (`jjwt` 0.12.6) + BCrypt password hashing
- **Validation**: Jakarta Bean Validation (`spring-boot-starter-validation`)
- **Documentation**: SpringDoc OpenAPI 3 / Swagger UI (enabled in `dev`, disabled in `prod`)
- **Email**: Spring Boot Mail (`JavaMailSender`) + Thymeleaf HTML email templates
- **Storage**: Confined local filesystem storage foundation (`FileStorageService`)

## Prerequisites

1. **Java 21 LTS JDK** installed (`java -version`)
2. **Apache Maven 3.9+** (`mvn -version`)
3. **MySQL 8.0+** running locally or accessible via network

Create the MySQL database and user before starting:

```sql
CREATE DATABASE IF NOT EXISTS ministry_db
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

CREATE USER IF NOT EXISTS 'ministry_user'@'localhost' IDENTIFIED BY 'replace_with_strong_password';
GRANT ALL PRIVILEGES ON ministry_db.* TO 'ministry_user'@'localhost';
FLUSH PRIVILEGES;
```

## Environment Setup

Copy `.env.example` to `.env` inside `backend/`, then configure the required database credentials and secrets. The development profile automatically loads `backend/.env` when started from the repository root, or `.env` when started from `backend/`. Values in that file take precedence over Windows environment variables in the development profile. Production does not load `.env` and continues to use deployment-provided environment variables.

```powershell
Copy-Item .env.example .env
$bytes = New-Object byte[] 32
$rng = [Security.Cryptography.RandomNumberGenerator]::Create()
try {
    $rng.GetBytes($bytes)
    $jwtSecret = [Convert]::ToBase64String($bytes)
    $jwtSecret | Set-Clipboard
    # Paste this standard Base64 value into the empty JWT_SECRET entry in .env.
} finally {
    [Array]::Clear($bytes, 0, $bytes.Length)
    $rng.Dispose()
    Remove-Variable jwtSecret -ErrorAction SilentlyContinue
}
```

Generate separate persistent 32-byte Base64 keys for `EMAIL_OUTBOX_ENCRYPTION_KEY` and `ORDER_PAYMENT_DATA_ENCRYPTION_KEY` as well; do not reuse the JWT key. Keep all real values only in the ignored local `.env` file. In IntelliJ, remove conflicting environment-variable entries from the run configuration so the development `.env` values are used. You may set `SPRING_PROFILES_ACTIVE=prod` explicitly to bypass `.env` for a production launch.

Start the development profile from `backend/`:

```powershell
Set-Location backend
mvn spring-boot:run
```

## Book Categories

Category data is managed at `/api/v1/admin/book-categories`; the active category list is publicly available at `GET /api/v1/book-categories`. Administrative endpoints require the matching `BOOK_CATEGORY_VIEW`, `BOOK_CATEGORY_CREATE`, `BOOK_CATEGORY_UPDATE`, or `BOOK_CATEGORY_DELETE` authority.

| Method and path | Permission | Purpose |
|---|---|---|
| `GET /api/v1/admin/book-categories?search=&status=&page=0&size=20` | `BOOK_CATEGORY_VIEW` | Search and paginate all categories; optional status is `ACTIVE` or `INACTIVE`. |
| `POST /api/v1/admin/book-categories` | `BOOK_CATEGORY_CREATE` | Create an active category. |
| `GET /api/v1/admin/book-categories/{id}` | `BOOK_CATEGORY_VIEW` | Retrieve one category. |
| `PUT /api/v1/admin/book-categories/{id}` | `BOOK_CATEGORY_UPDATE` | Rename a category and regenerate its slug. |
| `PATCH /api/v1/admin/book-categories/{id}/status` | `BOOK_CATEGORY_UPDATE` | Activate or deactivate a category. |
| `DELETE /api/v1/admin/book-categories/{id}` | `BOOK_CATEGORY_DELETE` | Delete a category if it has no assigned books. |
| `GET /api/v1/book-categories` | Public | Retrieve active categories only. |

Create and update requests use `{"name":"Bible Studies"}`. Status updates use `{"status":"INACTIVE"}`. Names are required, trimmed, and limited to 120 characters. Names are case-insensitively unique; generated slugs are unique. Responses use the standard `ApiResponse` envelope. Each category contains `id`, `name`, `slug`, `status`, `booksCount`, `booksCountAvailable`, `createdBy`, `createdAt`, and `updatedAt`. `booksCount` includes all associated book records, including archived books, so categories cannot be deleted while historical book records remain.

Migration `V6__create_book_categories.sql` creates the category table and status/name index. Migration `V7__create_books.sql` adds the category relationship, live book counts, and the assigned-book deletion guard. Create, rename, status, and delete operations are written to the administrative audit log. Duplicate names/slugs and attempts to delete a category with associated books return `409 Conflict`; missing IDs return `404 Not Found`; invalid request fields return `400 Bad Request`.bash

## Book Management

Migration `V7__create_books.sql` creates books linked to `book_categories` with a restrictive foreign key. Physical books require a non-negative `availableQuantity`; digital books store no stock. Digital books cannot be published without a validated eBook file. `DELETE /api/v1/admin/books/{id}` archives the record rather than deleting it, preserving a stable book identity for future order-history references. Category deletion is blocked while any book (including archived books) references that category.

| Method and path | Permission | Purpose |
|---|---|---|
| `GET /api/v1/admin/books?search=&categoryId=&format=&status=&page=0&size=20` | `BOOK_VIEW` | Search/filter/paginate all books. |
| `POST /api/v1/admin/books` | `BOOK_CREATE` | Create a draft book with optional cover/eBook uploads. |
| `GET /api/v1/admin/books/{id}` | `BOOK_VIEW` | Retrieve an administrative book record. |
| `PUT /api/v1/admin/books/{id}` | `BOOK_UPDATE` | Update book metadata and optionally replace files. |
| `PATCH /api/v1/admin/books/{id}/stock` | `BOOK_UPDATE` | Set physical book stock. |
| `PATCH /api/v1/admin/books/{id}/status` | `BOOK_UPDATE` | Publish or unpublish a book. |
| `DELETE /api/v1/admin/books/{id}` | `BOOK_DELETE` | Archive a book. |
| `GET /api/v1/books?search=&categoryId=&format=&page=0&size=20` | Public | List published books in active categories. |
| `GET /api/v1/books/{slug}` | Public | Retrieve a published book by slug. |
| `GET /api/v1/books/{slug}/cover` | Public | Serve the cover only when the book is published and its category is active. |

Create/update requests are `multipart/form-data`: the required `book` part is JSON, and optional binary parts are named `coverImage` and `ebookFile`. Example `book` JSON:

```json
{
  "name": "Foundations of Faith",
  "description": "An introduction to core teachings.",
  "categoryId": 1,
  "format": "PHYSICAL",
  "price": 19.95,
  "availableQuantity": 25
}
```

For `DIGITAL`, omit `availableQuantity` and upload a PDF/EPUB as `ebookFile`; the eBook may be replaced by including a new file on `PUT`. For `PHYSICAL`, `availableQuantity` is required and an eBook upload is rejected. New books start as `DRAFT`. Status changes accept `{"status":"PUBLISHED"}` or `{"status":"DRAFT"}`. The standard response envelope contains book metadata, `coverImageUrl`, `ebookAvailable`, and no private eBook path. Monetary values use decimal JSON numbers with up to two fractional digits. Search, category, format (`PHYSICAL`/`DIGITAL`), and status (`DRAFT`/`PUBLISHED`/`ARCHIVED`) filters are supported on the admin list; public lists only include published books.

Cover uploads accept JPEG, PNG, and WebP; eBooks accept PDF and EPUB. Both extension and declared media type are checked against file signatures/container metadata before storage. Uploads are subject to the configured multipart and storage limit (`STORAGE_MAX_FILE_SIZE_BYTES`, default 10 MiB per file). Covers are stored under the local `books/covers` directory and served through the publication-checked public cover route; eBooks are stored under `books/ebooks` and never exposed by public endpoints or serialized storage paths. Storage paths are generated by the backend. Create, update, stock, status, and archive changes are written to the audit log. Dashboard summary now reports non-archived book count and physical stock to users with `BOOK_VIEW`, category count with `BOOK_CATEGORY_VIEW`, and book distribution by category at `/api/v1/admin/dashboard/books/by-category` to users with both permissions. Validation/file-type errors return `400 Bad Request`, oversized uploads return `413 Payload Too Large`, permission failures return `403 Forbidden`, unknown books return `404 Not Found`, and invalid category/format/publication/stock transitions return `409 Conflict` where applicable.

## Orders, Checkout, and Manual Payments

Migration `V8__create_orders_and_payments.sql` creates orders, immutable order-item snapshots, payment records, public-safe payment settings, and append-only order status history. `order_items.book_id` and `payment_records.order_id` use restrictive foreign keys so order history is preserved. Books are already archived rather than physically deleted.

| Method and path | Access | Purpose |
|---|---|---|
| `GET /api/v1/payment-instructions` | Public | List enabled public instructions only. |
| `POST /api/v1/orders` | Public | Submit checkout and, for paid orders, manual payment evidence. Requires `Idempotency-Key` header. |
| `GET /api/v1/admin/orders?search=&status=&paymentStatus=&page=0&size=20` | `ORDER_VIEW` | Search/filter/paginate orders and customer information. |
| `GET /api/v1/admin/orders/{id}` | `ORDER_VIEW` | Retrieve customer details, line-item snapshots, and status history; payment evidence is included only with `PAYMENT_VERIFY`. |
| `PATCH /api/v1/admin/orders/{id}/status` | `ORDER_UPDATE` | Move an order through allowed fulfillment transitions. |
| `POST /api/v1/admin/orders/{id}/verify-payment` | `PAYMENT_VERIFY` | Confirm a payment with the verified transaction reference. |
| `POST /api/v1/admin/orders/{id}/reject-payment` | `PAYMENT_VERIFY` | Reject submitted payment and cancel/release an unpaid reservation. |
| `GET /api/v1/admin/payment-settings` | `PAYMENT_VERIFY` | View configured public instruction records. |
| `PUT /api/v1/admin/payment-settings` | `PAYMENT_VERIFY` | Configure instructions and enable/disable payment methods. |

Checkout accepts customer identity/contact details, optional delivery address, payment method, and book IDs with quantities. Paid orders require either a payment reference or pasted confirmation text; free digital-only orders with a zero backend-calculated total do not require payment details or a payment method. Example paid order:

```json
{
  "customerFullName": "Jane Doe",
  "customerEmail": "jane@example.com",
  "customerPhone": "+254700000000",
  "deliveryAddress": "Nairobi, Kenya",
  "paymentMethod": "MPESA_PAYBILL",
  "paymentReference": "ABC123XYZ",
  "items": [
    { "bookId": 12, "quantity": 2 }
  ]
}
```

The backend fetches current published book prices and calculates line totals and order totals using `BigDecimal`; any client-supplied price/payment status is ignored (and there are no such accepted fields). Physical orders require a delivery address and reserve/decrement stock under pessimistic book-row locks in the same transaction as order creation. Digital items do not use inventory. Physical reservations expire after `ORDER_RESERVATION_MINUTES` (default 60); an expiry job cancels unpaid orders, marks payment rejected, and releases reserved stock. Administrator cancellation or payment rejection also releases stock once; paid nonzero orders cannot be cancelled until a refund workflow exists. Delivery fee is currently zero because no delivery-pricing rules have been configured.

Paid orders start `PENDING` / `AWAITING_VERIFICATION`; manual evidence is never treated as proof of payment. Only an authorized reviewer can set payment to `PAID`, and the verified transaction reference is fingerprinted and uniquely constrained to prevent reuse. Payment status changes to `PAID` and order status to `CONFIRMED` atomically. Free digital-only zero-total orders are created as `CONFIRMED` / `PAID` with no payment record, and their eBooks are queued for delivery after commit. Allowed fulfillment transitions are `CONFIRMED → PROCESSING → COMPLETED`; unpaid pending orders and zero-total confirmed orders may be cancelled. Rejected/expired payment cancels the pending order. Order and payment changes, settings changes, and checkout are audited without including payment evidence in audit details.

Checkout requires a unique idempotency key (use a fresh unpredictable key for each attempt). Replaying the same key and payload returns the original non-sensitive receipt without reserving stock twice; replay with a different payload returns `409 Conflict`. The public receipt excludes customer contact details and payment evidence. The admin order list excludes decrypted payment evidence; detail responses decrypt evidence only for accounts with `PAYMENT_VERIFY` as well as `ORDER_VIEW`. Submitted transaction references and confirmation text are AES-256-GCM encrypted at rest; a separate 32-byte Base64 key is required:

```powershell
# Generate once and store in a secret manager; do not reuse JWT_SECRET.
openssl rand -base64 32
```

Set `ORDER_PAYMENT_DATA_ENCRYPTION_KEY` before starting the application. Keep the key stable and backed up; losing or rotating it without re-encrypting stored evidence makes that evidence unreadable. Payment settings accept only method, display label, public instructions, optional account name, and enabled state—never enter PINs, passwords, API keys, or other credentials in public instructions. Public checkout is disabled for any payment method that is not enabled and configured.

Example payment-settings request:

```json
{
  "methods": [
    {
      "method": "MPESA_PAYBILL",
      "displayName": "M-Pesa Paybill",
      "publicInstructions": "Paybill: 123456; Account: your order reference",
      "accountName": "Ministry Bookshop",
      "enabled": true
    }
  ]
}
```

`PUT` updates only the methods included in `methods`; omitted methods remain unchanged. Set `enabled` to `false` to disable a method.

Checkout returns a receipt with the generated `orderReference`, `PENDING` order state, `AWAITING_VERIFICATION` payment state, server-calculated totals, stock-reservation expiry where relevant, and item snapshots. It does not return the submitted payment evidence or customer contact data. Admin detail includes customer contact/delivery data and decrypted submitted/verified payment references; only expose it in the authorized administration UI. Monthly dashboard endpoints accept optional inclusive ISO dates (`from=YYYY-MM-DD&to=YYYY-MM-DD`), default to the most recent 12 calendar months through today, and reject ranges over five years.

The response uses the common `ApiResponse` envelope. Validation errors return `400`, missing orders/books return `404`, unavailable categories/payment methods, invalid transitions, insufficient stock, idempotency conflicts, and duplicate verified references return `409`; unauthorized admin operations return `401`/`403`. Email events send an order receipt, notify active users with `PAYMENT_VERIFY`, and notify customers after payment verification. Dashboard statistics now include order counts for `ORDER_VIEW` and verified revenue for `PAYMENT_VERIFY`; monthly order/revenue, status distribution, and recent-order dashboard endpoints now query these tables with permission checks.

## Daily Devotions

Migration `V10__create_devotions.sql` creates the `devotions` table with a unique slug, devotion date, sanitized rich-text content, publication status/timestamp, and audit timestamps/actors. Devotions are independent content records; creator references are stored as audit identities rather than foreign keys so historical content is retained if an administrator is removed. Administrative changes are recorded in the existing `audit_logs`.

| Method and path | Permission | Purpose |
|---|---|---|
| `GET /api/v1/admin/devotions?search=&status=&fromDate=&toDate=&page=0&size=20` | `DEVOTION_VIEW` | Search/filter and paginate all devotion records. |
| `POST /api/v1/admin/devotions` | `DEVOTION_CREATE` | Create a devotion in `DRAFT` status. |
| `GET /api/v1/admin/devotions/{id}` | `DEVOTION_VIEW` | Retrieve a devotion, including sanitized content. |
| `PUT /api/v1/admin/devotions/{id}` | `DEVOTION_UPDATE` | Edit a non-archived devotion. |
| `PATCH /api/v1/admin/devotions/{id}/status` | Permission depends on transition | Publish/unpublish (`DEVOTION_PUBLISH`), archive (`DEVOTION_DELETE`), or restore archived content to draft (`DEVOTION_UPDATE`). |
| `DELETE /api/v1/admin/devotions/{id}` | `DEVOTION_DELETE` | Permanently delete a devotion only after it has been archived. |
| `GET /api/v1/devotions?search=&fromDate=&toDate=&page=0&size=20` | Public | List published devotions whose publication time and devotion date are eligible. |
| `GET /api/v1/devotions/latest?limit=1` | Public | Retrieve the latest eligible published devotion(s); limit is 1–100. |
| `GET /api/v1/devotions/{slug}` | Public | Retrieve one eligible published devotion by slug. |

Create/update requests use `{"title":"A Daily Reflection","devotionDate":"2025-01-01","content":"<p>Reflection text</p>"}`. Status updates use `{"status":"PUBLISHED"}`, `{"status":"UNPUBLISHED"}`, `{"status":"ARCHIVED"}`, or `{"status":"DRAFT"}` (the last restores archived content). Supported content is limited to paragraphs, headings, bold/italic text, quotations, lists, line breaks, and HTTP(S) links. Jsoup sanitizes content on every write; scripts, unsafe attributes/protocols, and unsupported markup are removed. Sanitized content must contain text and may not exceed 100,000 characters. Titles are required (maximum 240 characters); dates use ISO `YYYY-MM-DD`; page is non-negative and page size is 1–100. Slugs are generated from titles and made unique.

Publishing stamps `publishedAt`; unpublishing preserves that historical timestamp. Public APIs never return drafts, unpublished or archived records, nor records scheduled for a future devotion date. List responses use the standard `ApiResponse` envelope with paginated results. Invalid fields/date ranges return `400 Bad Request`, missing records return `404 Not Found`, invalid lifecycle transitions and duplicate states return `409 Conflict`, and insufficient permissions return `403 Forbidden`. Swagger/OpenAPI exposes the endpoint schemas.

## Gallery Category Management

Migration `V11__create_gallery_categories.sql` creates `gallery_categories` with unique name and slug, optional description, `ACTIVE`/`INACTIVE` status, and the shared created/updated audit fields. The table is the parent for the upcoming `gallery_images.category_id` relationship. Module 11 must add a restrictive foreign key to `gallery_categories.id`; image upload must lock the parent category while enforcing the maximum of 10 images per category. No image upload endpoint is implemented here.

| Method and path | Permission | Purpose |
|---|---|---|
| `GET /api/v1/admin/gallery-categories?search=&status=&page=0&size=20` | `GALLERY_VIEW` | Search/filter and paginate active or inactive categories. |
| `POST /api/v1/admin/gallery-categories` | `GALLERY_CREATE` | Create an active category. |
| `GET /api/v1/admin/gallery-categories/{id}` | `GALLERY_VIEW` | Retrieve a category and its image count. |
| `PUT /api/v1/admin/gallery-categories/{id}` | `GALLERY_UPDATE` | Update category name and description. |
| `PATCH /api/v1/admin/gallery-categories/{id}/status` | `GALLERY_UPDATE` | Activate or deactivate a category. |
| `DELETE /api/v1/admin/gallery-categories/{id}` | `GALLERY_DELETE` | Delete only an empty category. |
| `GET /api/v1/gallery-categories` | Public | Retrieve active categories only. |

Create/update requests use `{"name":"Community Events","description":"Optional category details"}`; description may be omitted or `null`. Status requests use `{"status":"ACTIVE"}` or `{"status":"INACTIVE"}`. Names are required, trimmed, and limited to 120 characters; descriptions are limited to 1,000 characters. Names are unique case-insensitively under the MySQL collation; generated slugs are unique. Search matches name and slug. Page numbers are zero-based, page size is 1–100, and status filters accept `ACTIVE` or `INACTIVE`.

Responses use the standard `ApiResponse` envelope. Each category contains `id`, `name`, `slug`, `description`, `status`, `imageCount`, `createdBy`, `createdAt`, and `updatedAt`; `imageCount` queries actual `gallery_images.category_id` records when that table is introduced and is zero while no gallery image table exists. Once image storage is added, deletion is also protected by its restrictive foreign key. Create, update, status, and delete operations are written to `audit_logs`. Duplicate names/slugs and attempts to delete a category with images return `409 Conflict`; missing IDs return `404`, invalid requests return `400`, and missing permissions return `403`.

## Gallery Image Management

Migration `V12__create_gallery_images.sql` creates `gallery_images` and links every image to an existing `gallery_categories` row with `ON DELETE RESTRICT`. It stores a generated storage key, original filename, alt text, optional caption, display order, uploader, and shared audit fields. Images are stored using the existing configurable `FileStorageService` below `STORAGE_LOCAL_ROOT/gallery/images`; file paths are never accepted from API requests. Mount `STORAGE_LOCAL_ROOT` on persistent storage in production and back it up with the database. Category count responses now use the image table. Dashboard `totalGalleryImages` is now an actual count for accounts with `GALLERY_VIEW`.

| Method and path | Permission | Purpose |
|---|---|---|
| `GET /api/v1/admin/gallery-categories/{id}/images` | `GALLERY_VIEW` | List a category's images in display order. |
| `POST /api/v1/admin/gallery-categories/{id}/images` | `GALLERY_CREATE` | Upload one or more images as `multipart/form-data`. |
| `PATCH /api/v1/admin/gallery-images/{id}` | `GALLERY_UPDATE` | Update alt text/caption and optionally replace the image. |
| `DELETE /api/v1/admin/gallery-images/{id}` | `GALLERY_DELETE` | Delete the image and remove its stored file after commit. |
| `PUT /api/v1/admin/gallery-categories/{id}/images/reorder` | `GALLERY_UPDATE` | Reorder all images in the category. |
| `GET /api/v1/gallery-categories/{slug}/images` | Public | List images only for an active category. |
| `GET /api/v1/gallery-images/{id}/file` | Public | Deliver image only while its category remains active. Absolute URLs use `PUBLIC_API_BASE_URL` and are returned as `imageUrl`. |

Upload requests use multipart parts `metadata` (JSON: `{"images":[{"altText":"Community gathering","caption":"Annual meeting"}]}`) and repeated `files` binary parts. Provide exactly one metadata object per file; a single metadata object/file works for single upload. Replacement uses multipart `metadata` (`{"altText":"Updated description","caption":"Optional caption"}`) and an optional `image` file part. `altText` is required and limited to 500 characters; caption is optional and limited to 1,000 characters. Files must be JPEG/JPG, PNG, or WebP; filename extension, declared media type, and detected file signature must agree. JPEG/PNG content is decoded and capped at 25 megapixels; WebP RIFF/chunk structure and dimensions are checked against the same cap. Each file is subject to `STORAGE_MAX_FILE_SIZE_BYTES` (default 10 MiB); the HTTP request is also subject to the servlet multipart limit (default 15 MiB). Generated UUID filenames, confined storage paths, and fixed image response content types prevent traversal and executable uploads.

Uploads validate every image before storage, lock the parent category, count existing images, and reject requests exceeding 10 total images. The category lock serializes concurrent upload, replacement, deletion, and reorder operations; a failed DB transaction removes newly stored files, while replaced/deleted files are removed only after commit. Reorder requests use `{"imageIds":[12,15,13]}` and must contain every image in that category exactly once; resulting display orders are zero-based. Administrative uploads, metadata edits, replacements, deletions, and reorder operations create audit records. Invalid files/metadata return `400`, missing categories/images return `404`, capacity violations return `409`, and unauthorized administration returns `401`/`403`.

Required environment variables (never hardcoded):
- `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`
- `JWT_SECRET`
- `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_FROM_ADDRESS`
- `CORS_ALLOWED_ORIGINS`, `FRONTEND_BASE_URL`
- For the initial Super Admin bootstrap: `BOOTSTRAP_SUPER_ADMIN_EMAIL` and `BOOTSTRAP_SUPER_ADMIN_PASSWORD` (12-128 characters; uppercase, lowercase, number, and special character). Disable `BOOTSTRAP_SUPER_ADMIN_ENABLED` after account creation.

## Starting the Application

With the development profile and required environment variables loaded:

```bash
cd backend
mvn spring-boot:run
```

Or build the executable JAR and run in production mode (ensure production environment variables are supplied):

```bash
cd backend
mvn clean package -DskipTests
SPRING_PROFILES_ACTIVE=prod java -jar target/ministry-api-0.1.0-SNAPSHOT.jar
```

PowerShell production startup:

```powershell
$env:SPRING_PROFILES_ACTIVE = "prod"
java -jar target/ministry-api-0.1.0-SNAPSHOT.jar
```

## Verification Endpoints

- **Health Check**: `GET http://localhost:8080/api/v1/system/health`
- **Actuator Health**: `GET http://localhost:8080/actuator/health`
- **Swagger UI (`dev` only)**: `http://localhost:8080/swagger-ui.html`
- **OpenAPI Spec (`dev` only)**: `http://localhost:8080/v3/api-docs`

## Administrator Authentication API

All routes use the `/api/v1` prefix. Successful responses use the common envelope:

```json
{
  "success": true,
  "message": "Login successful",
  "data": {},
  "timestamp": "2026-12-02T10:00:00Z",
  "traceId": "..."
}
```

Errors use the same envelope with `success: false` and an `error` object containing `code`, `message`, and optional `fieldErrors`. Password login is not publicly available through any administrator registration endpoint.

| Method and path | Authentication | Request / response |
|---|---|---|
| `GET /auth/csrf` | Public | Initialize `XSRF-TOKEN` cookie; response `data` contains `headerName` and `token`. |
| `POST /auth/login` | Public | Request `{"email":"admin@example.org","password":"..."}`. Response `data` contains `accessToken`, `tokenType`, `expiresInSeconds`, and `user`. Sets the refresh cookie. |
| `POST /auth/refresh` | Refresh cookie + CSRF | Rotate refresh cookie; response has the same data shape as login. |
| `POST /auth/logout` | CSRF; bearer token recommended | Revoke refresh-token family and invalidate access tokens. |
| `GET /auth/me` | `Authorization: Bearer <accessToken>` | Returns current profile, status, assigned role names, effective permissions, and account timestamps. |
| `POST /auth/forgot-password` | Public | Request `{"email":"admin@example.org"}`. Always returns a generic success message to avoid account enumeration. |
| `POST /auth/reset-password` | Public | Request `{"token":"<single-use-token>","newPassword":"..."}`. The password must be 12-128 characters and contain uppercase, lowercase, number, and special character. |

The `user` object contains `id`, `fullName`, `email`, `status`, `roles`, `permissions`, `emailVerifiedAt`, `lastLoginAt`, `createdAt`, and `updatedAt`. `status` is `INVITED`, `ACTIVE`, `SUSPENDED`, or `DEACTIVATED`; only `ACTIVE` accounts can authenticate.

For browser clients, send requests with credentials enabled. Read the CSRF token from the `XSRF-TOKEN` cookie (or use `data.token` returned by `/auth/csrf`) and send it as `X-XSRF-TOKEN` on refresh and logout. The refresh token is HttpOnly and scoped to `/api/v1/auth`; production should set `AUTH_COOKIE_SECURE=true` and use HTTPS. Access tokens are short-lived JWTs returned in the response body and should be sent as bearer tokens. Password-reset tokens are random, single-use, time-limited, and stored only as hashes.

Flyway validates and applies pending migrations during startup before Hibernate validates the schema. After the application context is initialized, the Super Admin bootstrap creates an account only when no Super Admin exists and the configured credentials are present. Its password must be 12-128 characters and contain uppercase, lowercase, numeric, and special characters; it is encoded using the configured password encoder. The bootstrap never replaces existing accounts. No credentials are embedded in application code.

## Test Readiness

Testcontainers (`mysql` + `junit-jupiter`) and Spring Security Test dependencies are preconfigured in `pom.xml`. Formal module and integration tests are scheduled for the final integration phase.

## User, Role, and Invitation Administration

Administrative management routes require a valid access JWT for a user with the `SUPER_ADMIN` role. Custom roles cannot contain user, invitation, or role administration permissions; `SUPER_ADMIN` cannot be granted through user or invitation APIs. System roles are immutable and cannot be deleted. User role/status changes and role permission updates increment token versions, invalidating older access tokens. The last active Super Admin and the protected bootstrap account cannot be removed or disabled.

All responses use the common `{ "success", "message", "data", "timestamp", "path", "traceId" }` envelope. Errors use `success: false` and an `error` object with `code`, `message`, and optional `fieldErrors`. Validation errors return HTTP 400, unauthenticated requests HTTP 401, forbidden requests HTTP 403, duplicates or protected operations HTTP 409, and missing records HTTP 404. Page results contain `content`, `page`, `size`, `totalElements`, `totalPages`, `first`, and `last`.

| Method and path | Request / behavior |
|---|---|
| `GET /api/v1/admin/users?search=&roleId=&status=&page=0&size=20` | Search name/email; optional role ID and `INVITED`, `ACTIVE`, `SUSPENDED`, or `DEACTIVATED` filter. |
| `GET /api/v1/admin/users/{id}` | Returns profile, role names, effective permissions, verification and last-login dates. |
| `PATCH /api/v1/admin/users/{id}` | `{"fullName":"Jane Example","email":"jane@example.org"}`. Changing email clears verification. |
| `PATCH /api/v1/admin/users/{id}/roles` | `{"roleIds":[2,3]}`. Requires at least one existing role; cannot grant `SUPER_ADMIN`. |
| `PATCH /api/v1/admin/users/{id}/status` | `{"status":"SUSPENDED"}` (or `ACTIVE`, `DEACTIVATED`). `INVITED` accounts activate only by accepting their invitation. |
| `DELETE /api/v1/admin/users/{id}` | Permanently removes a permitted user; audit records remain independent of user deletion. |
| `POST /api/v1/admin/invitations` | `{"fullName":"Jane Example","email":"jane@example.org","roleIds":[2]}`. Creates a pending account and emails the activation link. |
| `GET /api/v1/admin/invitations?status=PENDING&page=0&size=20` | Lists all or filters by `PENDING`, `ACCEPTED`, `EXPIRED`, `REVOKED`. |
| `POST /api/v1/admin/invitations/{id}/resend` | Revokes the prior token and creates a fresh invitation; delivery state is included in the response. |
| `POST /api/v1/admin/invitations/{id}/revoke` | Invalidates the token and deactivates the invited account. |
| `POST /api/v1/auth/invitations/validate` | Public request `{"token":"..."}`; returns invited name, email, assigned roles, and expiration. |
| `POST /api/v1/auth/invitations/accept` | Public request `{"token":"...","password":"...","confirmPassword":"..."}`. Password must be 12-128 characters with upper/lowercase, digit, and special character. |
| `GET /api/v1/admin/roles` | Lists system/custom roles with permissions and assigned-user counts. |
| `POST /api/v1/admin/roles` | `{"name":"MEDIA_EDITOR","description":"Manages media","permissions":["GALLERY_VIEW","GALLERY_CREATE"]}`. |
| `GET /api/v1/admin/roles/{id}` | Returns role permissions and assigned users. |
| `PUT /api/v1/admin/roles/{id}` | Same shape as role creation; updates a custom role only. |
| `DELETE /api/v1/admin/roles/{id}` | Deletes only an unused custom role. |
| `GET /api/v1/admin/permissions` | Lists the seeded permission catalog. |

Invitation tokens are cryptographically random, stored only as SHA-256 hashes, single-use, and expire after `INVITATION_EXPIRATION_HOURS` (24 by default). Invitation email delivery uses the configured `FRONTEND_BASE_URL` and is queued durably with status `PENDING`; the invitation status is updated when SMTP accepts the message or a delivery attempt fails. Failed notifications can be retried by a Super Admin, and an invitation resend invalidates/cancels pending messages containing the prior activation link. The invited account is created in `INVITED` state and has no usable password until atomic token acceptance. `invitation_roles` determines the roles on activation; no activation request can supply or alter roles.

Validation rules: invitation names are required (max 200 characters), emails must be valid (max 150), and at least one existing non-`SUPER_ADMIN` role ID is required. User update names/emails use the same limits; role updates require at least one existing role ID. Custom role names are 3-50 characters and normalize to uppercase with underscores; role requests require at least one known permission and reject administrative user/invitation/role permissions. User lists cap page size at 100. Duplicate emails, protected-account changes, last-Super-Admin removal, system-role changes, and deletion of roles still assigned to users or invitations return HTTP 409.

## Admin Dashboard

Dashboard endpoints use the `/api/v1/admin/dashboard` prefix. `GET /statistics` requires `DASHBOARD_VIEW`; returned metrics are permission-filtered. For Super Admins with `USER_VIEW`, the response includes actual `totalAdministrativeUsers`, `totalActiveUsers`, and `totalSuspendedUsers` counts. `totalPendingInvitations` is included only with `USER_INVITE` and counts unexpired `PENDING` invitations. Metrics that cannot yet be computed are listed in `unavailableMetrics`; they are not returned as zero or estimated values.

| Method and path | Permission | Contract |
|---|---|---|
| `GET /api/v1/admin/dashboard/statistics` | `DASHBOARD_VIEW` | Returns `{ "statistics": { ... }, "unavailableMetrics": [...] }` inside the standard response envelope. |
| `GET /api/v1/admin/dashboard/orders/monthly?from=2026-01-01&to=2026-12-01` | `ORDER_VIEW` | Monthly orders; date bounds are ISO dates. Returns `501 DEPENDENCY_NOT_IMPLEMENTED` until Orders exists. |
| `GET /api/v1/admin/dashboard/revenue/monthly?from=2026-01-01&to=2026-12-01` | `PAYMENT_VERIFY` | Monthly verified revenue; returns 501 until payment/order schemas exist. |
| `GET /api/v1/admin/dashboard/books/by-category` | `BOOK_VIEW` and `BOOK_CATEGORY_VIEW` | Returns 501 until Books and Book Categories exist. |
| `GET /api/v1/admin/dashboard/orders/by-status` | `ORDER_VIEW` | Returns 501 until Orders exists. |
| `GET /api/v1/admin/dashboard/orders/recent?limit=10` | `ORDER_VIEW` | Returns 501 until Orders exists. |
| `GET /api/v1/admin/dashboard/activities/recent?fromDate=2026-01-01T00:00:00Z&toDate=2026-02-01T00:00:00Z&page=0&size=20` | `USER_VIEW` | Returns paginated audit activity without sensitive audit detail payloads. Date range is `[fromDate, toDate)`. |

Book, category, order, payment, devotion, sermon, and gallery statistics are permission-filtered. The dashboard returns actual `totalGalleryCategories` and `totalGalleryImages` counts to users with `GALLERY_VIEW`. Other statistic names include total books/available stock/categories, total/pending/completed orders, verified sales revenue, published devotions, published YouTube sermons, monthly order/revenue series, distributions, and recent orders. Attempts to access endpoints without the required permission are rejected by Spring Security with HTTP 403.

## Email Notification and eBook Delivery

The module reuses the established `SmtpEmailService`, `JavaMailSender`, Thymeleaf templates, and SMTP configuration. `EmailService` now persists encrypted email payloads to the outbox rather than sending from request/event code. A scheduled worker claims queued records, submits email asynchronously, retries failures with capped exponential backoff, and records the outcome. Outbox rows are created in the same transaction as invitation, password reset, order, payment, or cancellation changes; rolled-back business operations therefore do not leave sendable messages.

Migration `V9__create_persistent_email_delivery.sql` creates:

| Table | Relationship / purpose |
|---|---|
| `email_delivery_logs` | Durable outbox and delivery history; optional restrictive relation to `orders`, optional relation to `user_invitations`; unique idempotency key prevents duplicate queueing. |
| `ebook_download_tokens` | Stores only a hash of each short-lived eBook token; relates to `orders` and `order_items` with delete-restricting foreign keys. |
| `order_items.ebook_file_path_snapshot` | Preserves the private eBook storage key purchased on the order; V9 backfills existing digital order items and book updates retain files while order snapshots reference them. |

The email templates are under `src/main/resources/templates/email/`: administrator invitation, account activation, password reset, order confirmation, payment verification, eBook delivery, and order cancellation. The order confirmation includes item snapshots, quantities, server-calculated total, payment status, and public-safe payment instructions. eBook files are attached only when their combined size is within `EMAIL_MAX_EBOOK_ATTACHMENT_BYTES`; otherwise the message contains per-file links that expire and have limited downloads. Links are bearer credentials: they are random, stored as hashes, tied to an eligible order item, validated against current order/payment entitlement at download, and never expose the private storage key.

### Protected API

All responses use the standard API response envelope. Delivery records expose notification type, recipient, order/invitation IDs, status, attempt count, timestamps, and a safe error code/message. The encrypted email payload, reset/invitation tokens, private file paths, and SMTP exception details are never returned.

| Method and path | Permission | Behavior |
|---|---|---|
| `GET /api/v1/admin/orders/{orderId}/email-deliveries?page=0&size=20` | `ORDER_VIEW` | Paginated email status/history for an existing order. |
| `GET /api/v1/admin/notifications?page=0&size=20` | `SUPER_ADMIN` | Paginated notification history. |
| `POST /api/v1/admin/notifications/{deliveryId}/retry` | `SUPER_ADMIN` | Requeues a failed notification; non-failed records return 409. Invalidated/expired invitation emails cannot be retried. |
| `POST /api/v1/admin/orders/{orderId}/ebook-delivery` | `PAYMENT_VERIFY` | Intentionally resends digital items for which the order currently grants entitlement; rejects if an eBook job is already pending/processing. |
| `GET {PUBLIC_API_BASE_URL}{app.api.base-path}/downloads/ebooks/{opaqueToken}` | Opaque expiring token | Downloads an entitled PDF/EPUB with `Content-Disposition: attachment`, `no-store`, and a configured download-count limit. |

Delivery statuses are `PENDING`, `PROCESSING`, `SMTP_ACCEPTED`, `FAILED`, and `CANCELLED`. `SMTP_ACCEPTED` means the configured SMTP server accepted the submission; it does **not** prove inbox delivery, reading, or absence of a later bounce. Automatic retries default to six attempts, starting at 60 seconds and capped at six hours. Manual retry is available for failed records. Idempotency suppresses duplicate queue records; SMTP itself does not provide exactly-once delivery, so an ambiguous network failure after SMTP acceptance may still result in a duplicate message on recovery.

Configure these values in the environment or deployment secret manager:

| Variable | Purpose / default |
|---|---|
| `EMAIL_OUTBOX_ENCRYPTION_KEY` | Required Base64-encoded random 32-byte AES key; encrypts queued templates and sensitive variables such as activation/reset URLs. Generate with `openssl rand -base64 32`. Keep it separate from `JWT_SECRET` and `ORDER_PAYMENT_DATA_ENCRYPTION_KEY`; retain it to process queued messages. |
| `EMAIL_DELIVERY_POLL_MILLISECONDS` | Delay between durable outbox polls; default `5000`. |
| `EMAIL_DELIVERY_BATCH_SIZE` | Maximum outbox rows claimed per poll; default `25`. |
| `EMAIL_DELIVERY_MAX_ATTEMPTS` | Automatic retry limit; default `6`. |
| `EMAIL_DELIVERY_RETRY_BASE_SECONDS` | Exponential retry base; default `60`. |
| `EMAIL_DELIVERY_MAX_RETRY_SECONDS` | Maximum retry delay; default `21600`. |
| `EMAIL_MAX_EBOOK_ATTACHMENT_BYTES` | Combined attachment threshold; default `15728640` (15 MiB). |
| `EBOOK_LINK_EXPIRATION_HOURS` | Download link lifetime; default `24`. |
| `EBOOK_LINK_MAX_DOWNLOADS` | Maximum successful downloads per link; default `5`. |
| `PUBLIC_API_BASE_URL` | Public HTTPS API origin used to construct secure download links; default is local development URL. |
| `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_FROM_ADDRESS` | SMTP connection and sender configuration. |

Apply migrations through the existing Flyway startup process. In production, use HTTPS and a real publicly reachable `PUBLIC_API_BASE_URL`, restrict secret access, and back up the email encryption key. Rotating that key without decrypting/re-encrypting queued payloads makes pending messages unreadable. SMTP accepted status is operational tracking only; no bounce/webhook provider integration is configured by this module.
