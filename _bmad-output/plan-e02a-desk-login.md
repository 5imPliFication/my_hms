---
title: 'E02a — Shared desk login'
type: feature
ticket: ''
created: '2026-12-14'
status: built
baseline_revision: '374b693aab7ed13b2378dfc073196f2ffa1e25a9'
route: full
route_source: auto
risk: medium
review: quick
review_source: pinned
lenses_ran: [quick]
review_loop_iteration: 0
context:
  - _bmad-output/initiative-hotel-management-system/initiative-hotel-management-system.md
  - _bmad-output/plan-e01-room-board-and-stays.md
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Traces:** E02 prerequisite (E01 decision: "a login is required before guest ID data arrives in E02")

**Problem:** The API and board are open to anyone who can reach the server. E02 will store guests' ID details, which must not be readable without a login.

**Approach:** Protect every `/api/**` endpoint with one shared desk password, checked by Spring Security, kept in a long-lived session so the desk logs in once per browser. A Vietnamese login screen appears whenever the session is missing. Success signal: without the password nothing under `/api/rooms` is readable or changeable; with it, the E01 board works as before.

## Boundaries & Constraints

**Always:**
- Decision: one shared desk password for the family, no usernames.
- The password comes from configuration (`HMS_DESK_PASSWORD` env var / `hms.desk-password` property). The app refuses to start when it is blank. It is never logged, returned, or stored in the frontend.
- A login lasts 30 days in that browser (session cookie and server session both 30 days), HttpOnly, SameSite=Lax.
- State-changing requests are protected against CSRF (Spring Security SPA pattern: readable XSRF cookie echoed in a header).
- Wrong password: 401 with a Vietnamese message, after a ~1 s delay to slow guessing.
- Login screen: Vietnamese, one password field, one large "Đăng nhập" button, same calm style and sizes as the board. A small "Đăng xuất" on the board.
- Every existing E01 behavior and test keeps working once logged in.

**Never:**
- Per-person accounts, roles, password change UI, account lockout, HTTPS/hosting setup (OQ-3).
- The guest ID form itself (E02b, next build).

## I/O & Edge-Case Matrix

| ID | Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----|----------|--------------|---------------------------|----------------|
| L-1 | Correct password | `POST /api/login {password}` | 204, session cookie set | No error expected |
| L-2 | Wrong or empty password | `POST /api/login` | 401 `{message}` in Vietnamese, no session | ~1 s delay |
| L-3 | No session | `GET /api/rooms`, any `POST /api/rooms/...` | 401 `{message}`, no data, no state change | Frontend shows login screen |
| L-4 | Logged in | E01 endpoints | Behave exactly as in E01 | No error expected |
| L-5 | Session check | `GET /api/session` | 204 when logged in, 401 when not | — |
| L-6 | Logout | `POST /api/logout` | 204, session invalidated; next `GET /api/rooms` → 401 | — |
| L-7 | Missing CSRF token | Logged-in `POST` without the XSRF header | 403, no state change | Frontend always sends the header |
| L-8 | Blank password config | App starts with no `HMS_DESK_PASSWORD` | Startup fails with a clear message | — |

</frozen-after-approval>

## Code Map

- `backend/pom.xml` -- add `spring-boot-starter-security` (Boot 4.1.1 → Spring Security 7) and `spring-security-test`.
- `backend/src/main/resources/application.yml` -- add `hms.desk-password: ${HMS_DESK_PASSWORD:}`, `server.servlet.session.timeout: 30d`, session cookie max-age 30d, same-site lax, http-only.
- `backend/src/main/java/vn/hms/room/ApiExceptionHandler.java` -- reuse its `ApiError(message)` record for 401 bodies; keep its handlers unchanged.
- `backend/src/test/java/vn/hms/room/RoomControllerTest.java` -- existing 15 tests; they must pass logged in (e.g. `@WithMockUser` + `.with(csrf())`), not be weakened.
- `frontend/src/api.ts` -- `request()` is the single fetch point: add `credentials: 'same-origin'`, the XSRF header on non-GET, and turn 401 into a signal the app listens to.
- `frontend/src/App.tsx` -- currently renders `<RoomBoard />` only; becomes the session gate.
- `frontend/src/styles.css` -- reuse `.btn`, `.btn-primary`, `.banner`, CSS variables for the login screen.
- `README.md` -- run instructions need `HMS_DESK_PASSWORD`.

## Tasks & Acceptance

**Execution:**
- [x] `backend/pom.xml` -- add security starter and security-test -- dependencies.
- [x] `backend/src/main/java/vn/hms/auth/DeskPasswordProperties.java` -- `@ConfigurationProperties("hms")` record with validated non-blank `deskPassword` -- L-8.
- [x] `backend/src/main/java/vn/hms/auth/SecurityConfig.java` -- `SecurityFilterChain`: `/api/login` permitted, everything else under `/api/**` authenticated; 401 JSON entry point with Vietnamese `{message}`; SPA CSRF; no form login, no HTTP basic -- L-3, L-7.
- [x] `backend/src/main/java/vn/hms/auth/AuthController.java` -- `POST /api/login` compares in constant time (`MessageDigest.isEqual`), on success stores an authenticated `SecurityContext` in the session (single principal "desk"), on failure sleeps ~1 s and returns 401; `GET /api/session`; `POST /api/logout` invalidates -- L-1, L-2, L-5, L-6.
- [x] `backend/src/main/resources/application.yml` -- password property and 30-day session settings; test resources set a fixed test password -- config.
- [x] `backend/src/test/java/vn/hms/auth/AuthControllerTest.java` -- one test per matrix row L-1..L-3, L-5..L-8 (L-8 via `ApplicationContextRunner` or equivalent) -- proof.
- [x] `backend/src/test/java/vn/hms/room/RoomControllerTest.java` -- run the existing tests as an authenticated user with CSRF -- L-4.
- [x] `frontend/src/api.ts`, `frontend/src/App.tsx`, `frontend/src/LoginScreen.tsx`, `frontend/src/RoomBoard.tsx`, `frontend/src/styles.css` -- session check on load; login screen when 401; any 401 from the board returns to the login screen; "Đăng xuất" on the board; XSRF header; Vietnamese texts ("Mật khẩu", "Đăng nhập", "Sai mật khẩu.") -- desk UI.
- [x] `frontend/src/LoginScreen.test.tsx` -- login success shows the board, wrong password shows the message; existing board tests still pass -- proof.
- [x] `README.md` -- `HMS_DESK_PASSWORD` in Run, auth endpoints in the API table.

**Acceptance Criteria:**
- WHEN the browser has no valid session, the system shall show only the Vietnamese login screen, with the password field focused.
- WHEN the desk enters the correct password, the system shall show the room board and keep the desk logged in for 30 days in that browser.
- WHEN any board request returns 401, the system shall return to the login screen without losing the app.
- WHEN the desk taps "Đăng xuất", the system shall end the session and show the login screen.

## Implementation Notes

- Spring Security 7.1.1 (Boot 4.1.1). `csrf.spa()` plus a shared `CookieCsrfTokenRepository` bean, and a small filter that loads the deferred token so every response (including the first `GET /api/session` 401) sets `XSRF-TOKEN`.
- Login rotates the session id (fixation) and the CSRF token. Passwords are compared as SHA-256 digests with `MessageDigest.isEqual`, so length does not leak. `DeskPasswordProperties.toString()` masks the password.
- `UserDetailsServiceAutoConfiguration` is excluded so Boot does not generate and log a default password. Request cache disabled so anonymous 401s create no sessions. Unauthenticated/forbidden answers are JSON: 401 "Vui lòng đăng nhập.", 403 "Phiên làm việc không hợp lệ. Vui lòng tải lại trang."
- The test password lives in `src/test/resources/config/application.yml`, which is loaded in addition to the main `application.yml`.
- Extra test `DeskLoginHttpTest` (real HTTP, random port): MockMvc's `csrf()` permanently swaps the CSRF repository in a cached context, so the real cookie/header flow and the 30-day HttpOnly SameSite=Lax session cookie are checked over HTTP in their own context.
- L-3 is tested with a CSRF token (so it reaches authorization → 401); an anonymous POST without the header gets 403 from the CSRF filter first.
- Blank password: startup fails with Boot's "Binding to target vn.hms.auth.DeskPasswordProperties failed … HMS_DESK_PASSWORD" report. It is reported after the datasource/Flyway start, so with the DB down the DB error shows first.
- Frontend: `App` shows "Đang tải…" while checking and a "Thử lại" banner if the server is unreachable (not a 401). Existing board test mock now answers `/api/session` with 204.
- Sessions are in-memory: a backend restart logs the desk out.

## Plan Change Log

## Review Triage Log

**Pass 1 (quick lens)** — high 1 / medium 1 / low 3 / false 0 / maybe-false 0. Patched 3, rejected 2.

| # | Finding | Verdict | Route | Evidence |
|---|---------|---------|-------|----------|
| 1 | First login after logout fails with 403 (XSRF cookie deleted on logout, not restored) | high | patch | Confirmed: `logout()` saves a null token; `App` shows `LoginScreen` without a request; CSRF applies to `POST /api/login`. Fix = new token on logout + HTTP test re-login. |
| 2 | `.btn-logout` / `.login-button` overridden by later `.btn*` rules | medium | patch | Confirmed: lines 55/100 precede `.btn` (225) and `.btn-secondary` (271), same specificity. |
| 3 | Malformed login JSON → 400 with check-in message, no delay | low | reject | SPA always sends valid JSON; an unparseable body tests no password, so skipping the delay gives a guesser nothing. |
| 4 | Sleep slows only serial guesses; parallel floods tie up threads | low | reject | Matches the plan's ~1 s delay; lockout/rate limiting is a stated Never. Revisit with hosting (OQ-3). |
| 5 | L-2 test asserts "no session" only when one exists | low | patch | Confirmed conditional assertion; trivial to assert directly. |

## Design Notes

- Session over token: Spring's HTTP session (JSESSIONID) is the simplest fit for one desk browser and SPA CSRF works with it out of the box. No JWT.
- The login endpoint is a small controller rather than `formLogin()`, so the SPA gets JSON 401/204 instead of redirects.
- Frontend gate: `App` holds `authed: boolean | null` (null = checking). `api.ts` calls a registered `onUnauthorized` callback on any 401 except from `/api/login`.

## Verification

**Commands:**
- `cd backend && mvn -q test` -- expected: all tests pass (E01's 15 plus the new auth tests).
- `cd frontend && pnpm test --run && pnpm build` -- expected: all tests pass, build succeeds.

**Manual checks (if no CLI):**
- Start with `HMS_DESK_PASSWORD=...`; open the app → login screen; wrong password → "Sai mật khẩu."; right password → board; reload → still on the board; "Đăng xuất" → login screen; `curl /api/rooms` without a cookie → 401.
