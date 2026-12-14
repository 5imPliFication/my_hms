# HMS — Hotel Management System

A web app that replaces the front-desk notebook of a 9-room family hotel.
E01 (this slice): the room board, walk-in check-in (hourly / overnight), checkout,
cancel a mistaken check-in, and needs cleaning → ready. UI is Vietnamese only.
E02a: one shared desk password protects every `/api/**` endpoint; a login lasts 30 days per browser.
E02b: each open stay holds its guests' ID details ("Thông tin khách" on the room card); overnight
stays with missing details show "Thiếu thông tin khách".

- `backend/` — Spring Boot 4.1 (REST + JPA + Flyway), Java 21, PostgreSQL
- `frontend/` — React + Vite + TypeScript
- `compose.yaml` — PostgreSQL 17 for local development

## Run

Requirements: Java 21, Maven, Node 24 + pnpm, Docker.

```sh
# 1. Database (port 5432, db/user/password: hms; if 5432 is taken, export HMS_DB_PORT=5433 for both steps 1 and 2)
docker compose up -d

# 2. Backend on http://localhost:8080 (Flyway creates tables and the 9 rooms).
#    HMS_DESK_PASSWORD is the shared desk password; the backend refuses to start without it.
cd backend && HMS_DESK_PASSWORD='choose-a-password' mvn spring-boot:run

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

## API

Every endpoint except `POST /api/login` needs the desk session (JSESSIONID cookie, 30 days);
without it the answer is 401 `{"message": "..."}`. POST requests must echo the `XSRF-TOKEN`
cookie in an `X-XSRF-TOKEN` header, otherwise 403 (this applies to POST, PUT and DELETE).

| Method | Path | Effect |
|---|---|---|
| POST | `/api/login` `{"password":"..."}` | 204 and a session; wrong password → 401 after ~1 s |
| GET | `/api/session` | 204 when logged in, 401 when not |
| POST | `/api/logout` | 204, ends the session |
| GET | `/api/rooms` | All 9 rooms with status and open stay |
| POST | `/api/rooms/{n}/check-in` `{"type":"HOURLY"\|"OVERNIGHT"}` | ready → occupied, opens a stay |
| POST | `/api/rooms/{n}/check-out` | occupied → needs cleaning, closes the stay |
| POST | `/api/rooms/{n}/cancel-check-in` | occupied → ready, deletes the open stay |
| POST | `/api/rooms/{n}/clean` | needs cleaning → ready |
| GET | `/api/stays/{id}/guests` | Guests of a stay, in the order added |
| POST | `/api/stays/{id}/guests` `{guest}` | 201, adds a guest to an open stay |
| PUT | `/api/stays/{id}/guests/{guestId}` `{guest}` | Replaces a guest's details on an open stay |
| DELETE | `/api/stays/{id}/guests/{guestId}` | 204, removes a guest from an open stay |

A guest is `{"idType": "CCCD"|"PASSPORT"|"OTHER", "idNumber", "fullName", "dateOfBirth": "yyyy-MM-dd",
"placeOfBirth", "gender": "MALE"|"FEMALE", "nationality", "homeAddress"}`. Only `fullName` is required
(400 otherwise); text is trimmed and blank becomes null. Responses add `id` and `idComplete` (all 7 ID
fields present; home address is optional). Guest changes on a checked-out stay → 409; an unknown stay
or a guest of another stay → 404. Cancelling a check-in deletes its guests; checking out keeps them.
In `GET /api/rooms`, an open stay also carries `guestCount` and `guestInfoMissing` (overnight only).

A wrong-state action returns 409, an unknown room 404; both carry `{"message": "..."}` in Vietnamese.
Times are server-side, zone Asia/Ho_Chi_Minh.
