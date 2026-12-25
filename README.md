# BNMIT Smart Cafe

**Order Smart. Skip the Queue. Save Time.**

A full-stack **Java + Spring Boot** web application built for **B.N.M. Institute of Technology (BNMIT), Bengaluru** to modernize college cafe ordering, advance pre-ordering, pickup slot capacity management, concurrency-safe token generation, real-time order tracking, customer support, and sales analytics.

---

## Developer / Agent Quick Reference (Project Blueprint)

This README also serves as the **living implementation reference** for the project:

- **Project Root:** `c:\Users\anshb\OneDrive\Documents\IDE\Cafe\bnmit-smart-cafe`
- **Stack:** Java 25, Spring Boot 3.5.16, Thymeleaf, Bootstrap 5, Vanilla JS (zero-dependency STOMP-over-WebSocket client + inline SVG charts), Spring Data JPA / Hibernate, Spring Security 6, MySQL 8+ (with default zero-config H2 MySQL-mode dev database), ZXing QR Codes, Maven Wrapper (`mvnw.cmd` / `mvnw`).
- **Timezone (`BR-11`):** Every timestamp, menu activation window, pickup slot, and deadline strictly uses `Asia/Kolkata` via `CafeClockService`.
- **No Lombok:** Explicit constructors, getters, and setters across all entities and DTOs for clean Java 25 compilation.
- **No external image dependencies:** Crisp bundled SVG artwork for menu items & categories under `src/main/resources/static/images/` plus server-generated PNG QR codes via ZXing (`/api/tokens/{orderId}/qr`).

### Configured Menus (Custom Campus Spec)

| Menu | Code | Cuisine / Contents | Default Timing (IST) | Token Prefix | Availability Rule |
|---|---|---|---|---|---|
| **Morning** | `MORNING` | **South Indian Cuisine** (Idli Vada, Masala Dosa, Plain Dosa, Set Dosa, Rava Idli, Khara Bath, Kesari Bath, Chow Chow Bath, Pongal, Poori Sagu, Mangalore Buns, Maddur Vada, Filter Coffee, Strong Tea, Badam Milk) | `08:00 AM – 11:30 AM` | `M` | Active during Morning hours; pre-orderable for upcoming/next-day Morning slots |
| **Lunch** | `LUNCH` | **Chinese + North Indian + Simple South Indian** (Veg Fried Rice, Schezwan Fried Rice, Hakka Noodles, Gobi Manchurian, Paneer Chilli, Spring Rolls; Paneer Butter Masala & Roti, Dal Tadka & Jeera Rice, Chole Bhature, Rajma Chawal, Aloo Paratha, Veg Biryani, Veg Kadhai & Naan; Curd Rice, Lemon Rice, Puliyogare, Bisi Bele Bath, Tomato Rice, Mini Meals) | `12:00 PM – 03:00 PM` | `L` | Active during Lunch hours; pre-orderable for upcoming/next-day Lunch slots |
| **Snacks** | `SNACKS` | **Always Available** (Samosa, Veg Puff, Paneer Puff, Aloo Bonda, Bread Pakora, Masala Puri, Pani Puri, Bun Butter Jam, Veg Cutlet, Masala Maggi, Cheese Grilled Sandwich, French Fries, Masala Chai, Cold Coffee, Fresh Lime Soda, Lemon Iced Tea, Mango Milkshake, Bottled Water) | `08:00 AM – 06:00 PM` (flagged `alwaysAvailable = true`) | `S` | **Always available** — visible & eligible for ordering across **every** active/upcoming slot (Morning, Lunch, & Afternoon/Evening Snacks slots!) |

> **Important (`FR-02`):** Menu visibility and order eligibility are strictly separated. Students can always browse all three menus and schedule future pre-orders (e.g., ordering Lunch at 9:30 AM for 1:00 PM pickup, or next-day Morning/Lunch after hours).

---

## Core Architecture

```text
bnmit-smart-cafe/
├── pom.xml
├── mvnw / mvnw.cmd
├── .mvn/wrapper/maven-wrapper.properties
├── README.md
└── src/
    ├── main/
    │   ├── java/com/bnmit/cafe/
    │   │   ├── BnmitSmartCafeApplication.java
    │   │   ├── config/          # WebSocket STOMP, CafeClock, DataSeeder, Async/Scheduling
    │   │   ├── security/        # Spring Security filter chain, UserDetailsService, login handler
    │   │   ├── model/           # JPA entities matching PRD Section 8.1 + enums
    │   │   ├── repository/      # Spring Data JPA repositories (incl. PESSIMISTIC_WRITE slot lock)
    │   │   ├── dto/             # Typed request/response DTOs
    │   │   ├── service/         # Order, Slot, Token, Menu, Cart, Support, Analytics, QR, Notification
    │   │   ├── controller/      # MVC page controllers + /api/** REST controllers
    │   │   └── exception/       # Custom exceptions + @RestControllerAdvice handler
    │   └── resources/
    │       ├── application.properties          # Default H2 (MySQL compatibility mode)
    │       ├── application-mysql.properties    # MySQL 8+ production profile
    │       ├── schema-mysql.sql                # Reference MySQL DDL script
    │       ├── templates/                      # Thymeleaf views (public, student, staff, admin, fragments)
    │       └── static/                         # CSS theme, modular JS (WS + charts), SVG assets
    └── test/
        └── java/com/bnmit/cafe/                # Unit, concurrency & Spring Security integration tests
```

---

## Demo Accounts (Seeded Automatically)

| Role | Email / Username | Password | Details |
|---|---|---|---|
| **Student** | `arjun@bnmit.in` | `Student@123` | Arjun Rao (`1BG23CS015`, CSE) |
| **Student** | `priya@bnmit.in` | `Student@123` | Priya Nair (`1BG23EC042`, ECE) |
| **Cafe Staff** | `ravi.staff@bnmit.in` (or `staff1`) | `Staff@123` | Ravi Kumar (`BNM-STF-001`, Counter & Kitchen) |
| **Cafe Staff** | `meena.staff@bnmit.in` (or `staff2`) | `Staff@123` | Meena Devi (`BNM-STF-002`, Kitchen Support) |
| **Admin** | `admin@bnmit.in` (or `admin`) | `Admin@123` | BNMIT Cafe Administrator (`BNM-ADM-001`) |

New students can register directly at `/register` and verify their college email via the generated in-app verification link, **or** click **Continue with Gmail (Demo)** on `/login` or `/register` to instantly create/sign into a verified `STUDENT` account using any `@gmail.com` address (no Google password required). Staff and Admin emails are blocked from Gmail demo sign-in for security.

> **Enabling real Google OAuth2 later:** Add `spring-boot-starter-oauth2-client`, register an OAuth 2.0 Client ID in Google Cloud Console with redirect URI `https://<your-domain>/login/oauth2/code/google`, and configure `GOOGLE_CLIENT_ID` / `GOOGLE_CLIENT_SECRET` as Vercel environment variables.

---

## Deploying to Vercel (Container Image Runtime)

This repository includes [Dockerfile.vercel](Dockerfile.vercel) (multi-stage Java 25 Maven build → slim `eclipse-temurin:25-jre-alpine` runtime listening on `$PORT` / port `80`).

- **Environment note:** On Vercel Functions, containers are stateless and scale to zero after idle periods. The Docker command defaults to H2 in-memory mode (`jdbc:h2:mem:bnmit_cafe`) with full seeded demo data so the live site works zero-config. To persist live orders across cold starts, attach an external MySQL database (or Neon Postgres) and override `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, and `SPRING_DATASOURCE_PASSWORD` in Vercel Project Settings.
- **Reverse proxy headers:** `server.forward-headers-strategy=framework` is enabled in `application.properties` so HTTPS redirects, CSRF cookies, and session cookies work seamlessly behind Vercel's edge proxy.

---

## How to Run Locally

### Option 1: Zero-Config Instant Run (Embedded H2 in MySQL Mode)
No database installation required! Data persists inside `./data/bnmit_cafe.mv.db`.

**Windows (PowerShell or CMD):**
```powershell
cd "c:\Users\anshb\OneDrive\Documents\IDE\Cafe\bnmit-smart-cafe"
.\mvnw.cmd spring-boot:run
```

**Linux / macOS:**
```bash
./mvnw spring-boot:run
```

Open **http://localhost:8080** in your browser.
- H2 Console (dev only): **http://localhost:8080/h2-console** (JDBC URL: `jdbc:h2:file:./data/bnmit_cafe`, user: `sa`, blank password).

### Option 2: Run with MySQL 8+
1. Start your MySQL server (8.0+).
2. Optionally execute `src/main/resources/schema-mysql.sql` (Hibernate also creates/updates missing tables automatically with `createDatabaseIfNotExist=true`).
3. Run with the `mysql` profile:
```powershell
$env:MYSQL_USER="root"
$env:MYSQL_PASSWORD="your_password"
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=mysql"
```

### Build Executable JAR & Run Tests
```powershell
.\mvnw.cmd clean test package
java -jar target\bnmit-smart-cafe-1.0.0.jar
```

---

## Business Rules Enforced (BR-01 to BR-12)

| Rule | Implementation |
|---|---|
| **BR-01** | Unavailable/discontinued items are rejected in both cart updates and checkout validation. |
| **BR-02** | Slots past `order_deadline` (IST) are locked on the backend (`SlotUnavailableException`). |
| **BR-03** | Slots with `reserved_count >= capacity` reject checkout with HTTP 409. |
| **BR-04** | Per-slot sequential tokens (`M001`, `L001`, `S001`, …) with DB unique constraint `uk_token_slot_number`. |
| **BR-05** | Ownership enforced in `OrderService` and `SupportService`; students can never inspect/cancel other students' records. |
| **BR-06** | Only `ROLE_STAFF` / `ROLE_ADMIN` can accept, reject, prepare, mark ready, or mark collected orders. |
| **BR-07** | Only `ROLE_ADMIN` can modify menus, timings, food catalog, slots, accounts, and settings. |
| **BR-08** | Pre-orders validate menu-to-slot compatibility (Morning items → Morning slots; Lunch items → Lunch slots; **Always-Available Snacks → any slot**). |
| **BR-09** | Cancelled/rejected orders cannot transition to preparing/ready/collected. |
| **BR-10** | Cart checkout ignores client prices/totals and recomputes `OrderItem.unitPriceSnapshot` & `Order.totalAmount` from the database. |
| **BR-11** | All scheduling, order timestamps, and deadlines use `Asia/Kolkata`. |
| **BR-12** | `TimeSlotRepository.findByIdForUpdate` acquires a `PESSIMISTIC_WRITE` row lock inside `@Transactional` during slot capacity reservation and token allocation. Cancelled orders release capacity (before deadline) without ever reassigning cancelled token numbers. |

---

## Real-Time Updates (WebSocket STOMP)

- **Endpoint:** `/ws` (native WebSocket STOMP protocol with automatic polling fallback in `static/js/ws-client.js`).
- **Topics:**
  - `/topic/staff/orders` — live incoming orders & status changes for Cafe Staff / Admin dashboards.
  - `/topic/admin/stats` — live analytics refresh triggers.
  - `/topic/menu/availability` — instant menu/item availability updates pushed to Student menus.
  - `/topic/orders/{studentId}` — live order status transitions pushed to the specific student without page refresh.
  - `/topic/notifications/{userId}` — real-time in-app notification bell updates.

---

## Key REST API Endpoints

### Public
- `GET /api/public/menus` — Live menus with current IST status (`ACTIVE`, `ALWAYS_AVAILABLE`, `UPCOMING`, `CLOSED`) and food items.
- `GET /api/public/health` — Service health and current IST timestamp.

### Student (`ROLE_STUDENT`)
- `GET /api/student/menus` — Menus, items, categories, current IST state.
- `GET /api/student/slots?date=YYYY-MM-DD&menuCode=...` — Eligible pickup slots & live remaining capacity.
- `GET /api/student/cart`, `POST /api/student/cart/items`, `PUT /api/student/cart/items/{foodId}`, `DELETE /api/student/cart/items/{foodId}` — Persistent shopping cart.
- `POST /api/student/orders` — Transaction-safe checkout, slot reservation, payment record, token + QR generation.
- `GET /api/student/orders`, `GET /api/student/orders/{orderId}`, `POST /api/student/orders/{orderId}/cancel`.
- `GET /api/student/tokens/{orderId}/qr` — Real ZXing QR PNG image for pickup token.
- `GET /api/student/tickets`, `POST /api/student/tickets`, `POST /api/student/tickets/{ticketId}/messages`.
- `GET /api/student/notifications`, `POST /api/student/notifications/{id}/read`, `POST /api/student/notifications/read-all`.

### Cafe Staff (`ROLE_STAFF`, `ROLE_ADMIN`)
- `GET /api/staff/dashboard` — Today's metrics & grouped active/upcoming orders.
- `GET /api/staff/orders/verify?token=L001&date=YYYY-MM-DD` — Instant token / QR payload verification.
- `POST /api/staff/orders/{orderId}/status` — Transition order (`ACCEPTED`, `REJECTED`, `PREPARING`, `READY_FOR_PICKUP`, `COLLECTED`).
- `PATCH /api/staff/items/{foodId}/availability` — Quick out-of-stock toggle pushed live to students.
- `GET /api/staff/tickets`, `POST /api/staff/tickets/{ticketId}/reply`, `PATCH /api/staff/tickets/{ticketId}/status`.

### Administrator (`ROLE_ADMIN`)
- `GET /api/admin/analytics?days=7` — Revenue, order volume, collection rate, popular items, menu split, slot utilization.
- `GET / POST / PUT / DELETE /api/admin/items` — Full food catalog management.
- `GET / PUT /api/admin/menus` & `POST /api/admin/menus` — Dynamic menu schedules, `alwaysAvailable` flag, day configuration, item assignment.
- `GET / POST / PUT /api/admin/slots` & `POST /api/admin/slots/generate` — Pickup slot capacity, deadline & bulk day generation.
- `GET /api/admin/users`, `POST /api/admin/staff`, `PATCH /api/admin/users/{userId}/status` — Account management.
- `GET / PUT /api/admin/settings` — Operating hours, deadlines, cancellation cutoff rules.
- `GET /api/admin/orders/export` — CSV sales & orders export.

---

## Testing Checklist

Run `.\mvnw.cmd test` to verify:
1. Dynamic time-based menu status evaluation (`Asia/Kolkata`) across Morning (South Indian), Lunch (Chinese + North Indian + Simple South Indian), and Always-Available Snacks.
2. Transaction-safe **concurrent ordering** (multi-threaded test hitting a slot with limited capacity: zero duplicate tokens, exact capacity enforcement, monotonic non-reused tokens after cancellation).
3. Server-side price validation (ignoring tampered client amounts) & unavailable food rejection.
4. Role-based access control & student order isolation (`BR-05`, `BR-06`, `BR-07`).
5. Order lifecycle state machine & support ticket workflow.
6. End-to-end MVC + REST flow (registration, login, cart, pre-order, token QR generation, staff collection).

---

## Visual Theme
- **Primary:** Dark Navy `#0F2744`
- **Accent:** Warm Orange `#F97316`
- **Background:** Off-White `#F4F6FA`
- **Semantics:** Success `#16A34A`, Warning `#D97706`, Danger `#DC2626`
- Fully responsive across mobile, tablet (ideal for cafe counter staff!), and desktop.

---

## Future Roadmap
1. Real UPI / Razorpay payment gateway integration.
2. Email / WhatsApp push alerts for pickup reminders.
3. Multi-counter kitchen display screens (South Indian / Chinese / North Indian / Snacks counters).
4. Demand forecasting from historical slot utilization.
5. Student ratings, feedback, and raw-material inventory tracking.
