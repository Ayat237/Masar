# Masar frontend

React + TypeScript + Tailwind. Runs on built-in **sample data**, or on the real backend.

```bash
cp .env.example .env
npm install
npm run dev      # http://localhost:5173
npm test
npm run lint
npm run build
```

- `/design` shows every colour, type size and state.
- Colours live in `src/index.css`.
- Text lives in `src/shared/i18n/en.ts` and `ar.ts`.
- Sample stations live in `src/mocks/network.ts`. They are approximate and unverified: do not import them into Neo4j.
- To use the real backend, start it on port 8080, set `VITE_USE_MOCKS=false` in `.env`, then restart `npm run dev`.
