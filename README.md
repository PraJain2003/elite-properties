# ELITE PROPERTIES

**A modern real estate platform to buy and rent properties.** Visitors land straight on live listings, search and filter them, save favourites, send enquiries and book visits. Administrators review listings, manage users, answer enquiries and audit every action from a dedicated admin panel.

> Based on the open-source [BuildEstate](https://github.com/AAYUSH412/Real-Estate-Website) project (MIT). Elite Properties has a new blue-and-white design, a compact listings-first homepage, and a rewritten **Java Spring Boot + MySQL** backend.

## Overview

| | |
| --- | --- |
| **Website** `frontend/` | React 18, TypeScript, Vite, Tailwind CSS |
| **Admin panel** `admin/` | React 19, TypeScript, Vite, Tailwind CSS, TanStack Query |
| **API** `backend/` | Java 17, Spring Boot 3, Spring Security (JWT), Spring Data JPA / Hibernate |
| **Database** | MySQL 8 |
| **Hosting plan** | Vercel (website, admin), Render (API), managed MySQL |

## Features

**For visitors and members**
- Homepage with a compact search bar and the property grid straight away (no hero banner)
- Search by city or area, Buy or Rent, property type, minimum and maximum budget, bedrooms and bathrooms
- Sort by newest, price low to high, or price high to low
- Property details with photo gallery, description, amenities, and map link
- **Contact the agent** enquiry form and **Request a visit** booking (one-hour slots, no double booking)
- Register, sign in, sign out, edit profile, change password, reset password
- Dashboard: appointments, saved properties, enquiries and settings
- Save properties with the heart button
- Submit your own listing (photos included). It goes live after admin approval.

**For administrators**
- Dashboard statistics and a 7-day requests chart
- Add, edit and archive listings, with photo upload
- Approve or reject member submissions, one by one or in bulk
- Manage users: suspend, ban, unban and delete, with a reason
- Manage appointments (confirm, complete, cancel, add a meeting link) and enquiries
- **Activity logs**: who did what and when, with filters and CSV export

## Quick start

You need Java 17+, Maven 3.9+, Node 22+ and MySQL 8. Full instructions: [docs/SETUP.md](docs/SETUP.md).

```bash
# API on http://localhost:4000
cd backend
cp .env.example .env.local     # set JWT_SECRET (openssl rand -hex 32) and ADMIN_PASSWORD
set -a; source .env.local; set +a
mvn spring-boot:run

# Website on http://localhost:5173
cd frontend && cp .env.example .env.local && npm ci && npm run dev

# Admin on http://localhost:5175
cd admin && cp .env.example .env.local && npm ci && npm run dev
```

On first start the API creates all tables, the admin account, and (when `SEED_DEMO_DATA=true`) seven sample listings and a demo user `demo@example.com` / `Demo12345!`.

## Configuration

| Variable | Where | Meaning |
| --- | --- | --- |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | API | MySQL connection |
| `JWT_SECRET` | API | signs access tokens (32+ characters) |
| `ADMIN_EMAIL`, `ADMIN_PASSWORD` | API | first admin account |
| `CORS_ORIGINS` | API | allowed website and admin origins |
| `WEBSITE_URL`, `PUBLIC_API_URL` | API | used for links and photo URLs |
| `COOKIE_SECURE`, `COOKIE_SAMESITE` | API | `true` and `None` when deployed on separate domains |
| `SEED_DEMO_DATA` | API | sample listings on an empty database |
| `VITE_API_BASE_URL` | website | API address |
| `VITE_API_URL` | admin | API address (blank locally) |

Examples with every option are in `backend/.env.example`, `frontend/.env.example` and `admin/.env.example`.

## Project layout

```
backend/    Spring Boot API (controller, service, repository, entity, dto, security, config, exception)
frontend/   public website
admin/      admin panel
shared/     small shared TypeScript contracts used by both React apps
docs/       setup, architecture, API reference, deployment, troubleshooting
render.yaml deployment blueprint for the API
```

## Tests and builds

```bash
cd backend  && mvn verify                     # 9 API integration tests (H2 in MySQL mode)
cd frontend && npm test && npm run build
cd admin    && npm test && npm run build
```

## Documentation

- [Setup guide](docs/SETUP.md)
- [Architecture](docs/ARCHITECTURE.md)
- [API reference](docs/API.md)
- [Deployment](docs/DEPLOYMENT.md)
- [Troubleshooting](docs/TROUBLESHOOTING.md)
- [Security](SECURITY.md)

## License

MIT. See [LICENSE](LICENSE). Original work by Aayush Vaghela; Elite Properties changes by Pranjal Jain.
