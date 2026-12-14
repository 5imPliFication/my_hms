---
title: 'E02b — Guest ID form'
type: feature
ticket: ''
created: '2026-12-14'
status: built
baseline_revision: '0ca7acaff59a7401fa8b24b0612a18d7a8854f54'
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
  - _bmad-output/plan-e02a-desk-login.md
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Traces:** CAP-3, UJ-1 (E02 of the HMS initiative; OQ-4 settled)

**Problem:** Vietnamese law requires the hotel to log every overnight guest. The hotel keeps the guest's ID card during the stay, but nothing in the app holds the ID details.

**Approach:** Let each open stay hold several guests' ID details, entered from the room card at any time during the stay, behind the E02a login. Success signal: every overnight stay can hold the ID details of everyone in the room, and the board shows which overnight stays still lack them.

## Boundaries & Constraints

**Always:**
- Decision: a stay holds several guests (a couple or family each get an entry).
- Decision: fields in this order: ID type, ID number, full name, date of birth, place of birth, gender, nationality, then home address (optional, OQ-4).
- Never block the desk: a guest entry saves with whatever is filled in; only full name is required. Missing fields are shown, not refused.
- ID type choices: "CCCD", "Hộ chiếu", "Khác". Gender: "Nam", "Nữ". Nationality starts as "Việt Nam".
- Guests can be added, edited and removed while the stay is open; works for hourly and overnight stays.
- An overnight open stay with no guest, or with any guest missing one of the 7 ID fields, shows a clear warning on its room card ("Thiếu thông tin khách").
- Guest data is only reachable behind the E02a login, never written to logs.
- Cancelling a check-in deletes its guests with it; checking out keeps them with the closed stay.
- Vietnamese only; large fields and buttons; one screen for the form, no wizard.

**Never:**
- Editing guests of checked-out stays, guest history list or search (E04).
- Saved guest profiles / auto-fill, ID card scanning, ID number format validation beyond trimming.
- Prices, drinks, payment (E03).

## I/O & Edge-Case Matrix

| ID | Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----|----------|--------------|---------------------------|----------------|
| G-1 | Add guest | Open stay + full name (+ any other fields) | Guest saved on the stay; listed in order added | No error expected |
| G-2 | Add guest without name | Blank full name | Rejected, nothing saved | 400 + Vietnamese message |
| G-3 | Several guests | Second guest on same stay | Both listed | No error expected |
| G-4 | Edit guest | Changed fields | Saved values returned | No error expected |
| G-5 | Remove guest | Guest on open stay | Gone from the stay | No error expected |
| G-6 | Closed or unknown stay | Add/edit/remove on checked-out or missing stay | Rejected, nothing changes | 409 closed / 404 missing |
| G-7 | Guest of another stay | Edit/remove guest id not on this stay | Rejected | 404 |
| G-8 | Overnight warning | Overnight stay with 0 guests or a guest missing any of the 7 fields | Board marks the stay as missing guest info | — |
| G-9 | Complete overnight | Every guest has all 7 fields | No warning | — |
| G-10 | Cancel check-in | Stay with guests | Stay and its guests deleted, room ready | No error expected |
| G-11 | Check out | Stay with guests | Guests kept with the closed stay | No error expected |
| G-12 | Not logged in | Any guest endpoint | 401 | — |

</frozen-after-approval>

## Code Map

- `backend/src/main/resources/db/migration/V2__guests.sql` -- new: `guest(id, stay_id FK → stay ON DELETE CASCADE, id_type, id_number, full_name NOT NULL, date_of_birth DATE, place_of_birth, gender, nationality, home_address, created_at)`. `V1__rooms_and_stays.sql` stays untouched.
- `backend/src/main/java/vn/hms/room/RoomService.java` -- `board()` (REPEATABLE_READ) builds `RoomView`; add guest-info completeness to the open stay there. `cancelCheckIn()` deletes the stay (cascade removes guests).
- `backend/src/main/java/vn/hms/room/RoomView.java` -- `OpenStay` record gains `guestInfoMissing` (boolean) and `guestCount`.
- `backend/src/main/java/vn/hms/room/ApiExceptionHandler.java` -- `badRequest` currently always says the stay-type message; make the message come from the failing validation so guest errors read correctly. Reuse `RoomConflictException` (409) and add a not-found for stay/guest (404).
- `backend/src/main/java/vn/hms/auth/SecurityConfig.java` -- `/api/**` already authenticated; no change needed.
- `backend/src/test/java/vn/hms/room/RoomControllerTest.java` -- pattern for MockMvc tests: `@WithMockUser` + `.with(csrf())`, Testcontainers Postgres, `@BeforeEach` cleanup (must also clear `guest`).
- `frontend/src/api.ts` -- single `request()` with CSRF and 401 handling; add guest calls.
- `frontend/src/RoomCard.tsx` -- occupied card: add "Thông tin khách" button and the warning.
- `frontend/src/ConfirmDialog.tsx`, `styles.css` -- reuse dialog/overlay and button styles for the form.

## Tasks & Acceptance

**Execution:**
- [x] `backend/src/main/resources/db/migration/V2__guests.sql` -- guest table -- data model.
- [x] `backend/src/main/java/vn/hms/guest/*` -- `Guest` entity, `GuestRepository`, `GuestService`, `GuestController`: `GET /api/stays/{stayId}/guests`, `POST /api/stays/{stayId}/guests`, `PUT /api/stays/{stayId}/guests/{guestId}`, `DELETE /api/stays/{stayId}/guests/{guestId}`; request record with `@NotBlank fullName`, other fields optional and trimmed (blank → null); `idType` and `gender` as enums -- G-1..G-7.
- [x] `backend/src/main/java/vn/hms/room/RoomService.java`, `RoomView.java` -- `guestCount` and `guestInfoMissing` (overnight only) on the open stay, computed in `board()` without a query per room -- G-8, G-9.
- [x] `backend/src/main/java/vn/hms/room/ApiExceptionHandler.java` -- per-field Vietnamese validation message; 404 for missing stay/guest -- G-2, G-6, G-7.
- [x] `backend/src/test/java/vn/hms/guest/GuestControllerTest.java` -- one test per matrix row G-1..G-12; `RoomControllerTest` cleanup also clears guests -- proof.
- [x] `frontend/src/api.ts`, `frontend/src/GuestPanel.tsx`, `frontend/src/GuestForm.tsx`, `frontend/src/RoomCard.tsx`, `frontend/src/RoomBoard.tsx`, `frontend/src/labels.ts`, `frontend/src/styles.css` -- "Thông tin khách" opens a panel for the stay: list of guests (name + what is missing), "Thêm khách", tap a guest to edit, "Xóa" with confirm; form with the 8 fields in order, choice buttons for ID type and gender, date of birth typed as dd/mm/yyyy, "Lưu"; warning badge on overnight cards -- desk UI.
- [x] `frontend/src/GuestPanel.test.tsx` -- add a guest, edit, remove, warning shown/hidden -- proof.
- [x] `README.md` -- guest endpoints in the API table.

**Acceptance Criteria:**
- CAP-3: WHEN the desk taps "Thông tin khách" on an occupied room, the system shall show that stay's guests and let the desk add one with a single form.
- CAP-3: WHEN a guest is saved with only some fields, the system shall keep it and show which ID fields are still missing.
- CAP-3: WHEN an overnight stay lacks complete ID details for any guest, the system shall show "Thiếu thông tin khách" on its room card.
- CAP-3: WHEN the date of birth is typed in an invalid form, the system shall say so in Vietnamese and not lose the other typed fields.

## Implementation Notes

- Enums: `IdType {CCCD, PASSPORT, OTHER}`, `Gender {MALE, FEMALE}`; the migration has matching CHECK constraints and an index on `guest.stay_id`. Text columns have length limits (id number 50, name/place 200, nationality 100, address 300) with Vietnamese `@Size` messages.
- Guest changes row-lock the stay (`StayRepository.findForUpdate`), so a concurrent check-out or cancel cannot interleave with an add/edit/remove. `GET /api/stays/{id}/guests` also works on a checked-out stay (read only); add/edit/remove there → 409.
- `GuestView` returns `idComplete` (from `Guest.isIdComplete()`); the frontend lists the missing field names itself. `RoomService.board()` loads all guests of open stays in one query inside the REPEATABLE_READ snapshot. `checkIn`'s response reports `guestCount 0` and `guestInfoMissing` = overnight.
- `ApiExceptionHandler`: validation 400s take the failing constraint's message (check-in's `@NotNull` now carries the old stay-type text); unreadable bodies (bad JSON, unknown enum, impossible date) → generic "Dữ liệu không hợp lệ. Vui lòng kiểm tra lại."; new `vn.hms.room.NotFoundException` → 404; a non-numeric stay/guest id in the path → 404 "Không tìm thấy." (room paths keep "Không tìm thấy phòng.").
- Form: choice buttons toggle (tap again to clear); date of birth accepts d/m/yyyy with `/`, `-` or `.`, rejects impossible, pre-1900 and future dates client-side; a server error on save keeps the form open with everything typed. Room card shows "Thông tin khách (n)" and the yellow "Thiếu thông tin khách" badge; closing the panel refreshes the board.
- Tests: backend 36 (23 existing + 13 in `GuestControllerTest`, G-1 has two); frontend 17 (11 existing + 6 in `GuestPanel.test.tsx`).

## Plan Change Log

## Review Triage Log

**Pass 1 (quick lens)** — high 0 / medium 0 / low 6 / false 0 / maybe-false 0. Patched 3, rejected 3.

| # | Finding | Verdict | Route | Evidence |
|---|---------|---------|-------|----------|
| 1 | Guest panel stuck on "Đang tải…" after a failed load + dismissing the banner | low | patch | Confirmed: `guests === null && !error` with no reload path; fix = reload when guests is null. |
| 2 | Server error banner and form's client-side alert can show together | low | reject | Needs a server error then a client-side error in the same form session; cosmetic; fix adds a prop. |
| 3 | Server accepts a future date of birth, clearing the warning | low | patch | Confirmed: no date check in `GuestRequest`; one-annotation fix. |
| 4 | Exact check-in 400 message untested | low | patch | Confirmed: test asserts non-null only. |
| 5 | Room 404 text depends on path-variable name | low | reject | Developer-only, hypothetical rename; behaviour correct today. |
| 6 | No frontend test for server-error-keeps-form and choice toggle-off | low | reject | Code handles both; plan's proof task lists add/edit/remove/warning, all tested. |

## Design Notes

- New feature package `vn.hms.guest`; guests reference stays by `stay_id`, no JPA relationship on `Stay` (keeps E01 entities untouched).
- Completeness rule lives in one place on the backend (`Guest.isIdComplete()`: the 7 fields non-null); the frontend shows the board's flag and lists missing fields from the guest data it fetched.
- Date of birth: the API takes ISO `yyyy-MM-dd`; the form shows dd/mm/yyyy and converts, rejecting impossible dates client-side.

## Verification

**Commands:**
- `cd backend && mvn -q test` -- expected: all tests pass (existing 23 plus guest tests).
- `cd frontend && pnpm test --run && pnpm build` -- expected: all tests pass, build succeeds.

**Manual checks (if no CLI):**
- Log in, check in 301 overnight → card warns "Thiếu thông tin khách"; add a guest with all 7 fields → warning gone; add a second guest with only a name → warning back; check out → guests remain in the database.
