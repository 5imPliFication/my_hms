---
title: 'E01 — Room board and stays'
type: feature
ticket: ''
created: '2026-12-13'
status: built
baseline_revision: '2c898d4c2bc6d29875f14fdb4549472550b181bd'
route: full
route_source: auto
risk: low
review: quick
review_source: pinned
lenses_ran: [quick]
review_loop_iteration: 0
context:
  - _bmad-output/initiative-hotel-management-system/initiative-hotel-management-system.md
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Traces:** CAP-1, CAP-2, UJ-2 (E01 of the HMS initiative)

**Problem:** The desk tracks room state and stays in a paper notebook. There is no code yet.

**Approach:** Scaffold a Spring Boot (REST + JPA) backend and a React (Vite + TypeScript) frontend, and build the first slice: a Vietnamese-only main screen of the 9 rooms with their status, walk-in check-in (hourly or overnight), checkout, and needs cleaning → ready. Success signal: grandfather can run a stay from check-in to ready on the screen without the notebook.

## Boundaries & Constraints

**Always:**
- The 9 rooms are 201–203, 301–303, 401–403, seeded by a migration, shown grouped by floor.
- E01 room states: ready (Sẵn sàng), occupied (Có khách), needs cleaning (Cần dọn). Room state is derived from or kept consistent with its open stay; at most one open stay per room.
- A stay records room, type (hourly / overnight), check-in time and checkout time, server clock, zone Asia/Ho_Chi_Minh.
- Vietnamese-only UI text; large text, large well-spaced click targets, calm palette, visible hover/press states. Each action is at most one tap plus one confirm.
- The app records what the desk did and never blocks it: check-in needs only room + stay type, no guest data.
- Modern browsers only (Windows 7 support deferred, OQ-2).
- Decision: PostgreSQL is the database, in dev (Docker Compose) and in tests (Testcontainers).
- Decision: no login in E01; a login is required before guest ID data arrives in E02.
- Decision: a mistaken check-in can be cancelled ("Hủy nhận phòng"): the open stay is deleted and the room returns to ready.

**Never:**
- Guest ID form (E02), prices / drinks / payment (E03), history and reports (E04), booked and unavailable states, notes, borrowed items (E05).
- No English text in the UI, no multi-step wizards, no client-side-only state for rooms (the server is the record).

## I/O & Edge-Case Matrix

| ID | Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----|----------|--------------|---------------------------|----------------|
| CAP-1 | Board load | GET rooms | 9 rooms by floor with status; occupied rooms show stay type and check-in time | No error expected |
| CAP-2 | Check in | Ready room + type | Stay opened, room → occupied | No error expected |
| CAP-2 | Check in on non-ready room | Occupied or needs-cleaning room | Rejected, room unchanged | 409 + Vietnamese message shown |
| CAP-2 | Check out | Occupied room | Stay closed with checkout time, room → needs cleaning | No error expected |
| CAP-2 | Check out without open stay | Ready / needs-cleaning room | Rejected | 409 + Vietnamese message |
| CAP-2 | Cancel check-in | Occupied room | Open stay deleted, room → ready | 409 if no open stay |
| CAP-2 | Mark cleaned | Needs-cleaning room | Room → ready | 409 if not needs cleaning |
| CAP-2 | Double tap / two tabs | Same action sent twice | Second request rejected, no duplicate stay | 409, board refreshes |
| CAP-1 | Unknown room | Bad room number | Not found | 404 |

</frozen-after-approval>

## Code Map

Greenfield (Docker available for Postgres): the repo holds only `_bmad/` and `_bmad-output/`. Toolchain on the machine: Java 21, Maven 3.8.7, Node 24, pnpm; Spring Boot 4.1.x, Flyway, H2 and PostgreSQL drivers are in `~/.m2`.

- `backend/` -- new Spring Boot app, package `vn.hms` (Maven, Java 21).
- `frontend/` -- new Vite + React + TypeScript app, dev proxy `/api` → backend.
- `README.md` -- new: how to run both.

## Tasks & Acceptance

**Execution:**
- [x] `backend/pom.xml`, `backend/src/main/java/vn/hms/HmsApplication.java`, `application.yml` -- scaffold Boot 4.1 with webmvc, data-jpa, validation, flyway + flyway-database-postgresql, postgresql driver, spring-boot-testcontainers; `compose.yaml` (postgres 17) at repo root; `spring.jpa.open-in-view=false`, timezone Asia/Ho_Chi_Minh -- base.
- [x] `backend/src/main/resources/db/migration/V1__rooms_and_stays.sql` -- `room(number PK, floor, status)`, `stay(id, room_number FK, type, checked_in_at, checked_out_at)`, partial-unique or checked rule for one open stay per room; seed 9 rooms -- data model.
- [x] `backend/src/main/java/vn/hms/room/*` -- `Room`, `RoomStatus`, `Stay`, `StayType`, repositories, `RoomService` (checkIn, checkOut, markCleaned, transactional with pessimistic/optimistic lock on room), `RoomController`: `GET /api/rooms`, `POST /api/rooms/{n}/check-in {type}`, `POST /api/rooms/{n}/check-out`, `POST /api/rooms/{n}/clean`, `POST /api/rooms/{n}/cancel-check-in`; `ApiExceptionHandler` mapping conflict → 409, not found → 404 with `{message}` in Vietnamese -- stay lifecycle.
- [x] `backend/src/test/java/vn/hms/room/RoomControllerTest.java` -- `@SpringBootTest` + MockMvc + Testcontainers Postgres (`@ServiceConnection`), covering every matrix row -- proof.
- [x] `frontend/` (Vite scaffold), `src/api.ts`, `src/App.tsx`, `src/RoomBoard.tsx`, `src/RoomCard.tsx`, `src/ConfirmDialog.tsx`, `src/styles.css` -- board grouped by floor (4, 3, 2 top to bottom), color + text label per status, tap a ready room → choose "Theo giờ" / "Qua đêm"; occupied → "Trả phòng" with confirm, plus a smaller "Hủy nhận phòng" with confirm; needs cleaning → "Đã dọn xong"; error banner in Vietnamese; refetch after each action and every 30 s -- desk UI.
- [x] `frontend/src/*.test.tsx` -- Vitest + Testing Library: board renders 9 rooms, check-in flow calls API -- proof.
- [x] `README.md` -- run/test commands.

**Acceptance Criteria:**
- CAP-1: WHEN the desk opens the app, the system shall show all 9 rooms grouped by floor with a Vietnamese status label and a distinct color per status.
- CAP-2: WHEN an occupied room is shown, the system shall display its stay type and check-in time (HH:mm) and elapsed time.
- CAP-2: WHEN an action fails, the system shall show the server's Vietnamese message and refresh the board.
- CAP-2: WHEN a stay is checked out, the system shall keep the stay record with both times for later epics.

## Implementation Notes

- Boot 4.1.1, Testcontainers 2.0.5 (`org.testcontainers.postgresql.PostgreSQLContainer`), TypeScript 7, Vite 8, Vitest 5.
- DB port is overridable with `HMS_DB_PORT` (compose + `application.yml`, default 5432) because 5432 was already taken on the dev machine.
- Extra endpoint behaviour beyond the matrix: missing/invalid stay type → 400 with a Vietnamese message; non-numeric room → 404.
- Mark cleaned also asks for confirmation in the UI (one tap + one confirm), for consistency with the other actions.
- Added `src/labels.ts` (status/type labels, HH:mm and elapsed formatting) and `src/test-setup.ts`.

## Plan Change Log

## Review Triage Log

**Pass 1 (quick lens)** — high 0 / medium 1 / low 6 / false 0 / maybe-false 0. Rejected 4 low, patched 4.

| # | Finding | Verdict | Route | Evidence |
|---|---------|---------|-------|----------|
| 1 | `RoomService.board()` two reads under READ COMMITTED can disagree (OCCUPIED with null stay) | low | patch | Confirmed: two separate statements in a readOnly tx; fix = REPEATABLE_READ isolation on board(). |
| 2 | Elapsed time uses desk clock, not server clock | low | reject | Plan's "server clock" governs recorded times, which are server-side; elapsed is display only, browser time follows the OS clock, fix adds API surface. Revisit in E03 if billing shows it. |
| 3 | Error banner never cleared by a later successful load | low | patch | Confirmed in `RoomBoard.load()`; fix = clear on initial/periodic load only. |
| 3b | "Đang tải…" after dismissing a first-load error; refetch failure overwrites action message | low | reject | Rare (server down at first load / during action); the offline message shown is accurate. |
| 4 | `badRequest` message is check-in specific; unhandled errors return English ProblemDetail | low | reject | Only check-in has a body in E01; UI shows its Vietnamese fallback for all other errors. |
| 5 | All `DataIntegrityViolationException` map to 409 | low | reject | FK cannot fail (room is locked and exists); CHECK fails only if server clock goes backwards. |
| 6 | Tests don't assert setup-call status / exact message | low | patch | Confirmed in three tests; fix = add assertions. |
| 7 | Frontend tests cover only check-in through the UI | low | reject | Plan's proof task asks for render + check-in flow; other actions are covered server-side. |
| 8 | Destructive confirm focuses the confirm button | medium | patch | Confirmed in `ConfirmDialog` useEffect; stray Enter deletes an open stay; fix = focus "Quay lại" when `danger`. |

## Design Notes

- Room status is a stored column updated in the same transaction as the stay; the DB rule (one open stay per room) plus a row lock on the room guards double taps.
- Feature-folder package `vn.hms.room`; no service interfaces, no DTO mapping library — Java records for requests/responses.
- Frontend: plain CSS with CSS variables, no UI kit; base font 20px, buttons ≥ 56px tall.

## Verification

**Commands:**
- `docker compose up -d` then `cd backend && mvn -q test` -- expected: all tests pass (tests use Testcontainers, compose is for running the app).
- `cd frontend && pnpm test --run && pnpm build` -- expected: tests pass, build succeeds.

**Manual checks (if no CLI):**
- Run both apps; check in 201 as hourly → occupied with time; check out → needs cleaning; mark cleaned → ready.
