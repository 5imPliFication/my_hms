---
title: "HMS — Hotel Management System for a family hotel"
template: prd
label: "Initiative PRD"
version: 1.5.0
status: draft
created: "2026-12-13"
updated: "2026-12-13"
sources:
  - _bmad-output/brainstorm-hotel-management-system/ideas.md
---

# HMS — Hotel Management System for a family hotel

## Table of Contents

- [Problem and users](#problem-and-users) — who, why, the notebook problem
- [OKRs](#okrs) — how the experiment is graded
- [Scope and non-goals](#scope-and-non-goals) — in now, later, never
- [Invariants](#invariants) — rules no epic may break
- [Shared nouns and seams](#shared-nouns-and-seams) — Room, Stay, Guest, and the data model
- [Journeys](#journeys) — walk-in, hourly turnover, checkout, inspector, month-end
- [Capabilities Matrix](#capabilities-matrix) — capability to epic to OKR
- [Epic map](#epic-map) — the build slices and the first one
- [Deferred decisions and risks](#deferred-decisions-and-risks) — open questions

## Problem and users
<!-- open -->

**Reader and inputs.** The builder, coding agents, and later the architecture and UX documents read this. It builds on the [brainstorming session log](../brainstorm-hotel-management-system/ideas.md).

**Problem.** A family runs a small hotel: 9 rooms on floors 2–4, 3 rooms per floor. The front desk tracks everything in a paper notebook. The notebook fills up and must be replaced. Drink lists per room get messy after 4 items. The final bill is slow, because the person at the desk calculates it from memorized prices and the length of the stay. Month-end revenue needs a manual search through notebooks.

**What this is.** A web app that replaces the notebook. It shows the state of every room, records stays, guests and drinks, suggests the bill, and produces history and revenue reports. It records what the person at the desk did; it never blocks them. Pen and paper is the competitor: always at hand and instant.

**Users.**
- **Grandfather (primary, sets the bar):** runs the desk alone. Reads only Vietnamese. Slow with mouse and keyboard; weak eyesight. Gives up on cluttered screens and multi-step tasks.
- **Other family members at the desk:** usually one person at a time, on one machine.
- **Money-keeper (owner):** reviews revenue and costs per month or quarter.
- **Builder (the user):** builds it with Spring Boot and React, with no deadline.
- **Inspector (indirect):** local police may ask for the overnight guest list; Vietnamese law requires hotels to log overnight guests.
- **Non-users:** guests never touch the app.

**Why.** First launch is an experiment. If the family does not adopt it, it still has value as a learning project and as a record of how the hotel runs, for whoever takes over.

## OKRs
<!-- open -->

## Scope and non-goals
<!-- open -->

**In now — test day one** (grandfather tests it beside the notebook):
- Main screen with the status of all 9 rooms
- Room status: ready, occupied, needs cleaning, booked
- Walk-in check-in; guest details may be entered later during the stay
- Stay type: hourly or overnight
- Overnight guest ID form (7 fields)
- Drinks added to a stay with one tap, grouped as counts
- Built-in price list for rooms and drinks
- Suggested price calculated from the pricing rules
- Manual final price, which always wins
- Payment method: cash or bank transfer

**In now — later rounds (Must):**
- Room unavailable with a reason (for example, broken facility)
- Quick free-form note block (incidents, handover)
- Advance bookings
- Prepaid stays (money counted at checkout)
- Borrowed items per stay
- Guest history list and guest detail (inspector view)
- Revenue and cost report per month and per quarter: earned, cost, net
- Count of bookings vs walk-ins
- Record drink purchases and other costs

**Later (Should / Could)**, each with what brings it in:
- Saved guest profiles, auto-filled for returning guests — Should
- Home address on the ID form — Should
- Data sanity warnings (revenue too high, near zero on a busy day) — Should
- Drink stock tracking — Should
- Separate revenue module — Could
- Price list shown to guests upfront — Could
- Phone app / remote owner view and phone notifications — Won't this time
- ID card scanning — after the first version
- Utility costs (electricity, water, internet) in reports — after the first version

**Never:**
- Catching a check-in nobody recorded — the system cannot know about it.
- Any interface language other than Vietnamese.

## Invariants
<!-- open -->

## Shared nouns and seams
<!-- open -->

Draft — to confirm.

| Noun | What it is | Major states | Record held by |
|---|---|---|---|
| **Room** | One of 9 rooms (201–203, 301–303, 401–403) | ready, occupied, needs cleaning, booked, unavailable (with reason) | HMS database |
| **Stay** | One guest group's use of one room, from check-in to checkout | open, checked out | HMS database |
| **Guest** | A person with ID details; required for overnight stays | — | HMS database |
| **Product** | A sellable drink: water, milk, energy drink | active, inactive | HMS database |
| **Stay item** | A product on a stay, with a count | — | HMS database |
| **Price list** | Room pricing rules and product prices | — | HMS database |
| **Payment** | The final price of a stay and its method (cash, bank transfer) | — | HMS database |
| **Booking** | A reservation of a room for a future time | booked, arrived, cancelled [ASSUMPTION: cancel exists] | HMS database |
| **Cost** | Money spent (drink restock, other) | — | HMS database |
| **Note** | Free-form handover or incident text | — | HMS database |

```mermaid
stateDiagram-v2
    [*] --> Ready
    Ready --> Occupied: check in
    Booked --> Occupied: guest arrives
    Ready --> Booked: advance booking
    Occupied --> NeedsCleaning: check out
    NeedsCleaning --> Ready: cleaned
    Ready --> Unavailable: mark with reason
    Unavailable --> Ready: fixed
```

**Seams.** [ASSUMPTION: the app is hosted away from the desk machine, and the desk machine opens it in a browser.]

```mermaid
flowchart LR
    Desk["Desk PC (Windows 7, browser)"] -- HTTPS --> App["HMS web app (React + Spring Boot)"]
    App --> DB[(HMS database)]
```

## Journeys
<!-- open -->

```mermaid
flowchart LR
    A[Guest walks in] --> B[Pick a ready room on main screen]
    B --> C[Check in: hourly or overnight]
    C --> D[Hand over keys]
    D --> E{Overnight?}
    E -- yes --> F[Fill ID form later in the stay]
    E -- no --> G
    F --> G[Add drinks during the stay]
    G --> H[Check out: see suggested price]
    H --> I[Type final price, choose cash or transfer]
    I --> J[Room becomes needs cleaning]
    J --> K[Cleaned: room becomes ready]
```

- **UJ-1 — Walk-in overnight stay:** Grandfather, late evening. Guest arrives without a booking → check in to a ready room as overnight → keys → ID form filled later from the kept ID card → drinks added → checkout with suggested and final price → room needs cleaning. Epics: E01, E02, E03.
- **UJ-2 — Hourly stay turnover:** On a busy day, about 20 stays use 9 rooms. Check in hourly → checkout → needs cleaning → ready → next guest. This loop runs most often. Epics: E01, E03.
- **UJ-3 — Inspector check:** Police ask for everyone who stayed overnight last week → guest list filtered by period → open one guest for ID details and drinks. Epic: E04.
- **UJ-4 — Month-end review:** Money-keeper opens the month or quarter → earned (room + drinks), costs, net, bookings vs walk-ins. Epic: E04.
- **UJ-5 — Advance booking:** Guest reserves a room → room shows booked → guest arrives → stay opens. Epic: E05.

## Capabilities Matrix
<!-- open -->

| ID | Capability | Owning Epics | OKRs Moved |
|---|---|---|---|
| CAP-1 | **Room board** — status of all rooms at a glance | E01, E05 | — |
| CAP-2 | **Stay lifecycle** — check-in, stay type, checkout, cleaning | E01 | — |
| CAP-3 | **Guest records** — ID details for overnight stays | E02 | — |
| CAP-4 | **Billing** — prices, drinks, suggested and final price, payment | E03 | — |
| CAP-5 | **History and reports** — guest history, revenue, costs | E04 | — |
| CAP-6 | **Room exceptions** — bookings, unavailable, notes, borrowed items | E05 | — |

## Epic map
<!-- open -->

Provisional — to confirm.

### E01: Room board and stays
CAP-1, CAP-2. Main screen with the 9 rooms and their status; walk-in check-in, hourly or overnight; checkout; needs cleaning → ready. Done when grandfather can run a stay from check-in to ready without the notebook.

### E02: Guest ID records
CAP-3. Overnight 7-field ID form, fillable any time during the stay. Done when every overnight stay can hold its guest's ID details. Needs Stay from E01.

Saved for this epic:
- Fields in order: ID type, ID number, full name, date of birth, place of birth, gender, nationality.
- The hotel keeps the guest's ID card during the stay, so the form can be filled in later.

### E03: Billing
CAP-4. Price list, one-tap drinks grouped as counts, suggested price, manual final price, payment method. Done when checkout shows a correct suggested price and records the final price and method. Needs Stay from E01.

Saved for this epic:
- Hourly: first 2 hours = 100; each extra hour +10; a new hour counts after a 10-minute grace (2h09 = 100, 2h10 = 110, 3h09 = 110, 3h10 = 120).
- Overnight: check-in from 18:00 and leave before 08:00 = 200; then +20 per hour after a 10-minute grace (08:10–09:00 = 220, 09:10–10:00 = 240); capped at 250 up to 12:00; after 12:00 another +20 (12:10 or 13:00 = 270).
- Overnight with check-in before 18:00 (for example 15:00 in, 08:00 out) = 250.
- Drinks: water 10, milk 20, energy drink 20.
- Prices are a ground rule, not rigid; the manual final price always wins and reports use it.

### E04: History and reports
CAP-5. Guest history list and guest detail; revenue and cost per month and quarter; bookings vs walk-ins; recording costs. Needs data from E01–E03.

### E05: Bookings and room exceptions
CAP-6, CAP-1. Advance bookings, prepaid stays, room unavailable with reason, note block, borrowed items. Needs E01.

## Deferred decisions and risks
<!-- open -->

| ID | Decision or question | Settled by | Needed by |
|---|---|---|---|
| OQ-1 | **Multi-night pricing** — rule for two or more nights | E03 | before E03 |
| OQ-2 | **Desk browser** — which browser runs the app on Windows 7 (current Chrome and Edge no longer support it) | architecture | before E01 |
| OQ-3 | **Hosting** — where the app runs | architecture | before test day one |
| OQ-4 | **Home address** — on the ID form or not (wanted by inspector view) | E02 | before E02 |
| OQ-5 | **Money unit** — prices in thousands of đồng (100 = 100.000đ) [ASSUMPTION] | builder | before E03 |
