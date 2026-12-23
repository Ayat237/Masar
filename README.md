# Masar (مسار)

A journey planner for Cairo Metro and Monorail, built on a **Neo4j graph database**. University project for the Advanced Databases course.

Choose where you are and where you are going, and Masar shows the route step by step, the line changes and the ticket price, in Arabic or English.

> **Sample data only.** Station names, order, locations and line colours are unverified, and the monorail list is incomplete. Do not use the app for real trips.

## Status

| Part | Status |
|---|---|
| Planner, map, lines, stations and fares pages | Working on sample data |
| Assistant page | Design preview with scripted replies |
| Accounts and admin pages | Not started |
| Backend (Spring Boot) and Neo4j database | Not started |

## Run the frontend

You need [Node.js](https://nodejs.org) (developed with version 24). The backend and Neo4j are not needed yet.

```bash
cd frontend
cp .env.example .env
npm install
npm run dev
```

Open http://localhost:5173. Press `Ctrl+C` to stop.

| Command | What it does |
|---|---|
| `npm test` | Run the tests |
| `npm run lint` | Check the code style |
| `npm run build` | Type-check and build for production |

Pages worth seeing: `/` (planner), `/lines/L3` (a line with two branches) and `/design` (all colours, buttons and states).

## Tech stack

| Layer | Technology |
|---|---|
| Frontend | React, TypeScript, Vite, Tailwind CSS, TanStack Query, MapLibre |
| Backend (planned) | Java 21, Spring Boot |
| Database (planned) | Neo4j 5 |

## Project structure

```text
frontend/               React app
  src/features/         One folder per page or feature
  src/shared/           API client, translations, shared components
  src/mocks/            Sample data and a stand-in for the backend
docs/
  frontend-plan.md      Screens, design and build phases
  graph-plan.md         Graph model and design decisions
```

## Configuration

- **Frontend:** `frontend/.env`. Set `VITE_USE_MOCKS=false` and `VITE_API_URL` to use a real backend. Everything starting with `VITE_` is visible to users, so never put secrets there.
- Never commit `.env` files.

## How the graph works

Each station has one `StopOnLine` node for every line that serves it. This lets the planner tell riding through a station from changing lines there.

```text
(:Line)-[:HAS_STOP]->(:StopOnLine)-[:AT_STATION]->(:Station)
(:StopOnLine)-[:NEXT]->(:StopOnLine)           ride to the next stop
(:StopOnLine)-[:TRANSFER_TO]->(:StopOnLine)    change line
```

See [`docs/graph-plan.md`](docs/graph-plan.md) for the full model.

## Credits

Map data © [OpenStreetMap](https://www.openstreetmap.org/copyright) contributors. Map tiles from [OpenFreeMap](https://openfreemap.org), © [OpenMapTiles](https://openmaptiles.org).
