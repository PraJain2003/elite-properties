# ELITE PROPERTIES

A real estate platform to buy and rent properties.

| Part | Folder | Stack |
| --- | --- | --- |
| Website | `frontend/` | React 18, Vite, TypeScript, Tailwind |
| Admin panel | `admin/` | React 19, Vite, TypeScript, Tailwind |
| API | `backend/` | Java 17, Spring Boot 3, Spring Security + JWT, Spring Data JPA / Hibernate |
| Database | MySQL 8 | tables are created by Hibernate on first start |

## Run it locally

You need Java 17+, Maven 3.9+, Node 22+ and a MySQL 8 server.

```bash
# 1. API (port 4000)
cd backend
cp .env.example .env.local        # then fill JWT_SECRET (openssl rand -hex 32), ADMIN_PASSWORD, and DB_* if needed
set -a; source .env.local; set +a
mvn spring-boot:run               # first start creates the tables, the admin account and sample listings

# 2. Website (port 5173)
cd ../frontend && cp .env.example .env.local && npm ci && npm run dev

# 3. Admin (port 5175)
cd ../admin && cp .env.example .env.local && npm ci && npm run dev
```

Sample accounts (when `SEED_DEMO_DATA=true`): user `demo@example.com` / `Demo12345!`; admin = `ADMIN_EMAIL` / `ADMIN_PASSWORD` from `backend/.env.local`.

## Tests and builds

```bash
cd backend  && mvn verify                 # API integration tests (in-memory H2, MySQL mode)
cd frontend && npm test && npm run build
cd admin    && npm test && npm run build
```

## Architecture (backend)

```
com.eliteproperties
  controller/   REST endpoints (Auth, Product, MemberProperty, Appointment, Form, Favourite, Admin, Image)
  service/      business rules (Auth, Property, Appointment, Enquiry, Admin, ActivityLog, Favourite)
  repository/   Spring Data JPA repositories
  entity/       JPA entities -> MySQL tables
  dto/          response and request shapes
  security/     JWT service, auth filter, cookies, account policy
  config/       SecurityConfig (roles, CORS), DataInitializer (admin + demo data)
  exception/    one JSON error format for every failure
```

Tables: `users`, `properties`, `property_amenities`, `property_images`, `property_image_data`, `enquiries`, `appointments`, `favourites`, `activity_logs`, `refresh_tokens`, `password_reset_tokens`.

## Main API endpoints

| Area | Endpoint |
| --- | --- |
| Public | `GET /api/products/list` (filters: `location, type, availability=buy\|rent, minPrice, maxPrice, bedrooms, bathrooms, amenities, sort=newest\|price-low\|price-high\|beds, page, limit`), `GET /api/products/single/{id}`, `POST /api/forms/submit`, `POST /api/appointments/schedule` |
| Account | `POST /api/users/register`, `/login`, `/refresh`, `/logout`, `/forgot`, `/reset/{token}`; `GET/PUT /api/users/me` |
| Member | `/api/user/properties` (submit and edit own listings), `/api/appointments/user`, `PUT /api/appointments/cancel/{id}`, `/api/favourites`, `GET /api/forms/mine` |
| Admin (ADMIN role) | `POST /api/users/admin`; `/api/admin/stats/overview`, `/properties`, `/properties/{id}/approve\|reject`, `/users`, `/appointments`, `/leads`, `/activity-logs`, `/activity-logs/export`; `POST /api/products/add\|update\|remove` |

Every error looks like `{ "success": false, "message": "...", "code": "...", "fields": { ... } }`.

## Activity logs

Every important action is recorded in `activity_logs` (who, what, which record, when, IP): sign-up, sign-in, failed admin sign-in, listing created, edited, approved, rejected, archived, enquiry sent, visit requested, confirmed or cancelled, and user suspend, ban, unban and delete. Admins browse and filter them under **Administration, Activity logs** and can download a CSV.

## Deployment

See [docs/DEPLOYMENT.md](docs/DEPLOYMENT.md).
