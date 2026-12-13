# HMS — Hotel Management System

A web app that replaces the front-desk notebook of a 9-room family hotel.
E01 (this slice): the room board, walk-in check-in (hourly / overnight), checkout,
cancel a mistaken check-in, and needs cleaning → ready. UI is Vietnamese only.

- `backend/` — Spring Boot 4.1 (REST + JPA + Flyway), Java 21, PostgreSQL
- `frontend/` — React + Vite + TypeScript
- `compose.yaml` — PostgreSQL 17 for local development

## Run

Requirements: Java 21, Maven, Node 24 + pnpm, Docker.

```sh
# 1. Database (port 5432, db/user/password: hms; if 5432 is taken, export HMS_DB_PORT=5433 for both steps 1 and 2)
docker compose up -d

# 2. Backend on http://localhost:8080 (Flyway creates tables and the 9 rooms)
cd backend && mvn spring-boot:run

# 3. Frontend on http://localhost:5173 (proxies /api to the backend)
cd frontend && pnpm install && pnpm dev
```

Open http://localhost:5173.

## Test

```sh
# Backend: integration tests against a throwaway PostgreSQL via Testcontainers (Docker must be running)
cd backend && mvn test

# Frontend: unit tests and production build
cd frontend && pnpm test --run && pnpm build
```

## API (E01)

| Method | Path | Effect |
|---|---|---|
| GET | `/api/rooms` | All 9 rooms with status and open stay |
| POST | `/api/rooms/{n}/check-in` `{"type":"HOURLY"\|"OVERNIGHT"}` | ready → occupied, opens a stay |
| POST | `/api/rooms/{n}/check-out` | occupied → needs cleaning, closes the stay |
| POST | `/api/rooms/{n}/cancel-check-in` | occupied → ready, deletes the open stay |
| POST | `/api/rooms/{n}/clean` | needs cleaning → ready |

A wrong-state action returns 409, an unknown room 404; both carry `{"message": "..."}` in Vietnamese.
Times are server-side, zone Asia/Ho_Chi_Minh.
