# Troubleshooting

| Problem | Cause | Fix |
| --- | --- | --- |
| API stops with `JWT_SECRET must be set` | `JWT_SECRET` missing or shorter than 32 characters | Put `openssl rand -hex 32` output in `.env.local` and load it (`set -a; source .env.local; set +a`). |
| `Communications link failure` or `Access denied` on start | MySQL is not running, or `DB_*` is wrong | Start MySQL, then check `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`. |
| Maven says `release version 17 not supported` | Maven is using Java 11 | Set `JAVA_HOME` to a JDK 17 and run `mvn -v`. |
| Website shows "We could not load properties" | API is down or `VITE_API_BASE_URL` is wrong | Open `/api/health` on the API; fix the variable and restart `npm run dev`. |
| Browser console: CORS error | the page's origin is not in `CORS_ORIGINS` | Add the exact origin (no trailing slash) and restart the API. |
| Admin says "Invalid email or password" | wrong `ADMIN_PASSWORD`. It only applies when the admin account is first created. | Use the value in `backend/.env.local` from that first start. To reset, change the `password_hash` in MySQL, or delete the admin row and restart so it is recreated. |
| Signed out after 15 minutes on the deployed site | refresh cookie blocked (different domains, Safari) | Set `COOKIE_SECURE=true` and `COOKIE_SAMESITE=None`; best fix is the API on a subdomain of the site's domain. |
| Photo upload says "must be JPEG, PNG or WebP" | the file content is not a real image, whatever its name says | Export the photo again as JPEG, PNG or WebP, under 5 MB. |
| Listings missing after deploy | empty database and `SEED_DEMO_DATA=false` | Add listings in the admin, or set `SEED_DEMO_DATA=true` once on an empty database. |
| Render service takes a minute to answer | free plan sleeps when idle | Wait, or use a paid plan. |
| Local MySQL will not start in WSL | data folder is on a Windows drive | Keep the MySQL data directory in the Linux home folder. |
