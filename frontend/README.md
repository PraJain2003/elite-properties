# Elite Properties website

The public site: live listings, search, property pages, enquiries, visit requests, favourites and the member dashboard.

```sh
cp .env.example .env.local     # VITE_API_BASE_URL=http://localhost:4000
npm ci
npm run dev                    # http://localhost:5173
npm test
npm run build                  # production build in dist/
```

Deploy on Vercel with root directory `frontend`. `vercel.json` handles single-page routing. See [../docs/DEPLOYMENT.md](../docs/DEPLOYMENT.md).
