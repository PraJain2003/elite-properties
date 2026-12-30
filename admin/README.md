# Elite Properties admin

Desktop dashboard for administrators: listings and review queue, users, appointments, enquiries and activity logs.

```sh
cp .env.example .env.local     # leave VITE_API_URL blank locally; the dev server proxies /api
npm ci
npm run dev                    # http://localhost:5175
npm test
npm run build
```

Sign in with `ADMIN_EMAIL` and `ADMIN_PASSWORD` from the API's `.env.local`. Deploy on Vercel with root directory `admin` and `VITE_API_URL` set to the API address. See [../docs/DEPLOYMENT.md](../docs/DEPLOYMENT.md).
