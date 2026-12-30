# Security Policy

## Reporting a vulnerability

Please do not open a public issue for security problems. Use GitHub's **Report a vulnerability** option (Security tab of this repository), or contact the maintainer, Pranjal Jain, through the email on the GitHub profile `PraJain2003`.

Include what you found, steps to reproduce it, and the impact. Expect a first reply within 5 working days.

## What the project does for security

- Passwords are hashed with BCrypt (cost 12). They are never logged or returned by the API.
- Sign-in uses a 15-minute JWT access token plus a rotating refresh token in an httpOnly cookie. Only a SHA-256 hash of the refresh token is stored.
- Roles (`USER`, `ADMIN`) are checked on the server for every protected route. Suspended and banned accounts are blocked on each request.
- Repeated failed sign-ins are limited (10 per 15 minutes per email and IP).
- CORS only allows the origins listed in `CORS_ORIGINS`.
- Uploaded photos are accepted only when their first bytes match JPEG, PNG or WebP. Maximum 5 MB each, 4 per listing.
- Database access uses Spring Data JPA with bound parameters, so search text cannot inject SQL.
- Secrets live in environment variables. `.env.local` files are git-ignored.

## Before you go live

1. Set a strong, unique `JWT_SECRET` and `ADMIN_PASSWORD` on the host.
2. Set `COOKIE_SECURE=true`.
3. Set `SEED_DEMO_DATA=false` if you do not want the sample listings and the demo user.
4. Keep `CORS_ORIGINS` to your own website and admin URLs only.
