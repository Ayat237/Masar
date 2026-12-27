# Masar: full project report

This report explains every part of Masar for the team: what it does, how it is built, and what happens when someone uses it.

The numbers were checked on 27 December 2026 by running the current code on a test database.

## 1. The project in one page

Masar plans trips on the Cairo Metro and the East Nile Monorail, in Arabic and English. A visitor chooses two stations and sees the route, the changes, the time, the ticket price and a map. They can also ask a chatbot in normal words.

| Part | What it is | Folder |
|---|---|---|
| Website | What the visitor sees | `frontend/` |
| Backend | Finds routes, checks accounts, answers questions | `masar-backend/` |
| Database | Neo4j, a graph database that holds everything | `infra/` has a Docker file for it |
| Place loader | Puts famous places into the database for the chatbot | `graphrag/` |

**Why a graph database?** A metro is already a graph: stations joined by lines. Finding a route means following links, which is what Neo4j does best.

| In the database | Count |
|---|---|
| Stations | 105 |
| Lines | 5 (4 running, 1 planned with no stations yet) |
| Stations where you can change line | 6 |
| Famous places | 25 |

> All stations, times and places are **sample data**. Do not use Masar for real trips.

## 2. Architecture

Three rules explain most of the picture below:

- **The website never talks to Neo4j or Gemini.** It only calls the backend, so the passwords and the Gemini key stay on the server.
- **There is one database for everything:** the network, prices, accounts, searches and the chatbot's texts.
- **Gemini is used only by the chatbot.** The planner works without it.

```mermaid
flowchart TB
  browser["Visitor's browser"] --> web["<b>Website</b><br/>React, TypeScript<br/>port 5173"]
  web -- "JSON over HTTP<br/>/api/v1" --> api["<b>Backend</b><br/>Spring Boot, Java 21<br/>port 8080"]
  web -- "map background" --> tiles["OpenFreeMap"]
  api -- "Cypher queries<br/>port 7687" --> db[("<b>Neo4j</b><br/>graph and vectors")]
  api -- "question and facts" --> gemini["Google Gemini"]
  loader["<b>load.py</b><br/>run by hand"] -- "places and vectors" --> db
  loader -- "place texts" --> gemini
```

| Tool | Why we use it |
|---|---|
| React, TypeScript, Vite | Build the pages, and catch mistakes before running |
| Tailwind CSS | Styling that also works right-to-left for Arabic |
| TanStack Query | Loads data once and remembers it |
| Zod | Checks that every backend answer has the expected shape |
| MapLibre | Draws the map |
| Recharts | Draws the admin charts |
| Spring Boot, Spring Security | The API, sign-in and permissions |
| Neo4j with Graph Data Science (GDS) | Stores the graph and runs Dijkstra on it |
| Google Gemini | Turns text into vectors and writes the chatbot's answers |

**If one part is off**

| Part | What happens |
|---|---|
| Neo4j | Nothing works. Always start it before the backend. |
| GDS plugin | Routes still work, but every search gives the fewest stops |
| Gemini | Trips between two stations still work. Questions about places do not. |
| Map background | The lines and stations are still drawn, on a plain colour |

## 3. The graph

### The main idea: one stop per line

Sadat station is on Line 1 and Line 2. It is one `Station`, but it has **two** `StopOnLine` nodes, one for each line. Changing line is then its own link, with its own time. Without this, the planner could not tell "ride through Sadat" from "change at Sadat".

```mermaid
flowchart LR
  L1(["Line 1"]) -- HAS_STOP --> A["StopOnLine<br/>Sadat on Line 1"]
  L2(["Line 2"]) -- HAS_STOP --> B["StopOnLine<br/>Sadat on Line 2"]
  A -- AT_STATION --> S(("Station<br/>Sadat"))
  B -- AT_STATION --> S
  A <-- "TRANSFER_TO<br/>3 minutes" --> B
  A -- "NEXT<br/>ride time" --> C["StopOnLine<br/>Nasser on Line 1"]
```

### All nodes

| Group | Node | Count | What it holds |
|---|---|---|---|
| Network | `Line` | 5 | Name, colour, metro or monorail, status, time between trains |
| Network | `Station` | 105 | Names, position, open or closed |
| Network | `StopOnLine` | 111 | One station on one line, and its place in the line |
| Network | `DataSource` | 1 | Says that the stations are sample data |
| Prices | `FareTable`, `FareBand` | 2, 8 | Ticket prices by number of stations |
| People | `User` | | Name, email, role, language |
| People | `Credential` | | The password hash, kept apart from the user |
| People | `RefreshToken` | | Keeps a person signed in |
| Searches | `TripSearch` | | One search: time, hour, day, preference |
| Searches | `Route` | | The result: time, stops, changes, price |
| Searches | `AnonymousSession` | | A search by someone who is not signed in |
| Chatbot | `Landmark` | 25 | A famous place: names, kind, position, closed or not |
| Chatbot | `Chunk` | 50 | A text about a place (Arabic and English) and its vector |
| Chatbot | `Document` | 100 | A web page where the facts came from |

People and searches have no count because they grow with use.

### All links

| Link | Meaning | Count |
|---|---|---|
| `Line` HAS_STOP `StopOnLine` | The line stops here | 111 |
| `StopOnLine` AT_STATION `Station` | The stop is in this station | 111 |
| `StopOnLine` NEXT `StopOnLine` | Ride to the next stop. Holds seconds and metres | 214 |
| `StopOnLine` TRANSFER_TO `StopOnLine` | Change line. Holds seconds | 12 |
| `Line` USES_FARE `FareTable` HAS_BAND `FareBand` | Which prices the line uses | 5, 8 |
| `Station` NEAR `Landmark` | The place is close. Holds metres and the best station | 65 |
| `Chunk` ABOUT `Landmark` | The text describes this place | 50 |
| `Landmark` SOURCED_FROM `Document` | Where the facts came from | 101 |
| `Station` SOURCED_FROM `DataSource` | Where the station came from | 105 |
| `User` HAS_CREDENTIAL `Credential` | Password | |
| `User` HAS_REFRESH_TOKEN `RefreshToken` | Signed-in devices | |
| `User` FAVORITE `Station` | Favourite stations | |
| `User` SAVED `Route` | Saved trips | |
| `User` USES_STATION `Station` | How often their routes use a station | |
| `User` or `AnonymousSession` SEARCHED `TripSearch` | Who searched | |
| `TripSearch` FROM and TO `Station` | Start and end | |
| `TripSearch` RESULTED_IN `Route` | The result | |
| `Route` PASSES_THROUGH `Station` | Every station on the way, in order | |
| `Route` USES_LINE `Line` | Every line on the way | |

### Rules and indexes

| Type | Used for |
|---|---|
| Unique rules (12) | No two stations, users, emails or places with the same id |
| Full-text index | Search station names in Arabic and English, also with small spelling mistakes |
| Point index | Station positions |
| Vector index | Built for the chatbot's texts. With only 50 texts we compare all of them, so our query does not use it yet |

## 4. When the backend starts

```mermaid
flowchart LR
  a["<b>SchemaInitializer</b><br/>creates rules<br/>and indexes"] --> b["<b>SeedLoader</b><br/>saves lines, stations,<br/>prices and times"] --> c["<b>GraphProjectionService</b><br/>copies the network<br/>into GDS memory"] --> d["Ready on<br/>port 8080"]
```

1. **Rules and indexes** come from `cypher/01-constraints.cypher`.
2. **The sample network** comes from `SampleNetwork.java` and runs on **every** start. It uses `MERGE`, so nothing is saved twice. Stations that are no longer in the file are removed, and every station becomes open again.
3. **The GDS copy** has 111 stops and 226 links (214 rides + 12 changes). It is rebuilt when a station opens or closes.

The famous places are not loaded here. Run `graphrag/load.py` once after the first start.

## 5. User flow

### The pages

| Address | Page | Who |
|---|---|---|
| `/` | Trip planner and map | Everyone |
| `/lines`, `/lines/L3` | All lines, and one line with its stations | Everyone |
| `/stations`, `/stations/SADAT` | Station search, and one station | Everyone |
| `/fares` | Ticket prices | Everyone |
| `/assistant` | Ask Masar, the chatbot | Everyone |
| `/login`, `/register` | Log in, sign up | Everyone |
| `/me` | Favourites, saved routes, last 20 searches | Signed in |
| `/admin` | Numbers, charts and users | Admins |

Every page has a button for Arabic or English and a button for light or dark.

### From start to finish

```mermaid
flowchart TD
  open["Open the website"] --> want{"What do you<br/>want?"}
  want -- "Look around" --> browse["Lines, Stations, Fares"] --> station["Station page"]
  want -- "Plan a trip" --> pick["Choose <b>From</b> and <b>To</b><br/>type, My location, or Pick on map"]
  want -- "Ask" --> chat["<b>Ask Masar</b>"]
  want -- "Log in" --> login["Log in or sign up"]
  station -- "Plan from here" --> pick
  pick --> pref["Choose Fastest, Fewest changes<br/>or Fewest stops"]
  pref --> result["<b>Result</b><br/>route, time, price, map"]
  chat -- "something is missing" --> more["It asks where you start,<br/>or which place you mean"]
  chat --> answer["<b>Answer</b> with sources,<br/>or a full route"]
  more --> answer
  result -- "Save route" --> me["<b>My account</b><br/>favourites, saved routes,<br/>recent searches"]
  login --> me
```

From an answer, **Open in planner** goes to the trip planner. From **My account**, a saved trip opens its result again.

### Plan a trip

1. Fill in **From** and **To**. The visitor can type a name, press **My location** to see the 3 nearest stations, or press **Pick on map**.
2. Choose **Fastest**, **Fewest changes** or **Fewest stops**.
3. Press **Find route**.
4. Read the result: minutes, stops, changes, each line and its direction, and the ticket price. The map shows the route.
5. **Back** returns to the last screen. **Edit trip** changes the stations. **Save route** appears for signed-in users.

The trip is kept in the page address, so it can be shared as a link.

### Ask Masar

| The visitor writes | What they get |
|---|---|
| "How do I get from Maadi to Dokki?" | The full route |
| "How can I get to the Egyptian Museum?" | A question: where do you start? They can press **Use my location** |
| "اي اقرب محطة للمتحف" (nearest station to the museum) | A question: which museum? With buttons to choose |
| "Which mosques can I reach from Helwan without changing lines?" | An answer, the places and the sources |
| "When does the Egyptian Museum close?" | "I do not know", because it is not in our data |

### Accounts

A signed-in user can add favourite stations, save routes and see recent searches. Admins also get the admin page, explained in **The admin part**.

## 6. Backend flow

### Every request

```mermaid
flowchart LR
  web["Website"] --> sec["<b>Security</b><br/>who is it, and are<br/>they allowed?"] --> ctrl["<b>Controller</b><br/>checks the input"] --> svc["<b>Service</b><br/>does the work"] --> db[("Neo4j")]
```

`JwtAuthFilter` reads the access token, and `SecurityConfig` says which addresses need sign-in or an admin.

The answer goes back as JSON. When something is wrong, `GlobalExceptionHandler` sends a short code such as `NO_ROUTE`, and the website shows the matching message in the visitor's language.

### Finding a route

The website sends `POST /routes/plan`. `RoutingService` leads the work and calls one helper for each step.

```mermaid
sequenceDiagram
  participant W as Website
  participant R as RoutingService
  participant N as Neo4j
  W->>R: from, to, preference
  R->>N: Are both stations open?
  R->>N: PathFinder asks for the best path
  N-->>R: The stops, in order
  Note over R: LegBuilder splits the path<br/>where the line changes
  R->>N: FareCalculator reads the price
  R->>N: DurationEstimator reads the times
  R->>N: UsageRecorder saves the search
  R-->>W: Route, minutes, stops, changes, price
```

| Preference | How the path is found |
|---|---|
| Fastest | GDS Dijkstra. Each link costs its seconds |
| Fewest changes | GDS Dijkstra. A ride costs 1 and a change costs 10,000, so changes are avoided first |
| Fewest stops | Cypher `shortestPath`, which counts links |

**Time** = ride time + 3 minutes for each change + half the time between trains for each train you take.

- Line 1 is 79 minutes from end to end and Line 2 is 38. Each ride gets its part of that by distance.
- Line 3 and the monorail use the average speed of Lines 1 and 2, about 31 km/h.
- If any time is missing, the app shows no time instead of a guess.

**Price** depends on how many stations you use, and the start station counts too. Metro and monorail are priced apart and added.

| Metro stations | Price | Monorail stations | Price |
|---|---|---|---|
| up to 9 | 10 EGP | up to 5 | 20 EGP |
| up to 16 | 12 EGP | up to 10 | 40 EGP |
| up to 23 | 15 EGP | up to 15 | 55 EGP |
| up to 39 | 20 EGP | up to 22 | 80 EGP |

**Examples**

| Trip | Changes | Stations | Price | Time |
|---|---|---|---|---|
| Maadi to Dokki | 1 | 11 | 12 EGP | about 30 min |
| Helwan to Shubra El Kheima | 1 | 29 | 20 EGP | about 71 min |
| Sadat to Justice City | 2 | 9 metro + 22 monorail | 10 + 80 = 90 EGP | about 123 min |

**Maadi to Dokki, step by step:** Line 1 from Maadi to Sadat, change, then Line 2 to Dokki. That is 24 minutes of riding, 3 for the change and about 3 of waiting.

Sadat to Justice City has two equally good ways, through Nasser or through Attaba. The app may show either one, about a minute apart.

### Finding stations

- **By name:** `GET /stations?q=dokky` uses the full-text index and still finds Dokki.
- **By position:** `POST /stations/nearby` measures the distance to every open station and returns the closest ones. The position is not saved. It is sent in the request body, so it does not appear in the address.

### Signing in

```mermaid
sequenceDiagram
  participant W as Website
  participant A as Backend
  participant N as Neo4j
  W->>A: POST /auth/login (email, password)
  A->>N: Read the password hash
  Note over A: Compare with BCrypt
  A->>N: Save a hash of the refresh token
  A-->>W: Access token (15 min) + cookie (30 days)
  Note over W,A: Later, when the page is opened again
  W->>A: POST /auth/refresh (the cookie)
  A->>N: Replace the old refresh token
  A-->>W: New access token + new cookie
```

| Token | Lives | Kept where | Used for |
|---|---|---|---|
| Access token | 15 minutes | In the page's memory only | Proves who you are in each request |
| Refresh token | 30 days | A cookie that page scripts cannot read | Gets a new access token |

### Chatbot

```mermaid
flowchart TD
  q["Question"] --> rules["<b>Fixed rules read it</b><br/>stations, lines, places,<br/>near, without changing"]
  rules -- "start and end found" --> plan["Planner finds the route<br/>(no Gemini)"]
  rules -- "fits several places" --> which["Ask: which place?"]
  rules -- "only the end found" --> origin["Ask: where do you start?"]
  rules -- "anything else" --> vec["<b>Gemini</b> turns the question<br/>into 768 numbers"]
  vec --> search["<b>One Cypher query</b><br/>the graph filters,<br/>the vectors sort"]
  search -- "nothing close enough" --> unknown["I could not find that"]
  search -- "places found" --> write["<b>Gemini writes the answer</b><br/>only from these facts"]
  write --> answer["Answer, places and sources"]
```

If the visitor names a place in their own words, such as "the Islamic museum", the vectors suggest places and Gemini picks one or none. Then the planner makes the route.

## 7. The admin part

The admin page shows how people use Masar. Admins can only look. They cannot change stations or users.

### Who can open it

```mermaid
flowchart LR
  open["Open<br/><b>/admin</b>"] --> web["<b>Website</b><br/>signed in, and<br/>an admin?"] --> api["<b>Backend</b><br/>checks the role<br/>in the token"] --> db[("<b>Neo4j</b><br/>7 queries that<br/>only read")] --> show["Numbers, charts<br/>and lists"]
  web -- "no" --> stop["Log in page,<br/>or a message"]
```

The website hides the page, but the real lock is in the backend. We tried it without signing in and as a normal user, and both got error 403.

**To make someone an admin**, run this in Neo4j. There is no button for it.

```cypher
MATCH (u:User {email: 'name@example.com'}) SET u.role = 'ADMIN'
```

Then they reload the page. The role is written inside the access token, so they need a new token. After that, a shield button appears in the top bar.

### What the page shows

| Part of the page | What it shows | Where it comes from |
|---|---|---|
| Totals | Users, admins, stations, lines, searches, routes, anonymous visits | Counts the nodes |
| Top stations | The 10 stations used most as a start or an end | `TripSearch` FROM or TO `Station` |
| Searches by hour | Which hour is the busiest | `hour` in `TripSearch` |
| Top trips | The 10 most common trips | `TripSearch` FROM one station TO another |
| Busiest interchanges | The 6 stations with two lines, and how many routes pass through each | `Route` PASSES_THROUGH `Station` |
| Landmarks | The 25 places, their best station, distance, closed or not | `Station` NEAR `Landmark` |
| Peak hours | A grid of days and hours. Darker means more searches | `dayOfWeek` and `hour` in `TripSearch` |
| Users | The newest 100 users: name, email, role, searches, favourites, saved routes, last login | `User` and its links |

### Where the numbers come from

Each trip that is found saves one `TripSearch` and one `Route`, so these two totals are normally the same. Trips from the chatbot count too. A search that fails is not saved.

**Example: the busiest interchanges.** This query uses the network and the searches together:

```cypher
MATCH (s:Station)<-[:AT_STATION]-(:StopOnLine)<-[:HAS_STOP]-(l:Line)
WITH s, count(DISTINCT l) AS lines
WHERE lines > 1
OPTIONAL MATCH (r:Route)-[:PASSES_THROUGH]->(s)
RETURN s.nameEn, lines, count(r) AS routes
ORDER BY routes DESC
```

1. Find the stations that have more than one line.
2. Count the saved routes that pass through each one.
3. Put the busiest first.

The code is in `AdminController`, `AdminAnalyticsService` and `AdminUserService`, and in `features/admin` on the website.

## 8. The chatbot's GraphRAG

**RAG** means: find the facts first, then let the AI write the answer from them. **GraphRAG** also follows the links in the graph.

| Part | What it is good at |
|---|---|
| Graph | Exact facts: which line, which station, "without changing" |
| Vectors | Meaning: "see the city from above" finds Cairo Tower |
| Gemini | Writing the answer in good Arabic or English |

**Loading the places.** `load.py` reads `graphrag/data/places.json`, asks Gemini for one vector per text, and saves the places. It links each place to its best station and to the 3 nearest stations within 1.5 km. Texts that did not change are not sent to Gemini again.

**Example: "Which mosques can I reach from Helwan without changing lines?"**

1. The rules find "Helwan" and "without changing".
2. The graph goes from Helwan to Line 1, to its other stations, to the places near them. 17 of the 25 places are left.
3. The vectors put the mosques first.
4. Gemini names three: Ibn Tulun, Sayyida Zainab and Amr ibn al-As.

**Test result.** We asked 36 questions, half of them in Arabic:

| Method | Right answers |
|---|---|
| Graph only | 18 |
| Gemini alone | 23 |
| Vectors only (normal RAG) | 23 |
| GraphRAG | **33** |

Later runs of GraphRAG gave 35, 35 and 34. All of these runs were before the new monorail stations were added. The questions were written with AI tools, not by real visitors.

**Rules it follows**

- Gemini never writes Cypher. The query is fixed and can only read.
- Gemini gets the question, the place texts and the station facts, but never names, emails, passwords or GPS positions.
- One visitor can ask 10 questions a minute and 100 a day.

More detail: `graphRag-plan.md`, `graphRag-presentation.md` and `landmarks.md`.

## 9. Where to find things in the code

### Backend: `masar-backend/src/main/java/eg/masar/`

| Folder | Main files | Job |
|---|---|---|
| `config` | `SchemaInitializer`, `SecurityConfig` | Rules and indexes, who may open what |
| `seed` | `SampleNetwork`, `LineTiming`, `SeedLoader` | The sample stations, times and prices |
| `line`, `station`, `fare` | a controller and a service in each | Lists of lines, stations and prices |
| `routing` | `RoutingService`, `PathFinder`, `GraphProjectionService`, `LegBuilder`, `FareCalculator`, `DurationEstimator`, `UsageRecorder` | Everything about a trip |
| `auth`, `user` | `AuthService`, `JwtService`, `JwtAuthFilter`, `RefreshTokenService`, `CookieService` | Accounts and tokens |
| `me` | `MeService` | Favourites, saved routes, recent searches |
| `admin` | `AdminAnalyticsService`, `AdminUserService` | The admin numbers |
| `assistant` | `AssistantService`, `QuestionReader`, `UnclearPlace`, `PlaceSearch`, `GeminiClient` | The chatbot |
| `common` | `GlobalExceptionHandler`, `ErrorCode`, `RateLimiter` | Errors and limits |

### Website: `frontend/src/`

| Folder | Job |
|---|---|
| `main.tsx`, `app/` | List of pages, top bar, light and dark |
| `features/planner`, `features/map` | Trip form, route, ticket, map |
| `features/lines`, `features/stations`, `features/fares` | The pages for looking around |
| `features/assistant` | The chatbot page |
| `features/auth`, `features/account`, `features/admin` | Sign-in, my account, admin |
| `shared/api` | All calls to the backend, and the checks on its answers |
| `shared/auth` | Keeps the access token and the signed-in user |
| `shared/i18n` | All texts in Arabic and English |
| `mocks` | A pretend backend, to work on the pages without Java or Neo4j |

### Other folders

| File | Job |
|---|---|
| `graphrag/load.py` | Loads the famous places |
| `graphrag/evaluate.py` | Runs the 36-question test |
| `graphrag/data/places.json` | The 25 places, their texts and sources |
| `infra/docker-compose.yml` | Starts Neo4j with Docker. It starts only Neo4j, not the backend or the website |

## 10. All API addresses

Every address starts with `/api/v1`. With the backend running, `http://localhost:8080/swagger-ui.html` lists them too.

| Method | Address | Job | Who |
|---|---|---|---|
| GET | `/lines`, `/lines/{id}` | Lines with their stations | Everyone |
| GET | `/stations`, `/stations/{id}` | Search stations, or one station | Everyone |
| POST | `/stations/nearby` | Nearest stations to a position | Everyone |
| GET | `/fares` | Ticket prices | Everyone |
| POST | `/routes/plan` | Plan a trip | Everyone |
| POST | `/assistant/ask` | Ask the chatbot | Everyone |
| POST | `/auth/register`, `/auth/login`, `/auth/refresh` | Sign up, log in, stay signed in | Everyone |
| POST | `/auth/logout` | Log out | Signed in |
| GET, POST | `/me/favorites` | See or add favourite stations | Signed in |
| DELETE | `/me/favorites/{stationId}` | Remove a favourite | Signed in |
| GET, POST | `/me/routes` | See or save routes | Signed in |
| DELETE | `/me/routes/{routeId}` | Remove a saved route | Signed in |
| GET | `/me/searches` | Last 20 searches | Signed in |
| GET | `/admin/analytics/overview` | Totals | Admin |
| GET | `/admin/analytics/stations`, `/trips`, `/peak-hours`, `/interchanges`, `/landmarks` | One chart or list each | Admin |
| GET | `/admin/users`, `/admin/users/{id}`, `/admin/users/{id}/stations` | Users, and the stations they use | Admin |

## 11. Security and privacy

- **Passwords** are never saved. Neo4j holds only a BCrypt hash, in its own node, so listing users never shows it.
- **Refresh tokens** are saved as a SHA-256 hash and replaced each time they are used.
- **Log in** allows 5 tries a minute.
- **Admin pages** are checked by the backend, not only hidden on the website.
- **GPS position** is used once to find the nearest stations. It is not saved and not sent to Gemini.
- **Secrets** are in `.env` files, which Git ignores.

## 12. Tests

| Where | Command | Result on 27 December 2026 |
|---|---|---|
| Backend | `.\mvnw.cmd test` in `masar-backend/` | 159 passed |
| Website | `npm test` in `frontend/` | 23 passed, 2 failed (see below) |
| Chatbot quality | `graphrag/evaluate.py` | 33 of 36 on the first run. It uses the real Gemini limit |

## 13. Known problems and limits

### To fix

| Problem | Why | Fix |
|---|---|---|
| Tawfikia, Tora El Asmant, Tora El Balad, Wadi El Nil and Wadi Hof cannot be chosen in the planner | The backend returns 100 stations when no limit is sent, and we now have 105 | Raise the limit |
| Favourites and saved routes stop working 15 minutes after logging in or loading the page, until it is reloaded | The website asks for a new access token only when the page loads | Ask for a new token when a request is refused |
| After those 15 minutes, **Log out** does not remove the cookie, so a reload signs the person in again | Logging out needs a valid access token | Allow log out with only the cookie |
| 2 website tests fail, but the pages work | The tests are out of date. One types "Sadat", and the new Jehan Sadat station matches too. The other does not set up sign-in, which the new **Save route** button needs | Update the tests |
| The busy hours on the admin page are 2 hours behind Cairo (3 in summer) | Neo4j saves the hour in UTC, not in Cairo time | Save the hour in Cairo time |
| "Anonymous" on the admin page counts searches, not people | The website does not send a session id | Send one |

### Limits to know

- Stations, times and places are sample data. The 3 minutes for a change is our own guess.
- Distances to places are straight lines, not walking distances.
- **My location** works only on `localhost` or on a site with HTTPS.
- If you close a station by hand in Neo4j, it opens again when the backend restarts.
- The question limits are kept in memory, so a restart clears them.

### Not built yet

- Centrality (finding the most important stations with GDS)
- Editing stations or users from the admin page
- A page about one user. The backend can already send it, but the website does not show it
- Live train times
- The West Nile monorail (the line exists, but has no stations)

## 14. Run it

The steps are in the main `README.md`. The order is always:

1. Neo4j
2. Backend
3. `graphrag/load.py`, the first time only, and again after the places or stations change
4. Website

After pulling new code, run `npm install` in `frontend/`. Without it, a new package such as `recharts` is missing and the admin page does not open.

## 15. Short word list

| Word | Meaning |
|---|---|
| Node, link | A thing in the graph, and a connection between two things |
| Cypher | The query language of Neo4j |
| Dijkstra | A method that finds the cheapest path |
| GDS | The Neo4j plugin with ready-made graph methods |
| API | The addresses the website calls to get data |
| JWT | A signed text that proves who you are |
| Hash | A one-way code. You can check a password with it, but not read the password back |
| Vector | A list of numbers that stands for the meaning of a text |
| Interchange | A station where you can change line |
