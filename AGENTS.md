# AGENTS.md

## Project Overview

**Project Name:** Chess Web Multiplayer

A full-stack monorepo web application (Spring Boot WebSocket backend +
React/TypeScript frontend) refactored from a legacy Java Swing desktop chess
app. Supports real-time online PvP via WebSocket rooms and PvE against two
reused engines: `JavaChessEngine` (DFS/Alpha-Beta) and `StockfishEngine` (UCI).

---

## Tech Stack

* **Backend (`backend/`):** Java 21, Spring Boot 3.4.x, Maven, Spring Web,
  Spring WebSocket (STOMP), Spring Validation, JUnit 5.
* **Frontend (`frontend/` — Phase 3):** React, TypeScript, Vite, Tailwind CSS,
  `@stomp/stompjs`, `lucide-react`.
* **Legacy (`src/`):** Original Java Swing desktop code kept temporarily as a
  behavior reference until Phase 4 cleanup.
* **Future:** Docker Compose (with Linux Stockfish), PostgreSQL/Redis for user
  accounts, ELO ratings, and match history (PGN/FEN).

---

## Setup & Commands

Monorepo layout: `backend/` (Spring Boot / Maven) and `frontend/` (React / Vite).

```bash
# Backend (run from backend/ or with -f backend/pom.xml)
mvn -f backend/pom.xml clean install              # build
mvn -f backend/pom.xml spring-boot:run            # run locally (http://localhost:8080)
mvn -f backend/pom.xml test                       # run all tests
mvn -f backend/pom.xml test -Dtest=ClassName      # run one test class

# Frontend (React + TypeScript + Vite — available from Phase 3)
npm --prefix frontend run dev                     # run dev server (http://localhost:5173)
npm --prefix frontend run build                   # typecheck + production build
npm --prefix frontend run lint                    # run ESLint

# Full stack (from repo root — available from Phase 4)
docker compose up --build                         # run backend + frontend
```

Env vars: `SERVER_PORT`, `STOCKFISH_PATH`, `MAX_CONCURRENT_STOCKFISH` (see
`backend/src/main/resources/application.yml`).

---

## Architecture

* **Backend (Authoritative Server):**
  `REST / WebSocket Controller → RoomManager → GameRoom (ReentrantLock) → com.chess.core / com.chess.engine`.
  Every move submitted by a client is validated through `Game.makeMove()` on
  the server. Controllers stay thin; room lifecycle, concurrency, and bot
  execution live in `room/` and `engine/`.
* **Frontend:** React SPA calling `/api/rooms` over REST and subscribing to
  `/topic/room/{roomId}` over STOMP WebSocket (`/ws`). Uses precomputed
  `legalMoves` from `GameStateDto` for zero-latency move highlighting.

Details: `docs/refactor_plan.md`.

---

## Project Structure

### Backend (`backend/src/main/java/com/chess`)

```text
com.chess
├── ChessApplication.java
├── core          # Pure Java chess rules (Board, Game, Move, Piece + 6 pieces)
├── engine        # Pure Java AI engines (JavaChessEngine, StockfishEngine, ComputerPlayer)
├── config        # ChessEngineProperties, WebSocketConfig, CorsConfig
├── room          # GameRoom, RoomManager, PlayerSession, GameMode, RoomStatus
├── api           # RoomController (REST)
├── ws            # GameWebSocketController (STOMP)
└── dto           # GameStateDto, MoveRequest, MoveDto, room request/response DTOs
```

### Frontend (`frontend/src` — Phase 3)

```text
frontend/src
├── types/        # TypeScript mirrors of backend DTOs (chess.ts)
├── services/     # api.ts (REST client), wsClient.ts (STOMP wrapper)
├── hooks/        # useChessRoom.ts, useChessClock.ts
├── components/   # ChessBoard, Square, PromotionModal, PlayerClockCard, MoveHistoryPanel
└── pages/        # HomePage, OnlineLobbyPage, GameRoomPage
```

---

## Coding Rules

### Backend
* **Core & Engine (`com.chess.core`, `com.chess.engine`):** Must remain 100%
  headless Pure Java — never import `javax.swing` or `java.awt`. Keep chess
  rule classes free of Spring annotations so they stay portable and fast to
  unit test.
* **Controller (`api/`, `ws/`):** Keep thin, validate inputs, use DTOs only,
  never expose `Game`, `Board`, or `Piece` instances directly.
* **Room (`room/`):** Guard all `GameRoom` state mutations (`applyMove`,
  `resign`, `reset`, `checkTimeout`) with the room's `ReentrantLock`. Run bot
  computation asynchronously on a dedicated `ExecutorService` — never block
  WebSocket handler threads.
* **Engine Lifecycle:** Always close `ComputerPlayer` / `StockfishEngine` when
  a room finishes or is evicted to prevent OS process leaks.

### Frontend
* **Networking:** Always route REST calls through `src/services/api.ts` and
  WebSocket messaging through `src/services/wsClient.ts`.
* **Reconnection:** Persist `{ roomId, playerToken }` in `localStorage` and
  re-sync state via `GET /api/rooms/{roomId}` on reload.
* **Board Orientation & Clock:** Derive orientation from `assignedColor`
  (`flipped = assignedColor === 'BLACK'`), and treat server `GameStateDto`
  timestamps as the authoritative clock source.

---

## API & WebSocket Protocol

* **REST Base URL:** `/api/rooms` (`POST /api/rooms`,
  `POST /api/rooms/{roomId}/join`, `GET /api/rooms/{roomId}`).
* **WebSocket Endpoint:** `/ws` (STOMP).
  * Client → Server: `/app/room/{roomId}/move`, `/resign`, `/rematch`.
  * Server → Client: `/topic/room/{roomId}` (`GameStateDto`),
    `/user/queue/errors`.

Full protocol and DTO schemas: `docs/refactor_plan.md`.

---

## Error Handling / Concurrency / Logging

* Never leak raw stack traces to REST or WebSocket clients.
* Verify `playerToken` ownership and active turn (`isWhiteTurn`) inside the
  room lock before executing any move or resign action.
* Enforce a configurable cap (`chess.engine.max-concurrent-stockfish`) on
  concurrent Stockfish processes and fall back gracefully to `JavaChessEngine`
  if the binary is unavailable.
* Logging: SLF4J only — never `System.out.println()` or `e.printStackTrace()`.

---

## Non-Obvious Constraints

* Never re-introduce `javax.swing` or `java.awt` into `backend/`.
* Do not delete legacy `src/com/chess/` at the repo root until Phase 4 (when
  archiving to a `legacy-swing` branch).
* Do not hardcode Windows `.exe` paths for Stockfish — always read from
  `ChessEngineProperties` / `STOCKFISH_PATH`.
* Do not add a new dependency without confirming first.
* Never expose internal `core` domain objects (`Game`, `Board`, `Piece`)
  directly in REST or WebSocket payloads — always map to a DTO.
* Keep meaningful unit and integration tests in `backend/src/test/` (and
  frontend tests) committed on `main` for regression testing and CI/CD; only
  remove throwaway scratch/debug test files.
* Outside of `/superpowers-cycle`, never run `git add .` and `git commit`
  automatically without explicit user permission — leave changes uncommitted
  for user review. Inside `/superpowers-cycle`, automatically update progress
  in `docs/`, commit intended changes on the feature branch, push to `origin`
  (without creating a PR), and remove the temporary worktree after pushing.
* Always check `graphify-out/` and use the `graphify` skill
  (`~/.gemini/config/skills/graphify/SKILL.md`) to query codebase structure and
  relationships before exploring or reading source files directly (including
  inside workflows like `/superpowers-cycle`).
* User auth, ELO ratings, and persistent database storage are not implemented
  yet — don't scaffold them unless asked.

---

## Reference Docs

* `docs/refactor_plan.md` — full migration plan, WebSocket/REST schemas, 4-phase roadmap
* Global skills: `~/.gemini/config/skills/`
* Project-specific skills (if any): `.agents/skills/`

---

## Development Principles

Keep controllers thin. Keep `com.chess.core` headless and framework-agnostic.
Server is the single source of truth. Maintainability over premature
optimization.
