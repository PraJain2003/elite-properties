# Deploying Elite Properties

Three services: **managed MySQL**, the **Java API** (Render), and two **Vercel** projects (website and admin).
Deploy in this order, because each step needs a URL from the one before.

## Environment variables

### API (Render service `elite-properties-api`)

| Variable | Required | Example / notes |
| --- | --- | --- |
| `DB_URL` | yes | `jdbc:mysql://HOST:PORT/DBNAME?sslMode=REQUIRED&serverTimezone=UTC` |
| `DB_USERNAME`, `DB_PASSWORD` | yes | from your MySQL provider |
| `JWT_SECRET` | yes | 32+ characters. Render can generate it (`render.yaml` does). Changing it signs everyone out. |
| `ADMIN_EMAIL`, `ADMIN_PASSWORD` | yes (first start) | creates the first admin account if it does not exist. Password: 8+ characters, use a strong one. |
| `CORS_ORIGINS` | yes | the website and admin origins, comma separated, no trailing slash |
| `WEBSITE_URL` | yes | website origin; used in password-reset links and demo image URLs |
| `PUBLIC_API_URL` | yes | the API's own public URL; used to build uploaded-photo URLs |
| `COOKIE_SECURE` | yes | `true` in production |
| `COOKIE_SAMESITE` | yes | `None` when website and API are on different domains |
| `SEED_DEMO_DATA` | no | `true` adds 7 sample listings on an empty database. Use `false` for real data. |
| `DDL_AUTO` | no | `update` (default) creates and extends tables automatically |
| `PORT` | no | Render sets it |

### Website (Vercel project, root directory `frontend`)

| Variable | Value |
| --- | --- |
| `VITE_API_BASE_URL` | the API URL, no trailing slash, e.g. `https://elite-properties-api.onrender.com` |
| `SITE_URL` | optional, the website URL for the sitemap |

### Admin (Vercel project, root directory `admin`)

| Variable | Value |
| --- | --- |
| `VITE_API_URL` | the API URL, no trailing slash |

## Steps

1. **MySQL (free: TiDB Cloud Starter).** Sign up at tidbcloud.com (no credit card), create a **Starter** instance, click **Connect**, choose *General*/*Java*, and create a password. Note host, port (4000), user and password. Create a database named `elite_properties` (SQL editor: `CREATE DATABASE elite_properties;`). JDBC URL: `jdbc:mysql://HOST:4000/elite_properties?sslMode=VERIFY_IDENTITY&serverTimezone=UTC`. Any other managed MySQL works the same way. Aiven's free MySQL plan has been retired, and Render has no MySQL.
2. **API on Render.** New, Blueprint, pick this repository (`render.yaml` is at the root). Fill the variables marked `sync: false`. For `CORS_ORIGINS`, `WEBSITE_URL` and `PUBLIC_API_URL`, enter the URLs you expect (you can edit them after step 3). Wait for the first deploy, then open `https://<api>/api/health`; it should return `{"success":true,"status":"ok"}`. The first start creates all tables and the admin account.
3. **Website on Vercel.** New project, import the repository, root directory `frontend`, framework Vite, set `VITE_API_BASE_URL`. `frontend/vercel.json` already configures SPA routing.
4. **Admin on Vercel.** New project, same repository, root directory `admin`, set `VITE_API_URL`.
5. **Back on Render:** set `CORS_ORIGINS` to both Vercel origins, `WEBSITE_URL` to the website, `PUBLIC_API_URL` to the API URL, then redeploy.
6. **Check:** open the website, see listings; sign up; open a property and send an enquiry; sign in to the admin with `ADMIN_EMAIL`/`ADMIN_PASSWORD`.

## Notes

- **Cookies.** Sign-in sessions use an httpOnly refresh cookie. With the website and API on different domains the cookie is third-party. Chrome and Firefox accept it with `SameSite=None; Secure`; Safari may block it, so those users must sign in again after the 15-minute access token expires. Putting the API on a subdomain of your own domain (for example `api.yourdomain.com` beside `www.yourdomain.com`) avoids this.
- **Render free plan** sleeps after 15 minutes idle; the first request then takes about a minute. It has 512 MB RAM, which is tight for Spring Boot; if the service restarts or runs out of memory, use the Starter plan.
- **TiDB Cloud Starter** pauses compute when idle and has a monthly free quota (5 GiB storage); this is plenty for a demo.
- **Photos** uploaded in the admin or member form are stored in MySQL (`property_image_data`), so they survive redeploys. Keep photos under 5 MB each, 4 per listing.
- **Password reset emails** are not sent (no mail provider is configured). The reset link is written to the API log. Connect an email provider before relying on this in production.
- Never commit `.env.local` files. They are git-ignored.

## Railway

The project also runs on Railway (one project, three services from the same repository).

| Service | Root Directory | Build | Variables |
| --- | --- | --- | --- |
| API | `/backend` | Dockerfile (`backend/Dockerfile`) | the API variables above. Railway sets `PORT`. |
| Website | `/` | as it is set up now | `VITE_API_BASE_URL` = API URL |
| Admin | `/` (repo root, so `shared/` is included) | variable `RAILWAY_DOCKERFILE_PATH=admin/Dockerfile` | `VITE_API_URL` = API URL |

Generate a public domain for each service (Settings, Networking). Then put the website and admin URLs in the API's `CORS_ORIGINS`.

**Keep the API and the database in the same region.** Every database query is a network round trip, so an API in the US with a database in Singapore adds about a quarter of a second per query.
