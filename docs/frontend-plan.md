# Masar: Frontend Plan

**Source:** `Cairo_Transit_Navigator_Requirements_Simplified (1).pdf` (Draft v3, 19 Dec 2026)
**Covers:** the React frontend, plus the assistant's chat page (section 10). The graph and GraphRAG design is in `graph-plan.md`.
**Does not cover:** the backend, which gets its own plan. Section 9 lists what the frontend needs from it.

## 1. Goals

1. A user can go from "where am I?" to a route with a ticket price without knowing any station names.
2. Arabic (RTL) and English (LTR) both work from the first screen, not as a later addition.
3. The UI never overstates the data: unknown values are shown as unknown.
4. Frontend work can start before the backend exists, using mocked API responses.

## 2. Tech stack

Items marked **(new)** are additions to the PDF's list.

| Need | Choice | Notes |
|---|---|---|
| App | React + TypeScript (strict) + Vite **(new)** | Single-page app; no server rendering needed |
| Routing | React Router **(new)** | Admin pages are lazy-loaded |
| Styling | Tailwind CSS | Use logical classes (`ms-`, `pe-`, `text-start`), never `ml-`/`right-` |
| Server data | TanStack Query | See the caching rules in section 6 |
| Forms | React Hook Form + Zod | Zod also validates API responses |
| Map | MapLibre GL JS + Geolocation API | Lazy-loaded; version 6 supports Arabic labels without a plugin |
| Charts | Recharts | Loaded only on admin pages |
| Translations | i18next + react-i18next **(new)** | `ar` and `en` files |
| API mocks | MSW **(new)** | Same mocks for development and tests |
| Tests | Vitest + Testing Library **(new)**, Playwright | |

No global state library to start with. Server data lives in TanStack Query, the planned trip lives in the URL, and language, theme and login use small React contexts.

## 3. Pages

| Path | Page | Priority |
|---|---|---|
| `/` | Journey planner: form, map and results | Must |
| `/lines`, `/lines/:lineId` | Line list; line details with ordered stops | Must |
| `/stations`, `/stations/:stationId` | Station search; details, lines, interchanges | Must |
| `/fares` | Metro and Monorail price tables | Should |
| `/login`, `/register` | Accounts | Should |
| `/me` | Favourites, saved routes, recent searches | Should |
| `/admin` | Usage dashboard | Should |
| `/admin/users`, `/admin/users/:id` | Users and the stations they use | Should |
| `/admin/network` | Edit stations, lines, transfers and status | Should |
| `/admin/fares`, `/admin/imports`, `/admin/audit` | Prices, imports with validation errors, audit log | Should |
| `/admin/insights` | Centrality and closure impact | Could |
| `/assistant` | GraphRAG chat (section 10) | Experimental |

The planner stores its inputs in the URL, for example `/?from=SADAT&to=JUSTICE_CITY&opt=FASTEST`, so trips can be shared and the back button works. **User coordinates never go in the URL.**

## 4. Main flow: journey planner

1. **Where are you?** "Use my location", tap the map, or search by name. Ask for location permission only after the user presses the button. If they refuse, offer the other two options.
2. **Nearest stations.** Show three selectable rows with the distance, labelled "straight-line distance". The chosen station becomes From.
3. **Destination and preference.** Search for the To station, then choose Fastest, Fewest transfers or Fewest stops.
4. **Result.** Show time, stops, transfers and price, then the steps (ride, transfer, ride), with the route highlighted on the map.

**Layout:** on desktop, a side panel next to the map. On mobile, the form and results come first with the map in a collapsible area. The step list must be fully usable without the map.

### States to design

| Situation | What the user sees |
|---|---|
| Location denied, timed out or unavailable | Short explanation, plus map tap and search |
| User is far from every station | The nearest stations with their real distances, and a note |
| From and To are the same | Inline form error; no request sent |
| No route | "No route found", with a prompt to try another station |
| Fare is `null` | "Price not available", never `0 EGP` |
| Walking or travel time is `null` | "Time not available", never `0 min` |
| `TOPOLOGY_ONLY` | Stops and transfers, without a confident time |
| `ESTIMATED` / `SCHEDULE_BASED` | Time with a visible "estimate" / "based on schedule" label |
| Metro + Monorail trip | Two ticket prices and the total |
| Closed or planned station | Status badge; not selectable for a trip |
| API or map tiles fail | Retry option; the rest of the page still works |

## 5. Languages, accessibility and design

**Arabic and English**
- Set `lang` and `dir` on `<html>`; remember the user's choice.
- Mirror arrows and step direction in RTL. Do not mirror the map.
- Format numbers, dates and EGP through `Intl`. Decide once whether Arabic uses Arabic-Indic or Western digits.
- Use i18next plural rules: Arabic has six plural forms ("محطة", "محطتان", "محطات").
- MapLibre 6 draws Arabic by itself, so no RTL text plugin is needed.
- The backend owns spelling-tolerant search, so every screen gives the same results.

**Accessibility**
- Line colour is never the only cue: always show the line name or number too.
- Station search follows the combobox keyboard pattern.
- Results are announced to screen readers; focus moves sensibly after a search.
- Target WCAG 2.2 AA contrast, including text on line colours.
- Touch targets are at least 44x44 px. Motion respects the reduced-motion setting.
- The map has zoom buttons, keyboard panning and focusable markers. Dragging is never the only way to do something.

### Visual direction

Designed with Codex, using the team's blue, black and green palette.

**Idea: Masar feels like part of Cairo's station signage.** It should work one-handed on a crowded platform. Three elements carry the identity, and everything else stays quiet:

1. **The station sign.** Bold station name with the other language directly beneath.
2. **The interchange.** A double-ring symbol with a clear "change here" instruction.
3. **The ticket.** The fare breakdown, set apart by a perforated line.

**Colours:** blue-black for text and dark backgrounds, deep blue for actions, green for selection and success.

| Token | Light | Dark | Use |
|---|---|---|---|
| `ground` | `#EDF4F5` | `#071318` | Page background |
| `surface` | `#FFFFFF` | `#0F222A` | Panels, forms |
| `ink` | `#08161F` | `#E8F3F2` | Main text |
| `muted` | `#465C68` | `#A3BAC0` | Secondary text |
| `border-strong` | `#6F858F` | `#5F7C86` | Input borders |
| `action` | `#0B4F6C` | `#6CC5E8` | Main buttons, links, focus ring |
| `on-action` | `#FFFFFF` | `#071318` | Text on main buttons |
| `accent` | `#0B6E4F` | `#5FD3A3` | Selected, open, success |
| `warning` / `warning-bg` | `#7B4600` / `#FFEFCC` | `#FFDA89` / `#412F13` | Estimates, planned service |
| `danger` / `danger-bg` | `#96251E` / `#FFE9E3` | `#FFB5A8` / `#4A2423` | Errors, closures |

- Calculated contrast is at least 5.6:1 for text and at least 3.4:1 for input borders, in both themes.
- Amber and red appear only as warnings, so they stand out from the blue-green palette.
- Line colours come from the API and are used only for lines. **A line may itself be blue or green**, so every rail also carries a line badge, and `action` and `accent` are never used to draw a rail.
- Blue and green can look alike to some users, so selected items also get a tick or a thicker border.
- Avoid blue-to-green gradients: they look generic and compete with the line colours.

**Type:** IBM Plex Sans Arabic + IBM Plex Sans, self-hosted in weights 400, 500 and 700. Use tabular numbers for fares and times. Never letter-space Arabic.

| Role | English size/line | Arabic size/line | Weight |
|---|---|---|---|
| Fare, main figure | 32/38 | 32/44 | 700 |
| Page heading | 26/32 | 28/40 | 700 |
| Station name | 20/26 | 22/34 | 700 |
| Instruction | 17/24 | 18/30 | 500 |
| Body | 16/24 | 16/28 | 400 |
| Label | 14/20 | 14/24 | 500 |

**Shape:** spacing 4, 8, 12, 16, 24, 32, 48 px. Radius 4 px for labels, 8 px for controls, 12 px for panels. Controls are 52 px high. Shadows only on dropdowns, dialogs and map overlays.

**Motion:** an optional 180 ms reveal of the result. Riders should see instructions immediately.

### Wireframes

Stations, counts and prices are illustrative; real values come from the API.

```text
MOBILE: before search                 MOBILE: result
+------------------------------+      +------------------------------+
| MASAR  مسار        عربي  [=] |      | < Sadat to Abbassia   [Edit] |
|                              |      | 6 stops      1 change        |
| Where are you going?         |      | Time not available           |
| +--------------------------+ |      |------------------------------|
| | O  From             [<>] | |      | O  Sadat / السادات           |
| | |                        | |      | |  Line 2, towards ...       |
| | O  To                    | |      | |  Show stops v              |
| +--------------------------+ |      | @  Ataba / العتبة            |
| [My location]  [Pick on map] |      | +--@ CHANGE TO LINE 3        |
|                              |      |    |  towards ...            |
| Route preference             |      |    |  Show stops v           |
| [Fastest                  v] |      |    O  Abbassia / العباسية    |
| [        Find route        ] |      | - - - - - ticket - - - - - - |
|                              |      | Metro                 10 EGP |
| Nearby stations              |      | Standard single ticket       |
| O  Station A           420 m |      |                              |
| O  Station B           680 m |      | [View map]      [Save route] |
| Straight-line distance       |      +------------------------------+
+------------------------------+

DESKTOP
+----------------------------------------------------------------+
| MASAR مسار     Plan  Lines  Stations  Fares     عربي   Account |
+--------------------------+-------------------------------------+
| From / To / preference   |                                     |
| [ Find route ]           |            Muted basemap            |
|--------------------------|       selected route in colour,     |
| Summary                  |          other lines faded          |
| Route strip              |                                     |
| Ticket                   |                       [+] [-] [GPS] |
+--------------------------+-------------------------------------+
```

The desktop panel is 400-440 px wide and scrolls separately. In Arabic it moves to the right. Nearby stations appear only after the user gives a location.

### Route strip rules

| Situation | Treatment |
|---|---|
| Riding | Thick rail in the line colour, line badge, direction of travel |
| Changing lines | Double ring, offset rail, explicit instruction, walking time if known |
| More than three stops in between | Collapsed; expands in place |
| Unknown time | "Time not available" once in the summary, not beside every stop |
| Closed station | Broken rail, crossed marker and text |
| Planned service | Dashed rail with a "Planned" label |
| Pale line colour | Add a dark outline to the rail; never change the colour itself |
| Arabic | Rail on the right, connector mirrored, journey still reads top to bottom |

Core components: `StationCombobox`, `LocationPicker`, `NearbyList`, `JourneyForm`, `JourneySummary`, `RouteStrip`, `FareTicket`, `NetworkMap`, `ServiceNotice`, `AssistantMessage`.

## 6. Data and API rules

- One typed API client handles the base URL, login token, errors and Zod parsing. Components never call `fetch` directly.
- Once the backend publishes an OpenAPI file, generate the types from it and keep Zod only where runtime checks matter.
- The frontend displays prices and station counts; it **never calculates them**.

| Data | Caching |
|---|---|
| Lines, stations, map network, fares | Long cache; clear after an admin edit |
| Station search | Debounced; cancel outdated requests |
| Nearby stations | Not persisted; coordinates kept in memory only |
| Route plan | **No automatic refetch or retry** |
| Admin analytics | Short cache with a manual refresh |

> **Why route plans are special:** every `POST /routes/plan` records a `TripSearch`. TanStack Query's default refetch and retry behaviour would create fake searches and corrupt the admin analytics. Reloading a shared URL also plans again, so the backend should accept a request ID to detect duplicates.

**Login:** hold the short-lived access token in memory, not `localStorage`. Staying logged in after a page reload needs a refresh token in an `HttpOnly` cookie, which the PDF's API does not include yet. Hiding admin pages in the UI is for convenience only; the backend must enforce the ADMIN role.

**Environment variables:** everything starting with `VITE_` is visible to users. A map tile key is acceptable if restricted by domain. LLM or database keys must never be there.

## 7. Folder structure

```text
frontend/
  src/
    app/            # router, providers, layouts, error boundary
    features/
      planner/      # form, nearest stations, results, steps
      map/          # MapLibre wrapper, layers, route highlight
      stations/
      lines/
      fares/
      auth/
      account/
      admin/
      assistant/    # GraphRAG chat, behind a feature flag
    shared/
      api/          # client, schemas, query keys
      ui/           # buttons, inputs, badges, dialogs
      i18n/         # setup, ar.json, en.json
      lib/          # formatting helpers
    mocks/          # MSW handlers and fixtures
  e2e/              # Playwright
```

Each feature owns its components, hooks and tests. Features share code through `shared/` rather than importing each other's internals.

## 8. Build phases

Each phase ends with something that can be demonstrated. Arabic, keyboard use and failure states are checked in every phase, not only in F7. Connect one real journey to the backend as soon as it is available, without waiting for F4.

### F0. Foundation (Must)
- [x] Vite, TypeScript, Tailwind, linting, router and Query provider
- [x] Arabic/English switch with working RTL
- [x] Design tokens for light and dark, IBM Plex fonts and the route strip, reviewed in Arabic and English
- [ ] Agree the API contract: schemas, nullable fields and error codes
- [ ] Map spike: Arabic labels, tile provider, speed on a low-end phone
- [x] API client, MSW mocks, base UI components
- [ ] CI: lint, type-check, tests, build

**Done when:** the empty app shell runs in both languages and CI passes.

### F1. Journey planner on mock data (Must)
- [x] Station search, From/To form, route options
- [x] Nearest-stations flow with all location failure cases
- [x] Results: summary, steps, fare, estimate label
- [ ] Every state listed in section 4

**Done when:** a complete trip can be planned by keyboard alone, in both languages.

### F2. Map (Must)
- [x] Coloured lines, station markers, route highlight, attribution
- [x] Tap to set location; user's point and chosen station shown
- [ ] West Nile Monorail visually marked as planned

**Done when:** the planner and map stay in sync, and the planner still works if the map fails.

### F3. Explorer (Must)
- [x] Line and station pages, interchanges, transfer options
- [x] Fares page

### F4. Real backend (Must)
- [ ] Replace mocks endpoint by endpoint; keep them for tests
- [ ] Fix contract differences; confirm one search records one `TripSearch`

**Done when:** the main journey passes in Playwright against the real backend.

### F5. Accounts and admin (Should)
- [ ] Login, favourites, saved routes, recent searches
- [ ] Admin editing, status changes, fares, imports, audit log

### F6. Analytics (Should / Could)
- [ ] Top stations, top trips, peak hours, user profiles. Labels say **"searches"**, never "riders"
- [ ] Centrality and before/after view of a station closure

### F7. Polish (Must)
- [ ] Accessibility check, slow-network and mobile tests, demo data
- [ ] Dark mode switch (Could); the colours already exist from F0

### F8. GraphRAG assistant (Experimental)
- [ ] See section 10 and `graph-plan.md`. The prototype can start now; the website part starts after F4 so it cannot delay the Must items.

### Tests

| Level | Focus |
|---|---|
| Unit | Formatting, plurals, `null` handling, schemas |
| Component | Route strip in both directions, planner form, station search, results states |
| End to end | Plan a trip; location denied; Arabic trip; admin closes a station and the route changes |

## 9. What the frontend needs from the backend plan

These are gaps or conflicts in the PDF.

1. **`originMethod` in the plan request.** `TripSearch` stores it, but the request example omits it.
2. **Nearby search leaks coordinates into logs.** `GET /stations/nearby?lat=&lon=` puts them in the query string, which servers commonly log. Use `POST`, or strip them from logs, to keep the "not stored" promise.
3. **Anonymous session.** Who creates `sessionId`, and is it a cookie or a header?
4. **Alternative routes.** The response holds one route. Returning a `routes` array from day one avoids a breaking change.
5. **Route steps.** Each ride needs its ordered stops and direction to draw the steps and highlight the map.
6. **Nullable fields.** `fare.total`, prices and durations must be `null` when unknown, not `0`.
7. **Missing endpoints.** Admin create/edit for stations, lines and transfers; audit log; import validation results; recent searches; removing favourites and saved routes; token refresh and logout.
8. **One error format.** A stable error code the UI can translate, for example `NO_ROUTE` or `STATION_CLOSED`.
9. **Names in both languages** in every response that mentions a station or line.
10. **Duplicate-safe planning.** Accept a unique ID per intentional search, so a retry or a reopened link is not counted twice.
11. **What "Fastest" means without times.** Return the preference requested, the one actually applied, and why they differ.
12. **Landmark search.** Users may know "Cairo University" but not its station. Let search return landmarks with their nearby stations.
13. **Data versions.** Return network and fare versions so the UI can spot outdated routes and prices.

## 10. Assistant page

How the graph, vector search and Gemini work is in [`graph-plan.md`](graph-plan.md). This section covers only the screen.

### Chat interface

The assistant is a **station information desk**, in the same visual style as the planner.

```text
+--------------------------------+   +--------------------------------+
| < Masar assistant         عربي |   | Daily AI limit reached         |
| AI answers from network data   |   |                                |
|                                |   | You can still plan trips,      |
|   How do I get to Abbassia     |   | check fares and find stations. |
|   from Sadat?                  |   |                                |
|                                |   | [ Open journey planner ]       |
| Stations found, route found  v |   | [ Search stations      ]       |
| +----------------------------+ |   +--------------------------------+
| | Sadat to Abbassia          | |
| | Change at Ataba            | |   Arabic:
| | 6 stops, 1 change, 10 EGP  | |   تم استنفاد الحد اليومي للمساعد الذكي.
| | [ Open in planner ]        | |   لا يزال بإمكانك تخطيط رحلتك
| +----------------------------+ |   ومعرفة أسعار التذاكر والبحث عن المحطات.
| Sources (3)                  v |
| [ Ask about your trip    ] [>] |
+--------------------------------+
```

- [ ] `/assistant` page behind `VITE_ENABLE_ASSISTANT`
- [ ] One status line that changes with real progress; stop and retry buttons
- [ ] Route card reuses `JourneySummary`, `RouteStrip` and `FareTicket`; opening it in the planner does not record a second search
- [ ] Sources come from the retrieved nodes, not from links written by Gemini
- [ ] Separate messages for the daily limit, "too many requests, wait a moment" and network errors
- [ ] If quota runs out midway, keep any route card or facts already found
- [ ] Plain text or sanitised Markdown only, never raw HTML
- [ ] Notice: AI-generated, sent to Google, do not enter personal information

Proposed endpoint: `POST /api/v1/assistant/chat`, streaming `status`, `text`, `route`, `sources`, `error` and `done` events. Read it with `fetch`, because the browser's `EventSource` cannot send a POST body.

## 11. Decisions needed

| # | Question | Suggestion |
|---|---|---|
| 1 | Map tile provider? | Compare free tiers; check Arabic labels and attribution |
| 2 | Digits in Arabic mode? | Western digits, applied everywhere |
| 3 | How do logins survive a reload? | `HttpOnly` refresh cookie |

## References

- [MapLibre GL JS documentation](https://maplibre.org/maplibre-gl-js/docs/)
