# Masar (مسار) — Project Presentation

> A Cairo Metro + Monorail journey planner built on Neo4j.
> **Advanced Databases — Final Project**

Each `---` is a slide boundary. Works plain in a browser; pastes cleanly into Marp, Slidev, or reveal.js.

---

## Slide 1 · Title

# Masar (مسار)
### Cairo Metro + Monorail Journey Planner on a Graph Database

**Course:** Advanced Databases
**Term:** _____
**Instructor:** _____

**Team:**
- Name 1 — role (backend / routing)
- Name 2 — role (frontend / UX)
- Name 3 — role (GraphRAG / Gemini)
- Name 4 — role (admin / analytics)

---

## Slide 2 · One-sentence summary

**Masar plans trips on Cairo's Metro and Monorail, calculates fares, answers questions in Arabic and English, and runs entirely on a Neo4j graph database — one tool for routing, analytics, auth, and AI retrieval.**

---

## Slide 3 · Problem statement

Cairo has **3 Metro lines + East Nile Monorail**, serving millions daily. Current apps have gaps:

- Visitors don't know station names, only **landmarks** ("the museum", "the stadium")
- **Arabic/English** search is awkward — spelling varies, no fuzzy matching
- **Fare calculation** is tiered and mode-specific; manual calculation is error-prone
- **No analytics** for operators — no way to see demand patterns
- **AI chatbots invent** fake stations, lines, and prices

> Users need a bilingual, location-aware trip planner that is **grounded in real network data** and trustworthy.

---

## Slide 4 · Why a graph database?

A metro network **is** a graph. Stations are nodes; tracks are edges; interchanges are shared vertices.

| Task | SQL approach | Graph approach |
|---|---|---|
| Shortest path | Recursive CTE, N joins | `shortestPath((a)-[:NEXT*]-(b))` — one line |
| Interchange detection | Self-join station table | Match stations with >1 `StopOnLine` |
| "Stations near Line 2" | Multi-table join | 3-hop pattern match |
| "Important stations" | Hand-rolled heuristic | `gds.betweenness.stream()` — built-in |

**The query language (Cypher) matches how we think about the problem.**

---

## Slide 5 · High-level solution

```
┌─────────────────────────────────────────────┐
│  React + TypeScript (Vite)                  │  ← browser
│  • Journey planner, map, lines, stations    │
│  • Account (favourites, saved routes)       │
│  • Admin dashboard                          │
│  • Gemini assistant                         │
└─────────────────┬───────────────────────────┘
                  │  HTTPS, JWT, HttpOnly cookie
┌─────────────────▼───────────────────────────┐
│  Spring Boot 4 (Java 21)                    │
│  • REST API /api/v1/**                      │
│  • Auth (JWT + BCrypt)                      │
│  • Routing (Cypher + GDS Dijkstra)          │
│  • Fare calculator                          │
│  • GraphRAG orchestrator                    │
└─────────────────┬───────────────────────────┘
                  │  Bolt protocol
┌─────────────────▼───────────────────────────┐
│  Neo4j 5 + GDS + Vector Index               │
│  • Transport network (Station, Line, Stop…) │
│  • User data (User, Credential, Favourite…) │
│  • Analytics (TripSearch, Route…)           │
│  • GraphRAG (Landmark, Chunk, embedding…)   │
└─────────────────────────────────────────────┘
       ↑                                   ↑
       │ embed_content                     │ generateContent
       └───── Google Gemini API ───────────┘
```

---

## Slide 6 · Graph schema (one picture)

```
                    ┌──────┐            ┌──────────┐          ┌─────────┐
                    │ Line │─HAS_STOP──▶│StopOnLine│◀─AT─────▶│ Station │
                    └──┬───┘            │          │          └────┬────┘
                       │                │          │               │
                 USES_FARE              │          │             NEAR
                       ▼                │          │               ▼
                 ┌───────────┐          └────┬─────┘          ┌──────────┐
                 │ FareTable │               │                │ Landmark │
                 └─────┬─────┘           NEXT│                └─────┬────┘
                   HAS_BAND          TRANSFER_TO                   ABOUT
                       ▼                 (loops)                    ▲
                 ┌───────────┐                                      │
                 │ FareBand  │                                 ┌────┴────┐
                 └───────────┘                                 │  Chunk  │
                                                              │  +vector│
                                                              └────┬────┘
    ┌──────┐               ┌───────────┐                           │
    │ User │─HAS_CREDENTIAL─▶│Credential│                      HAS_CHUNK
    └──┬───┘               └───────────┘                           ▲
       │                                                           │
     FAVORITE       SAVED       SEARCHED          SOURCED_FROM ┌───┴────┐
       ▼              ▼            ▼                            │Document│
   ┌───────┐    ┌───────┐    ┌───────────┐                     └────────┘
   │Station│    │ Route │    │TripSearch │
   └───────┘    └───────┘    └─────┬─────┘
                                   │
                              FROM │ TO    RESULTED_IN
                              ▼  ▼          ▼
                            (Station)     (Route)
```

- **Blue** (Transport): `Line`, `StopOnLine`, `Station`, `Landmark`
- **Purple** (Fares): `FareTable`, `FareBand`
- **Green** (Users): `User`, `TripSearch`, `Route`, `Favorite`, `Saved`
- **Red** (Auth): `Credential`
- **Orange** (GraphRAG): `Chunk` (with vector embedding), `Document`

---

## Slide 7 · The key trick — `StopOnLine`

One physical station can serve multiple lines. **Sadat** is on Line 1 **and** Line 2.

If we used one `Station` per physical place, we couldn't tell:
- *Passing through* Sadat on Line 1 (no transfer)
- *Changing lines* at Sadat from Line 1 to Line 2

**Solution:** one `StopOnLine` node per (station, line) pair.

```
(Line1)-[HAS_STOP]→(SADAT_L1)─┐
                              ├─[AT_STATION]→(Sadat)
(Line2)-[HAS_STOP]→(SADAT_L2)─┘

(SADAT_L1)─[TRANSFER_TO]─(SADAT_L2)     ← this edge = "change lines"
```

Counting transfers = counting `TRANSFER_TO` edges in the path. Elegant.

---

## Slide 8 · Features delivered

### For the traveller
| Feature | Status |
|---|---|
| GPS / "nearest 3 stations" | ✅ |
| Bilingual station & line search (Arabic + English, fuzzy) | ✅ |
| Journey planner (3 optimisations) | ✅ |
| Fare calculation (Metro + Monorail, tiered) | ✅ |
| Interactive map with highlighted route | ✅ |
| Register / log in / stay signed in | ✅ |
| Favourite stations | ✅ |
| Save route | ✅ |
| Recent searches | ✅ |
| **Gemini assistant** (natural-language Q&A) | ✅ |
| Arabic (RTL) + English (LTR), seamless switch | ✅ |

### For the admin
| Feature | Status |
|---|---|
| Role-based protection (`ROLE_ADMIN`) | ✅ |
| Overview dashboard (users, searches, routes…) | ✅ |
| Top stations (bar chart) | ✅ |
| Top trips (ranked list) | ✅ |
| Busiest interchanges (dual-bar chart + table) | ✅ |
| Peak hours (area chart + heatmap) | ✅ |
| Landmarks list | ✅ |
| Users table (per-user activity) | ✅ |

---

## Slide 9 · Algorithms — journey planning

| User preference | Algorithm | Where in code |
|---|---|---|
| **Fewest stops** | BFS via Cypher `shortestPath` on `[:NEXT\|TRANSFER_TO*]` | `PathFinder.findFewestStops` |
| **Fastest** | GDS **Dijkstra** weighted by `travelTimeSec + walkingTimeSec` | `PathFinder.findDijkstra(WEIGHT_FAST)` |
| **Fewest transfers** | GDS **Dijkstra** weighted by `transferWeight` (1 for NEXT, 10 000 for TRANSFER_TO) | `PathFinder.findDijkstra(WEIGHT_TRANSFER)` |

Two tricks that make this work:

1. **`DurationEstimator`** fills in travel times from geographic distance when the real schedule isn't known. The route is tagged `TOPOLOGY_ONLY` vs `ESTIMATED` vs `SCHEDULE_BASED` so the UI never claims precision it doesn't have.
2. **`GraphProjectionService`** keeps an in-memory GDS projection called `masar_transit` with two weight properties on every edge, so Dijkstra switches between "fastest" and "fewest transfers" by passing a different `relationshipWeightProperty`.

---

## Slide 10 · Algorithms — analytics (admin)

| Dashboard section | Query / algorithm |
|---|---|
| Top stations | Count `(:TripSearch)-[:FROM\|TO]->(:Station)`, order DESC |
| Top trips | Group `TripSearch` by (from, to) pair, order DESC |
| Peak hours | Group `TripSearch` by (`hour`, `dayOfWeek`) — rendered as heatmap and 24-hour area chart |
| Busiest interchanges | Count distinct Lines per Station where > 1; join with routes passing through |
| Landmarks | List `Landmark` nodes with their `main` station via `:NEAR {main: true}` |
| (Planned) Centrality | `gds.betweenness.stream('masar_transit')` → which stations hold the network together |
| (Planned) Closure impact | Re-project GDS graph excluding a station, diff route times |

---

## Slide 11 · GraphRAG — assistant

Full slide deck in [`graphRag-presentation.md`](./graphRag-presentation.md). The one-slide summary:

```
Question → [ Vector search : find chunks by meaning ]
         → [ Graph expansion: follow Chunk→Landmark→Station→Line ]
         → [ Build FACTS block ]
         → [ Gemini: write answer ONLY from FACTS ]
         → Answer + citations
```

- **Why not plain LLM?** It invents stations and prices.
- **Why not plain vector search?** It finds *text*, not *connected* facts.
- **Why both?** Vectors find "a view over the city"; the graph adds "which line reaches it and whether it's open".

Grounding guarantees:
- Assistant never reads `User`, `Credential`, `TripSearch` nodes
- If the retriever returns nothing, the LLM is told to say "I don't know"
- Rate-limited to 10 questions per minute and 100 per day for each IP, to protect the shared Gemini quota

---

## Slide 12 · Sample Cypher — the "wow" moments

### Fewest stops from Sadat to Abbassia

```cypher
MATCH (a:Station {stationId:'SADAT'})<-[:AT_STATION]-(sa:StopOnLine),
      (b:Station {stationId:'ABBASSIA'})<-[:AT_STATION]-(sb:StopOnLine)
MATCH p = shortestPath((sa)-[:NEXT|TRANSFER_TO*..60]->(sb))
RETURN [n IN nodes(p) | n.stopOnLineId] AS path, length(p) AS hops;
```

### Fastest (GDS Dijkstra)

```cypher
MATCH (sa:StopOnLine)-[:AT_STATION]->(:Station {stationId:$from}),
      (sb:StopOnLine)-[:AT_STATION]->(:Station {stationId:$to})
CALL gds.shortestPath.dijkstra.stream('masar_transit', {
  sourceNode: sa, targetNode: sb,
  relationshipWeightProperty: 'fastWeight'
}) YIELD nodeIds, totalCost
RETURN nodeIds, totalCost;
```

### Fare lookup for one leg

```cypher
MATCH (:Line {lineId:$lineId})-[:USES_FARE]->(:FareTable)-[:HAS_BAND]->(b:FareBand)
WHERE b.maxStations >= $stationCount
RETURN b.priceEgp ORDER BY b.maxStations LIMIT 1;
```

### 3 nearest OPEN stations to a GPS point

```cypher
WITH point({latitude:$lat, longitude:$lon}) AS me
MATCH (s:Station {status:'OPEN'})
WITH s, point.distance(s.location, me) AS metres
ORDER BY metres LIMIT 3
RETURN s.stationId, s.nameEn, round(metres) AS metresAway;
```

### GraphRAG retrieval (vector + graph expansion)

```cypher
CALL db.index.vector.queryNodes('chunk_embedding', 5, $qVec) YIELD node AS c, score
MATCH (c)-[:ABOUT]->(l:Landmark)<-[n:NEAR]-(s:Station {status:'OPEN'})
OPTIONAL MATCH (s)<-[:AT_STATION]-(:StopOnLine)<-[:HAS_STOP]-(line:Line)
RETURN l.nameEn, s.nameEn, n.distanceM, collect(DISTINCT line.name) AS lines, score;
```

### Usage recording (admin analytics source)

```cypher
MATCH (u:User {userId:$uid}), (from:Station {stationId:$from}), (to:Station {stationId:$to})
CREATE (t:TripSearch {at:datetime(), optimization:$opt, hour:datetime().hour, dayOfWeek:datetime().dayOfWeek})
CREATE (u)-[:SEARCHED]->(t)-[:FROM]->(from), (t)-[:TO]->(to);
```

---

## Slide 13 · Tech stack — one page

| Layer | Tool | Why |
|---|---|---|
| Browser UI | React 19 + TypeScript + Vite | Fast dev loop, strict typing |
| Styling | Tailwind CSS | Logical props (`ms-`, `pe-`) → RTL for free |
| Server state | TanStack Query | Caching, dedupe, no `TripSearch` double-counting |
| Validation | Zod | Runtime-safe API contracts (frontend) |
| Map | MapLibre GL + OpenStreetMap + OpenFreeMap tiles | Open data, Arabic labels native |
| Charts | Recharts | Composable React charts |
| API | Spring Boot 4 (Java 21) | Mature, team-known |
| Security | Spring Security 7 + JWT + BCrypt(12) | Standard hardening |
| DB access | Spring Data Neo4j | `@Node`/`@Relationship` + raw Cypher |
| **Database** | **Neo4j 5 + GDS + Vector Index** | One DB for everything |
| LLM | Google Gemini (`gemini-3.5-flash-lite`) | Free tier, Arabic support |
| Dev infra | Docker Compose, Maven Wrapper | Works on Windows/Mac/Linux |
| Tests | JUnit 5, Testcontainers Neo4j, Vitest + MSW, Playwright | Unit → integration → E2E |

---

## Slide 14 · Security & privacy

- **BCrypt(12)** password hashing, stored on a **separate `Credential` node** (analytics queries never touch it)
- **Short-lived JWT** access token (15 min) + **HttpOnly** refresh cookie (30 days, rotating on each use)
- **Login rate-limit** 5 attempts / IP / minute
- **Admin role** enforced in two places (Spring Security matcher + `@PreAuthorize`)
- **GPS coordinates are never stored** — used for one nearest-station query, immediately discarded
- **Assistant never reads user data** — the fact retriever is restricted to Transport + GraphRAG nodes
- **Gemini quota** — per-IP rate limit (10/minute, 100/day) protects shared allowance
- **Secrets** — `JWT_SECRET`, `GEMINI_API`, `NEO4J_PASSWORD` in `.env` (gitignored), never in `VITE_*` vars

---

## Slide 15 · Internationalisation

- **Full Arabic + English UI** — switch in header, instant
- Direction flip (`dir="rtl"`) propagates through Tailwind logical classes
- **Arabic fuzzy search** via Neo4j full-text index (`station_names`, `line_names`)
- Admin day-of-week labels use `Intl.DateTimeFormat` — localised automatically
- The assistant replies in the question's language (prompt instruction)

---

## Slide 16 · Live demo script (10 minutes)

1. **Journey planner (1 min)** — Sadat → Justice City, "Fewest transfers". Show route card, fare split (Metro 10 + Monorail 80 = 90 EGP total), map highlight.
2. **Arabic flip (30s)** — toggle عربي; the whole UI mirrors, including the fare ticket.
3. **GPS → nearest (1 min)** — click "My location", pick a station, plan.
4. **Register + favourite (1 min)** — sign up, visit a station, heart it, go to `/me`.
5. **Save route (30s)** — plan a trip, click "Save route", see it on `/me`.
6. **Assistant — info question (1 min)** — "Which lines serve Sadat?" → grounded answer with sources.
7. **Assistant — place question (1 min)** — "ما أقرب محطة للمتحف المصري؟" → Sadat (about 430 m in a straight line).
8. **Assistant — trip question with GPS (1 min)** — "How do I get to Abbassia?" → ASK_ORIGIN → tap "Use my location" → full route.
9. **Admin dashboard (2 min)** — promote your user to ADMIN via Neo4j Browser, log back in, show the shield icon, scroll the dashboard: overview, top stations chart, peak hours area chart, interchanges dual bars, landmarks table.

---

## Slide 17 · What makes this project interesting academically

1. **Polyglot concerns in one database** — routing, auth, analytics, and vector retrieval all live in Neo4j. We don't juggle 3 data stores.
2. **`StopOnLine` modelling choice** — the right abstraction turns "count transfers" from a procedural loop into a pattern match.
3. **GDS + Cypher hybrid** — fewest stops is pure Cypher; fastest and fewest-transfers use GDS Dijkstra. Same graph, different weights.
4. **GraphRAG with grounding rails** — vector search finds candidates, graph expansion adds structural facts, LLM is told it can only answer from facts. Real citations, no hallucinated stations.
5. **In-memory GDS projection** is rebuilt reactively when a station status changes — concrete use-case for a feature usually taught in isolation.

---

## Slide 18 · Honest limitations

- Sample data (station coordinates + Line 3 branching + Monorail) comes from unverified sources — every seeded node is tagged `DataSource {name:'SAMPLE'}`
- Travel times are **estimated** from geographic distance (`DurationEstimator`); no real schedule data wired yet
- **Admin cannot edit stations** yet — read-only dashboard; CRUD is a follow-up
- Gemini free-tier quota (~500 requests/day) — rate-limited per IP; will exhaust if 50 users all ask 10 questions
- GraphRAG place index covers 25 landmarks only (seeded from `graphrag/data/places.json`); scaling to all of Cairo needs a one-off re-embed

---

## Slide 19 · Future work

1. Admin station CRUD + **"close a station, see which trips break"** demo via GDS reprojection
2. **Centrality** — `gds.betweenness` to find structurally important stations (dashboard widget)
3. **Yen's K-shortest** — "show me 2–3 alternative routes"
4. Real schedule import (GTFS from Transport for Cairo) → flip `estimateType` to `SCHEDULE_BASED`
5. Tool-calling Gemini: let it call `planRoute` / `getFare` itself (within rate limit)
6. Mobile PWA shell with offline caching of the line map
7. Benchmark report: same queries on Neo4j vs. PostgreSQL (for the Advanced DB final writeup)

---

## Slide 20 · Q&A — likely questions

| Q | A |
|---|---|
| **Why not PostgreSQL?** | Routing needs recursive paths of unknown length. CTEs work but are slower and harder to read than a graph pattern. We also get vector search and graph algorithms built in. |
| **Isn't Neo4j slow at scale?** | For this project (~100 stations, thousands of nodes) it's trivial. Real-world transit networks (NYC: ~500 stations, 40k edges) fit comfortably in a single Neo4j instance per their case studies. |
| **What stops Gemini from hallucinating?** | The system prompt says *"answer only from FACTS below"*; FACTS come from Cypher queries against our graph; retrieval touches only Transport + GraphRAG nodes, not user data; every cited source is a real `Landmark` or `Station` node. |
| **Why in-memory GDS projection?** | Dijkstra on a persistent graph is slower per query. GDS copies the needed subgraph into memory once and reuses it. We re-project when station status changes. |
| **How are passwords stored?** | BCrypt with cost 12, on a separate `Credential` node so analytics queries that iterate `User` never accidentally read the hash. Refresh tokens are hashed with SHA-256 before storage. |
| **Why vector search in Neo4j?** | Keeps retrieval and graph expansion in one query. No ID sync between a vector DB and the graph DB. For 50 chunks the performance tradeoff is irrelevant. |

---

## Slide 21 · Thank you

- **Repo:** <https://github.com/Ayat237/Masar>
- **Live demo:** _(reserve your URL if deployed)_
- **Report:** `docs/` folder — `graph-plan.md`, `graphRag-plan.md`, `backend-plan.md`, `frontend-plan.md`
- Questions?

---

## Appendix A · File map (where things live)

```
Masar/
├── masar-backend/                    Spring Boot 4 (Java 21)
│   ├── config/SecurityConfig         JWT + CORS + role matcher
│   ├── auth/                         Register, login, refresh, logout, rate-limit
│   ├── user/                         User, Credential, RefreshToken
│   ├── station/, line/, fare/        Transport domain + queries
│   ├── routing/                      PathFinder, LegBuilder, FareCalculator,
│   │                                 GraphProjectionService, DurationEstimator,
│   │                                 UsageRecorder
│   ├── me/                           Favourites, saved routes, recent searches
│   ├── admin/                        Analytics + user management (ROLE_ADMIN)
│   ├── assistant/                    GeminiClient, PlaceSearch, QuestionReader,
│   │                                 AssistantService, UnclearPlace
│   └── seed/                         SampleNetwork, SeedLoader, LineTiming
│
├── frontend/                         React 19 + TypeScript
│   └── src/features/
│       ├── planner/                  Journey planner + map
│       ├── stations/, lines/, fares/ Explorer pages
│       ├── auth/                     Login, Register
│       ├── account/                  Favourites, Saved routes, Favourite/Save buttons
│       ├── admin/                    Dashboard (AdminPage, AdminAnalytics, AdminUsers)
│       └── assistant/                Chat with AskOrigin, AskWhich, PlaceList
│
├── graphrag/                         Python — one-off embedder for places.json
│   ├── load.py                       Embeds passages via Gemini, writes to Neo4j
│   ├── evaluate.py                   Benchmark with/without retrieval
│   └── data/                         places.json, questions.json, replies.json
│
├── infra/docker-compose.yml          Neo4j 5.26 Community + APOC + GDS
│
└── docs/                             Planning + report material
    ├── backend-plan.md               Original backend design
    ├── frontend-plan.md              Screen designs + build phases
    ├── graph-plan.md                 Graph model + GraphRAG design
    ├── graphRag-plan.md              GraphRAG implementation detail
    ├── graphRag-presentation.md      GraphRAG-specific slides
    ├── landmarks.md                  Landmark data notes
    └── presentation.md               ← this document
```

---

## Appendix B · Glossary for the audience

| Term | Plain meaning |
|---|---|
| **Node / Relationship** | A thing / a line between two things |
| **Cypher** | Neo4j's query language — like SQL for graphs |
| **StopOnLine** | A station *as it appears on one specific line* (Sadat on L1 is a different StopOnLine than Sadat on L2) |
| **BFS** | Breadth-first search — finds the path with the fewest edges |
| **Dijkstra** | Weighted shortest-path algorithm — finds the path with the lowest total cost |
| **GDS** | Graph Data Science — Neo4j's library of ready-made algorithms |
| **GraphRAG** | Retrieval-Augmented Generation that uses both text similarity (vectors) and graph structure |
| **Vector index** | A fast lookup for "find text semantically similar to this" |
| **JWT** | A signed token the server gives you at login, that you send back on every request |
| **BCrypt** | Slow-by-design password hashing |
| **Point index** | A fast lookup for "find things geographically close to this lat/lon" |
