# Setup guide

## 1. Install the tools

| Tool | Version | Check |
| --- | --- | --- |
| Java (JDK) | 17 or newer | `java -version` |
| Maven | 3.9 or newer | `mvn -v` |
| Node.js | 22 or newer | `node -v` |
| MySQL | 8.x | `mysql --version` |

Maven must run on Java 17+. If `java -version` shows 11, point `JAVA_HOME` at a 17 JDK first, for example `export JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64`.

## 2. Create the database

The API creates the database `elite_properties` and every table on its own. It only needs a MySQL user that can create them. The defaults are user `root` with an empty password on `127.0.0.1:3306`. Change them with `DB_URL`, `DB_USERNAME` and `DB_PASSWORD`.

No MySQL installed? Install it from mysql.com or use Docker: `docker run -p 3306:3306 -e MYSQL_ALLOW_EMPTY_PASSWORD=yes mysql:8`.

## 3. Start the API

```bash
cd backend
cp .env.example .env.local
```

Edit `.env.local`:
- `JWT_SECRET`: run `openssl rand -hex 32` and paste the result
- `ADMIN_PASSWORD`: at least 8 characters
- keep `SEED_DEMO_DATA=true` for sample listings

```bash
set -a; source .env.local; set +a      # Windows PowerShell: set each variable with $env:NAME="value"
mvn spring-boot:run
```

Open http://localhost:4000/api/health. It should say `{"success":true,"status":"ok"}`.

## 4. Start the website and admin

```bash
cd frontend && cp .env.example .env.local && npm ci && npm run dev    # http://localhost:5173
cd admin    && cp .env.example .env.local && npm ci && npm run dev    # http://localhost:5175
```

## 5. Sign in

| Who | Where | Credentials |
| --- | --- | --- |
| Admin | http://localhost:5175 | `ADMIN_EMAIL` / `ADMIN_PASSWORD` from `backend/.env.local` |
| Demo user | http://localhost:5173/signin | `demo@example.com` / `Demo12345!` |

## 6. Run the tests

```bash
cd backend && mvn verify
cd frontend && npm test
cd admin && npm test
```

The backend tests use an in-memory H2 database, so MySQL is not needed for them.

## Windows and WSL tip

Do not keep the MySQL data folder on a Windows drive (`/mnt/c/...`) when running MySQL inside WSL. It fails to start. Use a folder in the Linux home directory.
