# Architecture

```
 Browser
   ├── Website (React, Vercel)  ──┐
   └── Admin   (React, Vercel)  ──┤  HTTPS + JSON, Bearer access token, httpOnly refresh cookie
                                  ▼
                        Spring Boot API (Render)
                  Controller → Service → Repository → Entity
                                  │
                                  ▼
                              MySQL 8
```

## Backend layers

| Package | Responsibility |
| --- | --- |
| `controller` | HTTP only: read the request, call one service, return JSON. No business rules. |
| `service` | Business rules, validation, transactions, activity logging. |
| `repository` | Spring Data JPA interfaces and query specifications. |
| `entity` | JPA classes that map to MySQL tables. |
| `dto` | Response shapes (no password hashes or internal fields leave the API). |
| `security` | JWT creation and checking, request filter, cookies, account rules. |
| `config` | Security rules and CORS, start-up data (admin account, demo listings). |
| `exception` | One error format: `{ success:false, message, code, fields }`. |

## Database tables

| Table | Holds |
| --- | --- |
| `users` | accounts, role (`USER`/`ADMIN`), status (`active`/`suspended`/`banned`/`deleted`) |
| `properties` | listings: price, beds, baths, area, type, purpose (`sale`/`rent`), status, owner |
| `property_amenities` | amenity names per listing |
| `property_images`, `property_image_data` | photo records (URL or uploaded bytes). Bytes are in a separate table so listing queries stay fast. |
| `enquiries` | contact and property enquiries (the admin panel calls them "leads") |
| `appointments` | visit requests with date, one-hour slot, status, meeting link |
| `favourites` | saved properties per user |
| `activity_logs` | append-only audit trail |
| `refresh_tokens`, `password_reset_tokens` | hashed session and reset tokens |

IDs are 24-character hex strings, so the React apps keep their existing ID checks. Each table has a `version` column for optimistic locking: if two admins edit the same record, the second gets a clear "changed by someone else" error instead of overwriting.

## Sign-in flow

1. `POST /api/users/login` returns a 15-minute access token (kept by the website) and sets a refresh cookie (httpOnly, not readable by scripts).
2. Every API call sends `Authorization: Bearer <token>`.
3. On a 401 the client calls `POST /api/users/refresh`. The cookie is exchanged for a new access token and the refresh token is rotated.
4. Admins use separate endpoints and a separate cookie (`/api/users/admin...`), so a user session never grants admin access.

## Listing lifecycle

`pending` (member submitted) → `active` (approved, public) → `archived` (removed from public view, bookings kept). `rejected` keeps the reason. Admin-created listings start as `active`. Market state (`available`, `sold`, `rented`) is separate from review status.

## Activity logs

`ActivityLogService` is called from the other services after each important action. It writes in its own transaction and swallows its own errors, so a logging problem can never break the action being logged.
