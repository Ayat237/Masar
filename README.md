# Masar (مسار)

A journey planner for Cairo Metro and the East Nile Monorail, built on a **Neo4j graph database**. University project for the Advanced Databases course.

Choose where you are and where you are going, and Masar shows the route step by step, the line changes, the time and the ticket price, in Arabic or English. You can also ask its assistant in normal words.

> **Sample data only.** Station names, order, locations, travel times and line colours are unverified. Do not use the app for real trips.

## What works

- **Trip planner:** fastest route, fewest changes or fewest stops, with a map
- **Nearest station:** from your location or a point on the map
- **Lines, stations and fares pages:** station search in Arabic and English
- **Assistant:** answers questions about trips, stations and places near the metro
- **Accounts:** favourite stations, saved routes and recent searches
- **Admin page:** usage numbers, charts and the list of users

Known problems are in the [project report](docs/project-report.md#12-known-problems-and-limits).

## Architecture

```mermaid
flowchart TB
  browser["Visitor's browser"] --> web["Website<br/>React, TypeScript<br/>port 5173"]
  web -- "JSON over HTTP, /api/v1" --> api["Backend<br/>Spring Boot, Java 21<br/>port 8080"]
  web -- "map background" --> tiles["OpenFreeMap"]
  api -- "Cypher queries, port 7687" --> db[("Neo4j")]
  api -- "assistant questions" --> gemini["Google Gemini"]
  loader["graphrag/load.py<br/>run by hand"] -- "famous places" --> db
  loader --> gemini
```

- The website calls only the backend. Passwords and the Gemini key stay on the server.
- Neo4j holds everything: the network, prices, accounts and searches.
- Gemini is used only by the assistant. The planner works without it.

| Layer | Technology |
|---|---|
| Website | React, TypeScript, Vite, Tailwind CSS, TanStack Query, MapLibre, Recharts |
| Backend | Java 21, Spring Boot, Spring Security |
| Database | Neo4j with the Graph Data Science plugin |

### What happens when you plan a trip

```mermaid
flowchart LR
  a["Website sends<br/>two stations"] --> b["Backend checks<br/>they are open"] --> c["Neo4j finds<br/>the path"] --> d["Backend adds<br/>lines, time, price"] --> e["Search is<br/>saved"] --> f["Website shows<br/>route and map"]
```

### How the graph works

Each station has one `StopOnLine` node for every line that serves it. This lets the planner tell riding through a station from changing lines there.

```text
(:Line)-[:HAS_STOP]->(:StopOnLine)-[:AT_STATION]->(:Station)
(:StopOnLine)-[:NEXT]->(:StopOnLine)           ride to the next stop
(:StopOnLine)-[:TRANSFER_TO]->(:StopOnLine)    change line
```

## User flow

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

**Save route** appears only after logging in. From an answer, **Open in planner** goes to the trip planner. Admins also get an admin page.

## Run the project

The commands are for Windows PowerShell. On macOS or Linux, use `./mvnw` instead of `.\mvnw.cmd`, `cp` instead of `copy`, and `graphrag/.venv/bin/` instead of `graphrag\.venv\Scripts\`.

### First time only

1. Install [JDK 21](https://adoptium.net), [Node.js](https://nodejs.org) (developed with version 24) and [Python 3](https://www.python.org).
2. Get Neo4j, in one of two ways:
   - **Neo4j Desktop:** make a database with the password `masar-dev-password` and install its **Graph Data Science** plugin.
   - **Docker:** `docker compose -f infra/docker-compose.yml up -d`
3. Prepare the website:
   ```powershell
   cd frontend
   copy .env.example .env
   npm install
   ```
   In `frontend/.env`, set `VITE_USE_MOCKS=false`.
4. For the assistant, copy `.env.example` to `.env` in the project folder and add your Gemini key as `GEMINI_API`. Without it, everything else still works.

### Every time

1. Start the Neo4j database.
2. Start the backend and wait for `Started MasarBackendApplication`:
   ```powershell
   cd masar-backend
   .\mvnw.cmd spring-boot:run
   ```
3. In a second terminal, start the website:
   ```powershell
   cd frontend
   npm run dev
   ```
4. Open http://localhost:5173. Press `Ctrl+C` in both terminals to stop.

After pulling new code, run `npm install` in `frontend/` again.

### Load the famous places

The assistant needs this once on a new database, while Neo4j is running and after the backend has started at least once. Run it again after the stations or `graphrag/data/places.json` change. In the project folder:

```powershell
python -m venv graphrag\.venv
graphrag\.venv\Scripts\pip install -r graphrag\requirements.txt
graphrag\.venv\Scripts\python graphrag\load.py
```

The first two lines are needed only once.

### Make someone an admin

They sign up on the website first. Then run this in Neo4j, and let them reload the page:

```cypher
MATCH (u:User {email: 'name@example.com'}) SET u.role = 'ADMIN'
```

### Only the website

To work on the pages without Java or Neo4j, set `VITE_USE_MOCKS=true` in `frontend/.env`. The website then uses built-in sample answers.

## Settings

| File | What to set |
|---|---|
| `.env` | `GEMINI_API` for the assistant |
| `masar-backend/.env` | `NEO4J_PASSWORD`, if yours is different. `JWT_SECRET`, on a real server |
| `frontend/.env` | `VITE_USE_MOCKS` and `VITE_API_URL` |

Each folder has an `.env.example` to copy. Never commit `.env` files. Everything that starts with `VITE_` is visible to visitors, so never put secrets there.

## Tests

| Folder | Command | What it does |
|---|---|---|
| `masar-backend/` | `.\mvnw.cmd test` | Backend tests |
| `frontend/` | `npm test` | Website tests |
| `frontend/` | `npm run lint` | Check the code style |
| `frontend/` | `npm run build` | Check the types and build for production |

## Project structure

```text
frontend/               Website
  src/features/         One folder per page or feature
  src/shared/           Calls to the backend, translations, shared parts
  src/mocks/            A pretend backend with sample data
masar-backend/          Backend
  src/main/java/        One package per feature: routing, auth, assistant, ...
  src/main/resources/   Settings and the database rules
graphrag/               Loads the famous places for the assistant
infra/                  Docker file for Neo4j
docs/                   Reports, plans and the presentation
```

## Documents

| File | What is in it |
|---|---|
| [project-report.md](docs/project-report.md) ([PDF](docs/project-report.pdf)) | Every part of the project, explained |
| [presentation-questions.md](docs/presentation-questions.md) | Questions and answers for the presentation |
| [graph-plan.md](docs/graph-plan.md) | Graph model and design decisions |
| [backend-plan.md](docs/backend-plan.md), [frontend-plan.md](docs/frontend-plan.md) | The first plans |
| [graphRag-plan.md](docs/graphRag-plan.md), [landmarks.md](docs/landmarks.md) | How the assistant works, and its list of places |
