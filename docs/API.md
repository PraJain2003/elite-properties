# API reference

Base URL: `http://localhost:4000` locally. All bodies are JSON unless noted. Protected routes need `Authorization: Bearer <accessToken>`.

Errors: `{ "success": false, "message": "...", "code": "INVALID_INPUT", "fields": { "email": "..." } }`
Status codes: 400 invalid input, 401 not signed in, 403 not allowed, 404 not found, 409 conflict or stale version, 429 too many attempts.

## Public

| Method | Path | Notes |
| --- | --- | --- |
| GET | `/api/health` | liveness check |
| GET | `/api/products/list` | query: `search, location, type (comma list), availability (buy/sale/rent), minPrice, maxPrice, bedrooms, bathrooms, amenities (comma list), sort (newest/price-low/price-high/beds), page, limit (max 100, default 12)`. Returns `{ property[], pagination }` |
| GET | `/api/products/single/{id}` | one active listing |
| GET | `/api/images/{id}` | uploaded photo bytes |
| POST | `/api/forms/submit` | `{ name, email, phone?, message, propertyId? }` creates an enquiry |
| POST | `/api/appointments/schedule` | `{ propertyId, date (YYYY-MM-DD), time (09:00,10:00,11:00,14:00,15:00,16:00), name, email, phone, message? }` |

## Account

| Method | Path | Notes |
| --- | --- | --- |
| POST | `/api/users/register` | `{ name, email, password (8-72) }` returns `{ token, user }` and sets the cookie |
| POST | `/api/users/login` | `{ email, password, rememberMe? }` |
| POST | `/api/users/refresh` | uses the cookie, returns a new token |
| POST | `/api/users/logout` | revokes the refresh token |
| GET / PUT | `/api/users/me` | profile; PUT accepts `name`, or `currentPassword` + `newPassword` |
| POST | `/api/users/forgot` | `{ email }` (always answers success) |
| POST | `/api/users/reset/{token}` | `{ password }` |

## Signed-in members

| Method | Path | Notes |
| --- | --- | --- |
| POST | `/api/user/properties` | multipart form: listing fields + up to 4 `images` files. Status becomes `pending`. |
| GET | `/api/user/properties` | your listings |
| GET / PUT / DELETE | `/api/user/properties/{id}` | read, edit (goes back to pending), remove |
| GET | `/api/appointments/user` | your visits, with `statusCounts` and `upcomingCount` |
| PUT | `/api/appointments/cancel/{id}` | `{ reason?, expectedVersion? }` |
| GET | `/api/forms/mine` | your enquiries |
| GET | `/api/favourites` | saved properties |
| PUT / DELETE | `/api/favourites/{propertyId}` | save, unsave |

## Admin (role `ADMIN`)

| Method | Path | Notes |
| --- | --- | --- |
| POST | `/api/users/admin`, `/admin/refresh`, `/admin/logout` | admin sign-in session |
| GET | `/api/admin/session`, `/api/admin/stats/overview` | identity and dashboard numbers |
| POST | `/api/products/add`, `/update`, `/remove` | multipart add and update (fields plus `image1`..`image4`), JSON remove `{ id, expectedVersion }` |
| GET | `/api/admin/properties`, `/properties/pending`, `/properties/{id}` | all statuses, review queue, detail |
| PUT | `/api/admin/properties/{id}/approve` and `/reject` | `{ expectedVersion, reason }` (reason required for reject) |
| POST | `/api/admin/properties/bulk-approve`, `bulk-reject`, `bulk-delete` | `{ propertyIds, expectedVersions, reason? }` |
| GET | `/api/admin/users`, `/users/{id}` | list (search, status, sort) and detail |
| PUT | `/api/admin/users/{id}/suspend`, `/ban`, `/unban` | `{ expectedVersion, reason, days? }` |
| DELETE | `/api/admin/users/{id}` | marks the account deleted |
| POST | `/api/admin/users/bulk-suspend`, `bulk-ban` | `{ userIds, expectedVersions, reason, days? }` |
| GET | `/api/admin/appointments`, `/appointments/{id}` | list and detail |
| PUT | `/api/admin/appointments/status` | `{ appointmentId, status, reason?, expectedVersion }` (pending→confirmed/cancelled, confirmed→completed/cancelled) |
| PUT | `/api/appointments/update-meeting` | `{ appointmentId, meetingLink (https), expectedVersion }` |
| GET / PUT | `/api/admin/leads`, `/leads/{id}` | enquiries; PUT `{ status (new/in_progress/resolved), adminNote, expectedVersion }` |
| GET | `/api/admin/activity-logs` | filters: `action, targetType, targetId, actorType, actorEmail, search, startDate, endDate, page, limit` |
| GET | `/api/admin/activity-logs/export` | CSV (max 10,000 rows) with `X-Export-Total` and `X-Export-Truncated` headers |
