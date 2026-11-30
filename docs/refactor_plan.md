# Refactoring Plan: Migrating Java Swing Chess to Web Multiplayer (Spring Boot WebSocket + React TypeScript)

## 1. Objectives & Core Principles

- **Objectives**: Transform the desktop Java Swing chess application into a modern web application supporting:
  - **Real-time Online PvP** over WebSocket (room creation, 6-character room code joining, and seamless reconnection).
  - **Play vs. AI (PvE)** reusing both existing engines: `JavaChessEngine` (DFS/Alpha-Beta) and `StockfishEngine` (UCI).
  - **Local Pass-and-Play** *(optional)*.
- **Core Principles**:
  - **Maximize reuse of existing logic (~90–95%)**: Keep `com.chess.core` and `com.chess.engine` nearly intact, removing only `javax.swing` dependencies.
  - **Authoritative Server**: Every move submitted by clients is validated through `Game.makeMove()` on the server to prevent cheating and maintain a single source of truth.
  - **Portfolio-Ready Quality**: Clean layered architecture, comprehensive unit tests for core chess rules, and Dockerized deployment.

---

## 2. Current Codebase Assessment & Reuse Strategy

| Current Package / Directory | Files | Reuse | Refactoring Action |
|---|---:|---|---|
| `src/com/chess/core/` | 10 | **~98%** | Preserve all chess rules (`Board`, `Game`, `Move`, `Piece` + 6 piece subclasses, castling, en passant, promotion, pin detection, check/checkmate/stalemate, `FEN` export, game clock). Remove only `javax.swing.ImageIcon`, `loadIcon()`, and `getIcon()` from `Piece` and its subclasses. |
| `src/com/chess/engine/` | 3 | **~95%** | • `JavaChessEngine.java`: 100% Pure Java — keep as-is.<br>• `ComputerPlayer.java`: Remove `javax.swing.JOptionPane`; replace with SLF4J logging and safe fallback.<br>• `StockfishEngine.java`: Externalize the hardcoded `.exe` `STOCKFISH_PATH` into `application.yml` / `STOCKFISH_PATH` environment variable. |
| `src/com/chess/ui/` | 6 | **0%** | Replace entirely with the React + TypeScript frontend. Port existing UI behaviors (drag & drop, move highlighting, board flipping, side selection, reset/menu controls) to web components. |
| `resources/image/pieces/` | 12 assets | **100%** | Copy into `frontend/public/pieces/` for web rendering. |
| `resources/stockfish/` | 1 binary | **Dev only** | Decouple from Windows-only executable; use OS-appropriate binary per environment (Windows `.exe` locally, Linux `stockfish` package in Docker/production). |

---

## 3. System Architecture & Tech Stack

### 3.1. Tech Stack

- **Backend**:
  - **Java 21** + **Spring Boot 3.x** (Maven)
  - `spring-boot-starter-web` (REST API)
  - `spring-boot-starter-websocket` (STOMP over WebSocket)
  - `spring-boot-starter-validation` (Request DTO validation)
  - **JUnit 5** (Unit tests for `core` and `room` packages)
- **Frontend**:
  - **React 18+**, **TypeScript**, **Vite**
  - **Tailwind CSS** (Modern, responsive styling)
  - `@stomp/stompjs` (STOMP WebSocket client)
  - `lucide-react` (UI icons)
- **DevOps / Portfolio Polish**:
  - `Dockerfile` for Backend (with Linux `stockfish` pre-installed) & Frontend (Nginx)
  - `docker-compose.yml` for one-command full-stack startup

### 3.2. Architecture & Data Flow Diagram

```mermaid
flowchart LR
    subgraph Client["Frontend (React + TypeScript)"]
        UI["ChessBoard / Lobby UI"]
        RESTClient["REST API Client"]
        WSClient["STOMP WebSocket Client"]
    end

    subgraph Server["Backend (Spring Boot 3 - Java 21)"]
        API["RoomController (REST)"]
        WS["GameWebSocketController (STOMP)"]
        RM["RoomManager (ConcurrentHashMap)"]
        GR["GameRoom (Lock + Clock + Players)"]
        CORE["com.chess.core (Game, Board, Piece, Move)"]
        ENG["com.chess.engine (JavaBot, Stockfish)"]
    end

    UI --> RESTClient -->|"POST /api/rooms (create/join)"| API --> RM
    UI --> WSClient <-->|"/app/room/* & /topic/room/*"| WS --> RM
    RM --> GR
    GR --> CORE
    GR --> ENG
```

### 3.3. Target Monorepo Structure

```text
Chess/
├── docs/
│   └── refactor_plan.md
├── backend/
│   ├── pom.xml
│   ├── Dockerfile
│   └── src/
│       ├── main/
│       │   ├── java/com/chess/
│       │   │   ├── ChessApplication.java
│       │   │   ├── core/                 # Pure Java - migrated from src/com/chess/core
│       │   │   │   ├── Board.java
│       │   │   │   ├── Game.java
│       │   │   │   ├── Move.java
│       │   │   │   ├── Piece.java
│       │   │   │   └── (Pawn, Rook, Knight, Bishop, Queen, King).java
│       │   │   ├── engine/               # Pure Java - migrated from src/com/chess/engine
│       │   │   │   ├── ComputerPlayer.java
│       │   │   │   ├── JavaChessEngine.java
│       │   │   │   └── StockfishEngine.java
│       │   │   ├── config/
│       │   │   │   ├── WebSocketConfig.java
│       │   │   │   ├── CorsConfig.java
│       │   │   │   └── ChessEngineProperties.java
│       │   │   ├── room/
│       │   │   │   ├── GameMode.java     # ONLINE_PVP, VS_JAVA_BOT, VS_STOCKFISH
│       │   │   │   ├── RoomStatus.java   # WAITING, PLAYING, FINISHED
│       │   │   │   ├── PlayerSession.java
│       │   │   │   ├── GameRoom.java
│       │   │   │   └── RoomManager.java
│       │   │   ├── api/
│       │   │   │   └── RoomController.java
│       │   │   ├── ws/
│       │   │   │   └── GameWebSocketController.java
│       │   │   └── dto/
│       │   │       ├── CreateRoomRequest.java
│       │   │       ├── JoinRoomRequest.java
│       │   │       ├── MoveRequest.java
│       │   │       ├── MoveDto.java
│       │   │       ├── RoomCreatedResponse.java
│       │   │       └── GameStateDto.java
│       │   └── resources/
│       │       └── application.yml
│       └── test/
│           └── java/com/chess/
│               ├── core/                 # Chess rules unit tests
│               └── room/                 # Concurrency & room lifecycle tests
├── frontend/
│   ├── package.json
│   ├── Dockerfile
│   ├── public/
│   │   └── pieces/                       # Copied from resources/image/pieces/
│   └── src/
│       ├── types/
│       │   └── chess.ts                  # TypeScript mirrors of backend DTOs
│       ├── services/
│       │   ├── api.ts                    # REST client
│       │   └── wsClient.ts               # STOMP WebSocket wrapper
│       ├── hooks/
│       │   ├── useChessRoom.ts           # Room state & WebSocket subscription
│       │   └── useChessClock.ts          # Smooth client-side clock interpolation
│       ├── components/
│       │   ├── ChessBoard.tsx            # Board (click + drag & drop + flip)
│       │   ├── Square.tsx                # Tile + highlights + legal move indicators
│       │   ├── PromotionModal.tsx        # Pawn promotion picker (Q, R, B, N)
│       │   ├── PlayerClockCard.tsx       # Player name + timer + connection badge
│       │   └── MoveHistoryPanel.tsx      # Move list + resign / rematch controls
│       └── pages/
│           ├── HomePage.tsx              # Mode selector (Online / vs Bot)
│           ├── OnlineLobbyPage.tsx       # Create room or join by Room Code
│           └── GameRoomPage.tsx          # Main active game screen
└── docker-compose.yml
```

---

## 4. Detailed Backend Design

### 4.1. Decoupling Swing from `core` and `engine`

1. **`Piece.java` and its 6 subclasses (`Pawn`, `Rook`, `Knight`, `Bishop`, `Queen`, `King`)**:
   - Remove `import javax.swing.*;`, `protected ImageIcon icon;`, `loadIcon()`, and `getIcon()`.
   - Remove `loadIcon()` calls from all 6 subclass constructors.
   - Keep `getSymbol()` (`"wP"`, `"bK"`, etc.) — the frontend maps these symbols directly to `/pieces/white_pawn.png`, `/pieces/black_king.png`, etc.
2. **`ComputerPlayer.java`**:
   - Remove `import javax.swing.JOptionPane;` and the `JOptionPane.showMessageDialog(...)` block.
   - Pass `stockfishPath` via constructor; if Stockfish fails to start, log a `WARN` message and gracefully fall back to `JavaChessEngine` (exposing a `fallbackUsed` flag if the UI needs to notify the user).
3. **`StockfishEngine.java`**:
   - Accept the binary path via constructor `StockfishEngine(String binaryPath)` (configured through `application.yml` / `STOCKFISH_PATH` env var).
   - Ensure `close()` is idempotent and reliably terminates the child OS process (`destroyForcibly()`).

### 4.2. Room Management & Thread-Safety (`com.chess.room`)

- **`RoomManager`**:
  - Stores active rooms in a `ConcurrentHashMap<String, GameRoom>`.
  - Generates readable 6-character uppercase `roomId` codes (excluding ambiguous characters like `0/O`, `1/I`).
  - Runs a `@Scheduled` task (every 500ms) to:
    1. Check clock timeouts for active `PLAYING` timed rooms. On timeout, set `gameOver = true`, determine the winner, and broadcast the updated `GameStateDto`.
    2. Evict idle `FINISHED` or abandoned `WAITING` rooms (e.g., > 30 minutes inactive) and call `room.close()` to release Stockfish processes.
- **`GameRoom`**:
  - Encapsulates `Game game`, `GameMode mode`, `RoomStatus status`, `PlayerSession whitePlayer`, `PlayerSession blackPlayer`, optional `ComputerPlayer bot`, and a per-room `ReentrantLock`.
  - All state mutations (`applyMove`, `resign`, `reset`, `checkTimeout`) acquire the room's `ReentrantLock` in a `try / finally` block.
  - **Async PvE execution**: After a human player moves in PvE mode, bot computation (`bot.getMove(game)`) runs on a dedicated `ExecutorService` thread so WebSocket handler threads are never blocked. Once computed, the task acquires the room lock, applies the move, and broadcasts the new state.

### 4.3. REST API Design (`RoomController`)

| Method | Endpoint | Purpose | Request Body | Response |
|---|---|---|---|---|
| `POST` | `/api/rooms` | Create a new room (Online PvP or vs Bot) | `{ playerName, mode, preferredColor, timeControlMinutes, botDifficulty }` | `{ roomId, playerToken, assignedColor, state }` |
| `POST` | `/api/rooms/{roomId}/join` | Join an online room by code | `{ playerName, playerToken? }` | `{ roomId, playerToken, assignedColor, state }` |
| `GET` | `/api/rooms/{roomId}` | Fetch current room state (supports reload/reconnect) | Header `X-Player-Token` | `{ roomId, assignedColor, state }` |

> **Reconnection Mechanism**: When creating or joining a room, the server issues a UUID `playerToken` bound to either White or Black. The frontend persists `{ roomId, playerToken }` in `localStorage`. On page refresh, the client sends `playerToken` back to restore the exact seat and board orientation.

### 4.4. WebSocket Protocol (STOMP)

- **Connection Endpoint**: `/ws` (native WebSocket, optional SockJS fallback).
- **Prefixes**:
  - Client-to-Server: `/app/...`
  - Server-to-Client: `/topic/room/{roomId}` (room broadcast) and `/user/queue/errors` (private error notifications such as invalid move rejections).

| Direction | Destination | Payload | Description |
|---|---|---|---|
| Client → Server | `/app/room/{roomId}/move` | `{ playerToken, fromRow, fromCol, toRow, toCol, promotion }` | Submits a move; server verifies turn & player color ownership via `playerToken`, then calls `game.makeMove()`. |
| Client → Server | `/app/room/{roomId}/resign` | `{ playerToken }` | Resigns the current match and declares the opponent the winner. |
| Client → Server | `/app/room/{roomId}/rematch` | `{ playerToken }` | Requests a rematch (immediate reset in PvE; mutual confirmation or side swap in PvP). |
| Server → Client | `/topic/room/{roomId}` | `GameStateDto` | Full authoritative game snapshot broadcast after every state change. |

#### `GameStateDto` Schema (Zero-Latency Move Highlighting)

```json
{
  "roomId": "A7K9M2",
  "mode": "ONLINE_PVP",
  "status": "PLAYING",
  "board": [
    ["bR", "bN", "bB", "bQ", "bK", "bB", "bN", "bR"],
    ["bP", "bP", "bP", "bP", "bP", "bP", "bP", "bP"],
    [null, null, null, null, null, null, null, null]
  ],
  "fen": "rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq e3 0 1",
  "whiteTurn": false,
  "inCheck": false,
  "checkmate": false,
  "stalemate": false,
  "gameOver": false,
  "winner": null,
  "statusMessage": "",
  "lastMove": { "fromRow": 6, "fromCol": 4, "toRow": 4, "toCol": 4, "specialMove": "" },
  "legalMoves": {
    "1,4": [
      { "toRow": 2, "toCol": 4, "specialMove": "" },
      { "toRow": 3, "toCol": 4, "specialMove": "" }
    ]
  },
  "moveHistory": [],
  "whitePlayer": { "name": "Khanh", "connected": true },
  "blackPlayer": { "name": "Guest", "connected": true },
  "timedGame": true,
  "whiteTimeRemainingMs": 598400,
  "blackTimeRemainingMs": 600000,
  "serverTimestamp": 1765500000000
}
```

> **Why precompute `legalMoves` keyed by `"row,col"`?**  
> When a player clicks or drags a piece, the frontend reads `legalMoves` directly to render legal move indicators with **0ms network latency**, avoiding an extra WebSocket round-trip on every piece selection.

---

## 5. Detailed Frontend Design (React + TypeScript)

### 5.1. Pages

1. **`HomePage`**:
   - Mode selection: **Online PvP**, **vs. JavaBot (DFS)**, **vs. Stockfish**.
   - Game configuration: player name, time control (`Unlimited`, `3m`, `5m`, `10m`, `15m`), preferred side (`White` / `Black` / `Random`), and bot difficulty level (for PvE).
2. **`OnlineLobbyPage`**:
   - **Create Room** tab: generates a room, displays the 6-character code, provides a one-click Copy Invite Link button (`/room/{roomId}`), and waits for the opponent.
   - **Join Room** tab: enter a 6-character room code to join immediately.
3. **`GameRoomPage`**:
   - Centered `ChessBoard`, automatically oriented by seat (`flipped = assignedColor === 'BLACK'`).
   - Right sidebar: top/bottom `PlayerClockCard` components (ordered according to board orientation, matching the Swing UX), move history list, and **Resign**, **Rematch**, and **Main Menu** actions.
   - Status banners for check alerts, waiting for opponent, opponent disconnected, and match results.

### 5.2. Board Interactions (`ChessBoard.tsx`)

- **Dual Input Support (Click-to-Move + Drag & Drop)**:
  - Clicking an own piece on your turn highlights the selected square and renders dot (empty square) / ring (capture square) indicators from `legalMoves`.
  - Smooth drag-and-drop via Pointer or HTML5 Drag events.
- **Pawn Promotion (`PromotionModal.tsx`)**:
  - When a pawn reaches the final rank (`toRow === 0` or `toRow === 7`), open a modal to choose `Queen`, `Rook`, `Bishop`, or `Knight`, then send `MoveRequest` with `promotion` (`Q`/`R`/`B`/`N`).
- **Smooth Client Clock (`useChessClock.ts`)**:
  - Syncs baseline `whiteTimeRemainingMs` / `blackTimeRemainingMs` from each incoming `GameStateDto` and interpolates locally every 100ms for smooth countdown rendering, while the server remains authoritative for timeout detection.

---

## 6. Implementation Roadmap (4 Phases)

### Phase 1: Decouple Core & Engine into Spring Boot 3
- [x] Scaffold `backend/` with Maven (`Spring Boot 3.x`, Java 21, `web`, `websocket`, `validation`, `test`).
- [x] Migrate `src/com/chess/core/*` and `src/com/chess/engine/*` into `backend/src/main/java/com/chess/`.
- [x] Remove all `javax.swing` dependencies (`ImageIcon` in `Piece` & subclasses, `JOptionPane` in `ComputerPlayer`).
- [x] Configure `StockfishEngine` to read the binary path from `application.yml` / `STOCKFISH_PATH`.
- [x] Add **JUnit 5 unit tests** verifying core chess rules:
  - Basic moves, captures, check, checkmate (e.g., Scholar's Mate), and stalemate.
  - Castling (kingside/queenside), en passant, and all 4 pawn promotions (`Q`, `R`, `B`, `N`).
  - Pin detection (`isPinned`) and `FEN` generation.
- **Exit Criteria**: `mvn test` passes 100%, with zero `javax.swing` or `java.awt` imports anywhere in `backend/`.

### Phase 2: Backend Room Manager, REST API & WebSocket Server
- [ ] Implement `GameRoom`, `RoomManager`, `PlayerSession`, `GameMode`, and `RoomStatus` with per-room `ReentrantLock`.
- [ ] Implement `GameStateMapper` to serialize `Game` into `GameStateDto` (including precomputed `legalMoves`).
- [ ] Implement `RoomController` (`POST /api/rooms`, `POST /api/rooms/{roomId}/join`, `GET /api/rooms/{roomId}`).
- [ ] Configure `WebSocketConfig` (STOMP) and `GameWebSocketController` (`/move`, `/resign`, `/rematch`).
- [ ] Integrate asynchronous PvE execution on a dedicated thread pool with guaranteed `StockfishEngine.close()` cleanup.
- [ ] Add `@Scheduled` timeout monitoring and idle room eviction.
- **Exit Criteria**: End-to-end verification of room creation, 2-client WebSocket PvP gameplay, and PvE against both `JavaBot` and `Stockfish`.

### Phase 3: Web Frontend (React + TypeScript)
- [ ] Scaffold `frontend/` with Vite (`react-ts`), Tailwind CSS, and `@stomp/stompjs`.
- [ ] Copy piece sprites from `resources/image/pieces/` to `frontend/public/pieces/`.
- [ ] Implement `api.ts`, `wsClient.ts`, `useChessRoom.ts`, and `useChessClock.ts`.
- [ ] Build `ChessBoard`, `Square`, `PromotionModal`, `PlayerClockCard`, and `MoveHistoryPanel`.
- [ ] Build `HomePage`, `OnlineLobbyPage`, and `GameRoomPage` (with direct invite links `/room/:roomId` and reload reconnection).
- **Exit Criteria**: Two browser tabs (or two devices on LAN) play online smoothly without desync; PvE works reliably with both engines.

### Phase 4: Polish, Cleanup & Portfolio Packaging
- [ ] Handle WebSocket `SessionDisconnectEvent` to show real-time opponent online/offline status.
- [ ] Refine responsive layout for desktop and mobile viewports.
- [ ] Add `backend/Dockerfile` (with Linux `stockfish`), `frontend/Dockerfile` (Vite build + Nginx reverse proxy for `/api` and `/ws`), and `docker-compose.yml`.
- [ ] Clean up repository structure (archive legacy Swing code to a `legacy-swing` branch or remove `src/`), and update `README.md` with architecture overview, screenshots, and quick-start instructions.
- **Exit Criteria**: `docker compose up --build` launches the entire stack cleanly.

---

## 7. Technical Risks & Mitigations

| Risk | Impact | Mitigation |
|---|---|---|
| **Stockfish process leaks** | Each PvE room spawns an OS process; leaked processes exhaust RAM/CPU. | Always invoke `room.close()` on match end / scheduled eviction, and enforce a configurable cap on concurrent Stockfish instances (e.g., 5–10 max). |
| **Concurrent move race conditions** | Corrupted board state or double moves when two clients submit simultaneously. | Guard all `GameRoom` mutations with `ReentrantLock`, and verify `playerToken` matches `isWhiteTurn` before calling `game.makeMove()`. |
| **Client-Server clock drift** | Client UI shows remaining time while server has already flagged timeout. | Include `serverTimestamp` in every `GameStateDto`; interpolate locally on the client and resync on every server broadcast. |
| **Windows-only Stockfish `.exe` (~76MB)** | Cannot run on Linux containers or cloud hosts. | Decouple binary path via `STOCKFISH_PATH`; install `apt-get install stockfish` inside the backend Dockerfile (`/usr/games/stockfish`). |
| **Accidental page refresh / temporary disconnect** | Player gets dropped from an active online game. | Persist `playerToken` in `localStorage`, auto-reconnect STOMP, and resync state via `GET /api/rooms/{roomId}` on mount. |
