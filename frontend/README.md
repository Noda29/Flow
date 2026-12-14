# FLOW — frontend

React + TypeScript + Vite, Tailwind CSS v4, shadcn/ui-style components, TanStack Query, Recharts, orval, Vitest, PWA.

## Commands

| Command | What it does |
|---|---|
| `npm run dev` | Dev server on http://localhost:5173, `/api` is proxied to Spring Boot on `:8080` |
| `npm run gen:api` | Regenerates the typed API client from `http://localhost:8080/v3/api-docs` (backend must run) |
| `npm run lint && npm test` | Fast checks before a commit (oxlint + Vitest) |
| `npm run build` | Full check before a PR: `tsc -b && vite build` (also builds the service worker) |

## Structure

```
src/
├── api/http.ts              # the only HTTP entry point: JWT header, 401 → logout
├── api/generated/           # orval output (committed, never edited by hand)
├── auth/                    # token store, AuthProvider, route guards, roles
├── app/router.tsx           # client routes (SPA fallback on the backend serves index.html)
├── components/
│   ├── ui/                  # Button, Card, Input, Badge, Avatar (shadcn/ui conventions)
│   ├── layout/              # AppLayout = Sidebar + Topbar (drawer below 1024 px)
│   ├── charts/              # Recharts: ProgressRing, WeekLoadChart, TrendChart
│   └── states.tsx           # Skeleton / EmptyState / ErrorState / QueryState
├── lib/                     # formatting and progress helpers (+ unit tests)
└── pages/                   # login, dashboard, learning (tabs), progress, placeholders
```

## Rules (from CLAUDE.md)

- Data only through generated hooks + TanStack Query. No hand-written `fetch`, no duplicated types.
- Relative URLs only (`/api/...`). orval `baseUrl` is `''`, because spec paths already start with `/api`.
- Every screen has loading (skeleton), empty and error states and works from 360 px.
- Design tokens live in `src/index.css` (`@theme`): Tailwind v4 has no `tailwind.config.js`, the theme block is its config.

## Not done yet

Tasks, notes, community, feed, calendar and assistant screens are placeholders for Аман's branch (issue #15).
A curator does not see the «Оценки» tab: the grades API allows only the course teacher (issue #11). When it is fixed,
add `'CURATOR'` to `ACCESS.grades` in `src/auth/roles.ts`.
