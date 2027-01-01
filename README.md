# Nexum Craft (CloudDesk · 云工位)

> A private, self-hosted AI work & coding platform: **the browser is just the client — projects, sessions, workspaces, artifacts, and evidence all live on the server.**

**English** | [简体中文](README.zh-CN.md) | [日本語](README.ja.md) | [한국어](README.ko.md)

![Vue 3](https://img.shields.io/badge/Frontend-Vue%203%20%2B%20Vite-42b883)
![Spring Boot](https://img.shields.io/badge/Backend-Spring%20Boot%203.5%20%2F%20Java%2021-6db33f)
![Nexum Runtime](https://img.shields.io/badge/Agent%20Runtime-Bun%20%2B%20nexum--ai%201.4-black)
![Database](https://img.shields.io/badge/Storage-PostgreSQL%20%2F%20SQLite-blue)

Nexum Craft (product UI brand: **CloudDesk / 云工位**) is a privately deployable, all-in-one AI work platform built on **Vue 3 + Spring Boot + Nexum Runtime (Bun / nexum-ai)**. Users finish **project creation → material Q&A → requirement analysis → PRD → OpenSpec → development → testing → deployment acceptance** entirely in a browser. Refreshing the page, disconnecting, re-logging in, or switching devices resumes the exact same work because state is persisted on the server.

---

## Table of Contents

- [What Problems It Solves](#what-problems-it-solves)
- [Core Features](#core-features)
- [Screenshots](#screenshots)
- [How to Use It (User Workflow)](#how-to-use-it-user-workflow)
- [Architecture](#architecture)
- [Tech Stack](#tech-stack)
- [Quick Start (Local Deployment)](#quick-start-local-deployment)
  - [Option A: Full Local Stack (PostgreSQL + Runtime + Spring Boot + Frontend)](#option-a-full-local-stack-postgresql--runtime--spring-boot--frontend)
  - [Option B: Spring Boot SQLite POC Profile (No PostgreSQL for Business DB)](#option-b-spring-boot-sqlite-poc-profile-no-postgresql-for-business-db)
- [Configuration Reference](#configuration-reference)
- [Delivery POC & Pipeline Rules](#delivery-poc--pipeline-rules)
- [Build, Test & Smoke Checks](#build-test--smoke-checks)
- [Repository Layout](#repository-layout)
- [Documentation Map](#documentation-map)
- [Security & Production Checklist](#security--production-checklist)

---

## What Problems It Solves

| Pain point with traditional / local AI tools | How Nexum Craft solves it |
|---|---|
| AI chat & coding state lives on one laptop or browser tab; refreshing, crashing, or switching devices loses progress | **Server-authoritative persistence**: projects, workspaces, messages, Agent events, artifacts, and session bindings are stored on the server (PostgreSQL / files). Reopening `/sessions` recovers state instead of creating duplicates. |
| AI jumps straight to code without requirements, design, or human checkpoints | **Stage-gated delivery pipeline**: `Requirement → PRD → OpenSpec → Development → Testing → Deployment`. Each artifact is an immutable version; approval advances a stage, rejection bumps the version (`v1 → v2`). Approved versions can never be overwritten. |
| Dangerous shell commands, leaked model API keys, or browser access to internal Agent tokens | **Controlled execution & server-side secrets**: isolated per-workspace directories, whitelist terminal interpreter, permission policies (`Ask every time` / `Full Access` with explicit `deny` priority), server-managed encrypted model keys, and a Spring Boot bridge so **the browser never holds the Nexum Runtime token or model credentials**. |
| Uncontrolled test/deploy scripts and missing delivery proof | **Whitelisted build/test execution + archived evidence**: delivery runs only fixed server-defined commands (e.g. `mvn test`, `npm run build`), records exit codes and logs, packages jar + `dist` + manifest into `.delivery-runs/{roundId}`, and requires health checks plus human acceptance. |
| Prompts, Skills, MCP servers, and models are scattered with no review or versioning | **Governed marketplaces**: Models, Skills, MCP servers, Prompts, and Scenario templates all have review → enable → publish lifecycles, version history, and scope control (platform / project / workspace). |
| Black-box LLM spend and unaudited operations | **Token metering & full audit trail**: a Runtime usage plugin reports token consumption via `run.usage` hooks to Spring Boot for per-project / per-user day-month-year statistics, alongside queryable audit logs with `traceId`. |
| Hard to reuse proven workflows or recover broken workspaces | **Reusable scenario templates, workspace forking & non-Git versioning**: combine Prompts + Skills into published templates; snapshot workspaces with content-addressed manifest/blob storage, async sync to Dinghai File Storage, diff viewing, and restore. |
| Sensitive code and data cannot leave the intranet | **100% private deployment**: runs inside your own network with your own model gateway (any OpenAI-compatible endpoint), PostgreSQL or SQLite storage, and local file storage — no external SaaS dependency. |

---

## Core Features

### 1. Scenario-driven projects — one entry, one workbench shell
- **One door ("New project")**: choose a scenario template, configure code source (`Git repository`, `Regular folder`, or `Blank exploration`), pick models, and create. The system initializes directories, prepares resources, and creates the first workspace + session automatically.
- **Available today in the UI**: `Code delivery`, `AI Q&A`, and `Custom scenario` (reuse a published Prompt + Skill combination).
- **Scenario roadmap shown in the wizard** (marked *Coming soon*): Code analysis, Document writing, Prototype validation, Data analysis, Scheduled inspection, and Skill workshop.
- **Workspaces belong to projects**: each workspace is an isolated code, branch, resource, and Agent execution environment, with Git clone/fork support and project material libraries (upload and reference PDF, Word, Excel, CSV, and text materials).

### 2. Unified cloud session workbench
- **Persistent chat with streaming SSE**: full message history, tool-call visibility, task timers, and state recovery after page refresh or network reconnect.
- **Plan / Build modes**: review a plan before executing it, or let the Agent build directly.
- **Goal mode (autonomous loop)**: auto-approves permission prompts except explicit `deny` rules, and uses a model-backed **Goal Verifier** (`createDeliveryGoalVerifier`) to check completion conditions — unmet or recoverable goals automatically resume via `session.recovery.pending`.
- **Built-in tools around the conversation**:
  - Browser-based **terminal** (xterm.js + whitelist interpreter, virtual root sandbox)
  - **Monaco code editor** with diff viewer (`dinghai-diff-viewer`) and version history
  - Attachment uploads with chunked transfer (`Idempotency-Key` + `x-chunk-sha256`), CSV sampling, and `attachment_search` / `attachment_read` tools for large files
  - Model selector (switched per session), permission settings, session sharing links (`Shared links`), and session archiving (`/sessions/archive`)
  - Standalone **Session modes** page (`/sessions`) for cross-project Q&A and long-lived main sessions

### 3. Delivery pipeline, review & evidence
- Fixed stage order: `requirement` (auto-created as v1 `APPROVED` on round creation) → `prd` → `openspec` → `development` → `testing` → `deployment`.
- Next-stage artifacts can only be generated after the previous stage has an `APPROVED` artifact. Review is an explicit human gate with optimistic-lock version checks and `Idempotency-Key` support.
- Testing and deployment execute only server-whitelisted commands; deployment artifacts are copied to `.delivery-runs/{roundId}` and verified by file health checks.

### 4. Workspace versioning, diff & recovery
- Non-Git-dependent version snapshots (`v1` baseline + configurable retention cap) backed by content-addressed manifest/blob storage.
- Async synchronization to Dinghai File Storage, sync status panel, snapshot diff comparison, restore, and startup disk recovery checks.
- Full operational RPO/recovery guidance in [`docs/operations/workspace-versioning-recovery.md`](docs/operations/workspace-versioning-recovery.md).

### 5. Governed capability marketplaces
- **Model Marketplace**: register OpenAI-compatible text & multimodal models, set context window / max output / capability tags, run live connection probes (`Probe`), and centrally encrypt API keys (`NEXUM_MODEL_CREDENTIAL_KEY`). Models approved in the platform can be synced to Nexum Runtime via server-only endpoints.
- **Skill Marketplace**: upload ZIP packages containing `SKILL.md` (max 100 MB compressed / 500 MB uncompressed / 2000 entries; unsafe paths rejected). Flow: `Pending review` → approve → enable → publish (optionally promote to Runtime global scope). Enabled skills of the same name cannot be overwritten.
- **MCP Marketplace**: register MCP tool services (e.g. STDIO transport) with review status and scopes; Runtime syncs approved global MCP servers from the protected `active-config` API using a last-known-good set.
- **Prompt & Scenario Template Marketplaces**: create and version prompts, review/publish them, and bundle Prompt + Skills into reusable custom scenarios.

### 6. Enterprise governance & security
- **Organizations & RBAC**: departments, users, roles, and fine-grained menu permissions (`platform-admin`, project/session/marketplace/audit permissions). Navigation and routes are permission-filtered.
- **Hardened login**: SVG captcha with attempt limits, RSA-encrypted password transport (`NEXUM_AUTH_PASSWORD_ENCRYPTION_PRIVATE_KEY`), login rate limiting, short-lived access tokens + HttpOnly refresh cookie (`Remember me` 7-day option).
- **Audit & Token insights**: operation audit logs with trace IDs, and a Token consumption dashboard ranked by project (day / month / year).
- **Git credentials**: per-user Git credential management for cloning private repositories.
- **Article sharing**: publish/share generated articles via signed public preview links (`/share/articles/:token`).
- **UI languages**: the web UI supports **Chinese (中文)** and **English** switching from the top header.

---

## Screenshots

Real screenshots and live screen recordings captured from the running local stack (Spring Boot `dev` + Nexum Runtime + Vue 3 frontend). GIFs autoplay inline; click the MP4 link below each GIF for a smoother higher-frame-rate video.

### Screen Recording Demos

**1. Scenario-driven New Project Wizard — switching scenarios dynamically changes the resource configuration (code sources vs. Prompt + Skill combination); nothing is submitted:**

![New project wizard demo (GIF)](docs/screenshots/demos/demo-wizard.gif)

[▶ Watch smoother MP4 (18s)](docs/screenshots/demos/demo-wizard.mp4)

**2. Cloud Session Workbench — open the built-in sandbox terminal (`help`, `ls`, `pwd` on the whitelist), then open the Monaco Workspace Editor and Version timeline:**

![Session workbench terminal and editor demo (GIF)](docs/screenshots/demos/demo-workbench.gif)

[▶ Watch smoother MP4 (20s)](docs/screenshots/demos/demo-workbench.mp4)

**3. Governed Marketplaces — live model connection probes with latency toasts, the `New model` drawer, and Prompt review tabs:**

![Model and Prompt marketplace demo (GIF)](docs/screenshots/demos/demo-market.gif)

[▶ Watch smoother MP4 (17s)](docs/screenshots/demos/demo-market.mp4)

### Static Screenshots

Real screenshots captured from the running local stack (Spring Boot `dev` + Nexum Runtime + Vue 3 frontend). The UI itself supports both Chinese and English.

| Login (CloudDesk / 云工位) | Dashboard |
|---|---|
| ![Login](docs/screenshots/login.png) | ![Dashboard](docs/screenshots/dashboard.png) |

**New Project Wizard — choose a work scenario and code source (Git / folder / blank):**

![New project scenario wizard](docs/screenshots/project-create.png)

**Cloud Session Workbench — persistent Agent conversation, branch context, Plan/Build & Goal modes, model selector, integrated terminal & editor entry:**

![Cloud session workbench](docs/screenshots/session-workbench.png)

**Projects & Model Marketplace (centralized model management + live connection probe):**

| Projects | Model Marketplace |
|---|---|
| ![Projects](docs/screenshots/projects.png) | ![Model Marketplace](docs/screenshots/model-marketplace.png) |

**Governed MCP & Prompt Marketplaces (review, versioning, scope control):**

| MCP Marketplace | Prompt Marketplace |
|---|---|
| ![MCP Marketplace](docs/screenshots/mcp-marketplace.png) | ![Prompt Marketplace](docs/screenshots/prompt-marketplace.png) |

Domain model & persistence boundary overview (business DB vs. Runtime session store vs. platform filesystem):

![Domain relations](docs/product/assets/domain-relations.png)

---

## How to Use It (User Workflow)

1. **Log in** at `http://localhost:11112/login` with an account created by the platform admin (local dev defaults: `admin` / `Thing@123456`, plus captcha). Switch UI language between Chinese and English in the top bar if needed.
2. **Configure models (admin)** — open **Marketplace → Models → New model**:
   - Provide an OpenAI-compatible base URL, model name/ID, and API key.
   - Click **Probe** to verify connectivity, then enable. Approved global models are synced to Nexum Runtime automatically or on session creation. The browser never sees raw upstream keys afterwards.
3. **(Optional) Prepare shared capabilities** — publish Prompts, Skills (ZIP with `SKILL.md`), and MCP servers through their marketplaces. Items start in `Pending review` and become usable after admin approval and enabling.
4. **Create a project** — click **New project** (`/projects/new`):
   - Choose `Code delivery` (stage-gated pipeline), `AI Q&A` (continuous Q&A with reference materials), or `Custom scenario`.
   - Choose code source: remote Git repository (uses your **Git credentials** under account settings), an existing server folder, or a blank directory.
   - Fill in project name/description and submit — initialization creates the project, its first workspace, and the bound session in one flow.
5. **Add more workspaces (optional)** — from a project card choose **New workspace**, fork/clone from an existing branch, or import materials under **Project materials**.
6. **Work in the session** — open a workspace session (`/workspaces/:id/session`) or use **Sessions** (`/sessions`):
   - Switch between **Plan** (propose a plan first) and **Build** (execute edits and commands), or turn on **Goal mode** for autonomous multi-step runs with automatic completion verification.
   - Set permission policy (`Ask every time` vs. `Full Access`) and switch models from the input box toolbar.
   - Open **终端 (Terminal)** or **Editor** from the workbench header to run whitelisted commands or inspect/modify files and diffs directly.
7. **Run delivery rounds & review artifacts (Code delivery)**:
   - Create a delivery round with requirement material, then generate stage artifacts in order (`PRD → OpenSpec → development → testing → deployment`).
   - Review each version in the artifact/delivery panel: **Approve** to unlock the next stage, or **Reject with comments** to regenerate a higher version.
   - Trigger testing/deployment from the UI (or `POST /api/v1/deliveries/{roundId}/testing/run` and `/deployment/run`), inspect execution logs/evidence, and complete acceptance.
8. **Protect & reuse work**:
   - Create workspace snapshots in the versions page (`/workspaces/:id/versions`), compare diffs, or restore when needed.
   - Use **Shared links** to share a read-only/public view of a session, or **Archive session** to move finished conversations to `/sessions/archive`.
9. **Track usage & audit** — check **Audit Logs → Token Ranking** for token consumption per project/period and **Audit Logs** for operation history.

---

## Architecture

```text
┌───────────────────────────────────────────────────────────────────────┐
│ Browser (Vue 3 + TypeScript + Vite + Pinia + Element Plus, PWA)        │
│  - Holds NO Runtime token and NO raw model API keys                    │
│  - Talks only to Spring Boot `/api/v1` (REST + SSE proxy)              │
└───────────────────────────────┬───────────────────────────────────────┘
                                │ HTTP / SSE (Bearer access token)
                                ▼
┌───────────────────────────────────────────────────────────────────────┐
│ Spring Boot 3.5 Business Backend (Java 21, port 8080)                 │
│  - Auth (JWT + refresh cookie + captcha + RSA), RBAC, org & roles      │
│  - Projects, workspaces, materials, sessions, delivery rounds         │
│  - Artifact review (optimistic lock), controlled test/deploy evidence │
│  - Skill / MCP / Prompt / Model / Scenario marketplaces (review flow) │
│  - Workspace snapshots & Dinghai file-storage sync, audit, token sink │
│  - Round-scoped Nexum Bridge (injects NEXUM_BRIDGE_TOKEN server-side)  │
└───────────────┬───────────────────────────────┬───────────────────────┘
                │ JDBC / JPA / Flyway           │ Internal HTTP + SSE bridge
                ▼                               ▼ (127.0.0.1:4317)
┌──────────────────────────────┐  ┌─────────────────────────────────────┐
│ Business DB                  │  │ Nexum Runtime (Bun >= 1.4.4,        │
│  - PostgreSQL (dev / prod)   │  │ nexum-ai 1.4.0, loopback only)      │
│  - SQLite (`poc` profile)    │  │  - OpenAI-compatible model port     │
└──────────────────────────────┘  │  - Plugins: token-usage (usage sink) │
                                  │    + requirement-orchestration loop │
┌──────────────────────────────┐  │  - Goal verifier + GoalRun recovery │
│ PostgreSQL (`nexum_*` tables)│◄─┤  - Syncs models & global MCP from   │
│  - Runtime sessions, events, │  │    platform active-config API       │
│    executions, idempotency   │  │  - Writes `nexum_*` tables ONLY     │
└──────────────────────────────┘  └─────────────────────────────────────┘
                                  (Runtime and Spring share the SAME
                                   PostgreSQL in dev/prod deployments)
┌───────────────────────────────────────────────────────────────────────┐
│ Server filesystem & local object storage (default `runtime/` root)    │
│  - workspaces/  skill-files/  workspace-version-blobs/  data/  logs/   │
│  - `.delivery-runs/{roundId}` deployment packages                     │
└───────────────────────────────────────────────────────────────────────┘
```

Key design rules:
- **Shared database identity in dev/prod**: Spring Boot and Nexum Runtime point to the same PostgreSQL instance so Runtime can read session bindings. `start-local-runtime.sh` and Runtime startup verify host/port/database name consistency before listening; on mismatch Runtime refuses to start.
- **Table ownership isolation**: Runtime only manages its own `nexum_*` tables; business facts stay in Spring Boot tables. Flyway handles platform schema migrations.
- **Idempotency, reconciliation, optimistic locking**: creation/execution entry points accept idempotency keys, artifact reviews check versions, and session bindings reconcile business state with Runtime.
- **Loopback-only Runtime**: browsers never call port `4317` directly; all Runtime traffic goes through Spring's authenticated bridge.

---

## Tech Stack

| Layer | Technology |
|---|---|
| Frontend | Vue 3.5, TypeScript 6, Vite 8, Pinia 4, Vue Router, Element Plus 2.14, SCSS |
| Editors / tools in browser | Monaco Editor 0.58, xterm.js 6, `dinghai-diff-viewer`, `nexum-ai` ChatSurface, PDF.js, Mammoth (docx), SheetJS (xlsx) |
| Frontend build extras | `vite-plugin-pwa`, Vitest (unit), Playwright (E2E) |
| Business backend | Spring Boot 3.5.7, Java 21, Spring Security, Spring Data JPA, Flyway, Actuator, Maven |
| Storage | PostgreSQL (dev/prod business DB + Runtime persistence), SQLite (`poc` profile + H2 for tests), Dinghai File Storage (`local` provider by default) |
| Agent Runtime | Bun >= 1.4.4, `nexum-ai@1.4.0`, OpenAI-compatible model gateway, MCP (Model Context Protocol) |

---

## Quick Start (Local Deployment)

### Prerequisites

- **JDK 21+** and **Maven 3.8+**
- **Node.js 22.12+** (or >= 20.19; Node 24 LTS is used by the maintainers) and npm
- **Bun >= 1.4.4** (required by `nexum-ai@1.4.0` in `nexum-runtime`)
- **PostgreSQL 15+** for full Agent sessions (create an empty database, e.g. `nexum_craft`). For the Spring-only SQLite POC loop see [Option B](#option-b-spring-boot-sqlite-poc-profile-no-postgresql-for-business-db).

### Option A: Full Local Stack (PostgreSQL + Runtime + Spring Boot + Frontend)

You will run **3 processes**: Spring Boot (`:8080`), Nexum Runtime (`127.0.0.1:4317`), and Vite dev server (`:11112`).

#### 1. Prepare environment variables and secrets

Create a local env file outside version control (or export in each shell). Never commit real tokens or keys.

```bash
# Shared platform identity & database
export NEXUM_PLATFORM_ID='company-demo'
export DB_NAME='nexum_craft'
export DB_USER='nexum_craft'
export DB_PASSWORD='CHANGE_ME_DB_PASSWORD'
export SPRING_DATASOURCE_URL="jdbc:postgresql://127.0.0.1:5432/${DB_NAME}"
export SPRING_DATASOURCE_USERNAME="$DB_USER"
export SPRING_DATASOURCE_PASSWORD="$DB_PASSWORD"
export NEXUM_DATABASE_URL="postgresql://${DB_USER}:${DB_PASSWORD}@127.0.0.1:5432/${DB_NAME}"

# Runtime bridge: NEXUM_AUTH_TOKEN (Runtime) and NEXUM_BRIDGE_TOKEN (Spring) MUST match
export NEXUM_AUTH_TOKEN='local-runtime-token-change-me'
export NEXUM_BRIDGE_TOKEN="$NEXUM_AUTH_TOKEN"
export NEXUM_PORT=4317
export NEXUM_HOST=127.0.0.1

# Optional bootstrap model for Runtime (can also be omitted — models configured in
# Model Marketplace are synced from Spring Boot before session creation)
export NEXUM_MODEL_ID='poc-model'
export NEXUM_MODEL_BASE_URL='https://api.openai.com/v1'   # any OpenAI-compatible /v1 endpoint
export NEXUM_MODEL_NAME='your-model-name'
export NEXUM_MODEL_API_KEY='your-model-api-key'

# Local storage roots (optional; defaults resolve to <repo>/runtime/...)
export NEXUM_RUNTIME_ROOT="$(pwd)/runtime"
```

> Database alignment: `start-local-runtime.sh` compares `SPRING_DATASOURCE_URL` with `NEXUM_DATABASE_URL` (host, port, database name) and Runtime validates `NEXUM_PLATFORM_DATABASE_URL` before binding its port. Also ensure `NEXUM_BRIDGE_TOKEN` is non-blank — Spring Boot refuses to start if it is missing or blank.

#### 2. Start Spring Boot backend (`dev` profile, port `8080`)

```bash
# Terminal 1 (from repo root)
export SPRING_PROFILES_ACTIVE=dev
export SPRING_DATASOURCE_URL SPRING_DATASOURCE_USERNAME SPRING_DATASOURCE_PASSWORD NEXUM_PLATFORM_ID
export NEXUM_BRIDGE_TOKEN
mvn -f backend/pom.xml spring-boot:run
```

- Flyway applies migrations automatically.
- The dev profile seeds a default admin user: username `admin`, password `Thing@123456` (override with `NEXUM_AUTH_ADMIN_PASSWORD`; change immediately outside local development).
- Health check: `curl http://127.0.0.1:8080/actuator/health` → `{"status":"UP"}`.

#### 3. Start Nexum Runtime (Bun, port `4317`)

```bash
# Terminal 2 (from repo root; reuse the same exported env vars)
cd nexum-runtime
npm ci
npm ls nexum-ai --depth=0   # must print exactly nexum-ai@1.4.0
cd ..
./scripts/start-local-runtime.sh
```

- `start-local-runtime.sh` points Runtime at `http://127.0.0.1:8080` for platform APIs and validates DB consistency.
- Runtime listens on `127.0.0.1:4317` (loopback only). Do not expose it publicly or configure the browser to call it.
- Token usage reporting to Spring: optionally set `NEXUM_USAGE_SINK_URL=http://127.0.0.1:8080/api/internal/nexum/token-usage` and `NEXUM_USAGE_SINK_TOKEN=$NEXUM_BRIDGE_TOKEN` (Spring's `nexum.bridge.sink-token` defaults to `NEXUM_BRIDGE_TOKEN`).

#### 4. Start Frontend (Vite dev server, port `11112`)

```bash
# Terminal 3 (from repo root)
cd frontend
npm ci
# Default VITE_API_MODE=http and proxy target http://localhost:8080
npm run dev
```

Open `http://localhost:11112`. Vite proxies `/api` to `VITE_DEV_API_ORIGIN` (default `http://localhost:8080`).

### Option B: Spring Boot SQLite POC Profile (No PostgreSQL for Business DB)

If you only want to verify the Spring-side loop **model → project → workspace → workbench → coding / delivery API** without running PostgreSQL:

```bash
SPRING_PROFILES_ACTIVE=poc mvn -f backend/pom.xml spring-boot:run
# Then start the frontend as above (npm ci && npm run dev in frontend/)
```

- Business data is written to `runtime/nexum-craft.sqlite`; workspace files and artifacts go to `runtime/workspaces`; Skill packages go to `runtime/skill-files`.
- `poc` also defaults to admin `admin` / `Thing@123456` and management port `127.0.0.1:8081`.
- `poc` uses a single-connection Hikari pool for local verification, not production concurrency.
- **Note**: the standalone Nexum Runtime itself persists sessions in PostgreSQL (`NEXUM_DATABASE_URL` is required by `nexum-runtime`). Pure SQLite covers the Spring business loop; connecting live Nexum Agent chat still needs PostgreSQL for Runtime.

---

## Configuration Reference

Common environment variables (full template in [`.env.example`](.env.example)):

| Variable | Default / Profile | Description |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | `dev` | `dev` (PostgreSQL), `poc` (SQLite), `prod` (hardened production), `test` (H2) |
| `SPRING_DATASOURCE_URL` / `_USERNAME` / `_PASSWORD` | dev/prod required | Business database JDBC connection |
| `NEXUM_PLATFORM_ID` | `poc-platform` in poc | Logical platform identifier (multi-tenant isolation boundary) |
| `NEXUM_RUNTIME_ROOT` | `<repo>/runtime` | Root directory for workspaces, skills, blobs, logs |
| `NEXUM_WORKSPACE_ROOT` | `${NEXUM_RUNTIME_ROOT}/workspaces` | Physical workspace root |
| `NEXUM_SKILL_STORAGE_ROOT` | `${NEXUM_RUNTIME_ROOT}/skill-files` | Local Skill ZIP storage root |
| `NEXUM_WORKSPACE_VERSION_STORAGE_ROOT` | `${NEXUM_RUNTIME_ROOT}/workspace-version-blobs` | Content-addressed snapshot blob storage |
| `NEXUM_AUTH_ADMIN_USERNAME` / `NEXUM_AUTH_ADMIN_PASSWORD` | dev/poc default `admin` / `Thing@123456`; **prod password required** | Initial platform admin bootstrap; prod fails fast without password |
| `NEXUM_BRIDGE_TOKEN` | **Required (non-blank)** | Spring → Runtime bridge token |
| `NEXUM_AUTH_TOKEN` | Runtime required | Runtime Bearer token; must equal `NEXUM_BRIDGE_TOKEN` for local bridge |
| `NEXUM_DATABASE_URL` | Runtime required | Runtime PostgreSQL URL (`postgresql://user:pass@host:5432/db`) |
| `NEXUM_HOST` / `NEXUM_PORT` | `127.0.0.1` / required | Runtime bind address and port (default local example `4317`) |
| `NEXUM_MODEL_ID` / `NEXUM_MODEL_BASE_URL` / `NEXUM_MODEL_NAME` / `NEXUM_MODEL_API_KEY` | Optional bootstrap | Seed model for Runtime startup; can be omitted and synced from Spring Model Marketplace |
| `NEXUM_MODEL_CREDENTIAL_KEY` | dev/poc local default | Key for encrypting stored model credentials — change in production |
| `NEXUM_AUTH_PASSWORD_ENCRYPTION_PRIVATE_KEY` | Optional local | PKCS#8 Base64 RSA private key for decrypting login passwords |
| `NEXUM_ARTICLE_SHARE_TOKEN_KEY` | Local dev default | Signing key for public article share links — change in production |
| `NEXUM_ATTACHMENT_ROOT` / `NEXUM_ATTACHMENT_MAX_RESOURCE_BYTES` | `100 MiB` limit | Attachment cache location and max upload size (`8 MiB` chunk size) |
| `NEXUM_USAGE_SINK_URL` / `NEXUM_USAGE_SINK_TOKEN` | Optional | Where Runtime token-usage plugin posts usage events |
| `VITE_API_MODE` / `VITE_DEV_API_ORIGIN` | `http` / `http://localhost:8080` | Frontend API adapter mode and Vite `/api` proxy target (`mock` selects mock transport for UI development) |
| `MANAGEMENT_SERVER_ADDRESS` / `MANAGEMENT_SERVER_PORT` | `127.0.0.1` / `8081` (prod) | Actuator management bind (kept on loopback in prod) |

---

## Delivery POC & Pipeline Rules

The delivery module models **"Requirement material → PRD → OpenSpec → Development → Testing → Deployment acceptance"** over REST `/api/v1`:

1. **Create round**: `POST /api/v1/workspaces/{workspaceId}/deliveries` with `Idempotency-Key` and `{ "title", "content" }`. One source material per workspace; identical content is idempotent, conflicting content returns `409`. `requirement` v1 is created as `APPROVED`.
2. **Generate stage artifact**: `POST /api/v1/deliveries/{roundId}/artifacts` with `{ "stage": "prd", "content": "..." }`. Allowed stages in strict order: `requirement`, `prd`, `openspec`, `development`, `testing`, `deployment`. New artifacts are `PENDING_REVIEW`; rejected stages regenerate with incremented `version` linked via `previousArtifactId`.
3. **Review artifact**: `POST /api/v1/deliveries/{roundId}/artifacts/{stage}/review` with `{ "version", "approved", "comment" }`. Reviewed versions are immutable (`409 DELIVERY_INVALID_STATE` on re-review).
4. **Testing & deployment**:
   - `POST /api/v1/deliveries/{roundId}/testing/run`
   - `POST /api/v1/deliveries/{roundId}/deployment/run`
   - Clients cannot pass arbitrary command strings. POC runs fixed commands only: backend `mvn test` / `mvn package -DskipTests`, frontend `npm run test:unit` / `npm run build`.
   - Deployment copies the backend jar, frontend `dist`, and manifest into `.delivery-runs/{roundId}` and marks execution `SUCCEEDED` only after file health checks pass.
- **Permissions & tenant boundary**: all delivery endpoints require login and `menu:projects` permission. `platformId` is always derived from the authenticated principal, never accepted from the client.

Full API specification: [`apis/delivery.md`](apis/delivery.md).

---

## Build, Test & Smoke Checks

```bash
# Backend (uses H2 in-memory DB + `test` profile — does not touch dev/prod DB)
mvn -f backend/pom.xml test
mvn -f backend/pom.xml package

# Frontend
cd frontend
npm run typecheck          # vue-tsc --noEmit
npm run test:unit          # vitest run
npm run build              # typecheck + production bundle into frontend/dist
npm run test:e2e           # Playwright E2E

# Nexum Runtime
cd nexum-runtime
npm run typecheck          # tsc --noEmit
npm test                   # bun test
```

End-to-end POC smoke script (requires `NEXUM_DATABASE_URL` pointing to a reachable PostgreSQL instance):

```bash
NEXUM_DATABASE_URL='postgresql://user:pass@127.0.0.1:5432/nexum_craft' ./scripts/delivery-poc-smoke.sh
```

It starts a Nexum Runtime bound to a test model, verifies auth/capabilities/session + PostgreSQL recovery, runs the Spring/H2 delivery closed loop, and builds the frontend for production.

---

## Repository Layout

```text
.
├── backend/                 # Spring Boot 3.5 (Java 21) business platform, Flyway migrations, delivery & RBAC
├── frontend/                # Vue 3 + Vite + TypeScript SPA (CloudDesk UI, marketplaces, session workbench)
├── nexum-runtime/           # Standalone Bun + nexum-ai Runtime (loopback HTTP/SSE, plugins, persistence)
├── scripts/                 # start-local-runtime.sh, delivery-poc-smoke.sh, browser diagnostics
├── apis/                    # REST API specs per module (auth, delivery, models, skills, MCP, etc.)
├── docs/
│   ├── product/             # Product design docs & architecture/domain diagrams
│   ├── operations/          # Deployment, TLS, workspace versioning & disaster recovery runbooks
│   ├── screenshots/         # README screenshots
│   └── nexum-runtime-springboot-protocol.md
├── openspec/                # OpenSpec change proposals & specifications
├── runtime/                 # Local runtime data (gitignored: SQLite, workspaces, skill files, logs)
├── .env.example             # Environment variable template
└── README*.md               # Multi-language READMEs (English default)
```

---

## Documentation Map

| Document | Contents |
|---|---|
| [`docs/product/README.md`](docs/product/README.md) | Product positioning, scenario templates, 3-slot workbench shell, lifecycle design |
| [`docs/product/01-scenarios-and-interaction.md`](docs/product/01-scenarios-and-interaction.md) | Scenario catalog and interaction details |
| [`docs/nexum-runtime-springboot-protocol.md`](docs/nexum-runtime-springboot-protocol.md) | Spring Boot ↔ Nexum Runtime bridge protocol |
| [`nexum-runtime/README.md`](nexum-runtime/README.md) | Runtime env vars, Goal mode verifier/recovery, attachments, `nexum-ai` upgrade notes |
| [`backend/README.md`](backend/README.md) | Backend profiles, prod bootstrap, Skill ZIP validation rules |
| [`apis/delivery.md`](apis/delivery.md) · [`apis/auth.md`](apis/auth.md) · [`apis/model-management.md`](apis/model-management.md) | Module API contracts (see `apis/` for all 18 modules) |
| [`docs/operations/workspace-versioning-recovery.md`](docs/operations/workspace-versioning-recovery.md) | Workspace snapshot storage, RPO and recovery |
| [`docs/operations/physical-machine-deployment.md`](docs/operations/physical-machine-deployment.md) | Physical machine / bare-metal deployment guide |

---

## Security & Production Checklist

- Set `SPRING_PROFILES_ACTIVE=prod` and inject `NEXUM_AUTH_ADMIN_PASSWORD` from a secret manager — production **refuses to start** without it and never uses a default password.
- Use strong, distinct values for `NEXUM_BRIDGE_TOKEN`, `NEXUM_AUTH_TOKEN`, `NEXUM_MODEL_CREDENTIAL_KEY`, `NEXUM_ARTICLE_SHARE_TOKEN_KEY`, Dinghai signing keys, and `NEXUM_AUTH_PASSWORD_ENCRYPTION_PRIVATE_KEY`. Keep `NEXUM_BRIDGE_TOKEN == NEXUM_AUTH_TOKEN`.
- Keep Nexum Runtime bound to `127.0.0.1` (or private internal network with firewall rules); never expose port `4317` to browsers.
- Keep Actuator management on `127.0.0.1:8081` in production (expose remotely only through a controlled ops proxy).
- Never commit `.env` files, real API keys, database passwords, or tokens. Do not place runtime secrets in `VITE_*` variables — anything prefixed `VITE_` is bundled into the browser.
- Point `NEXUM_RUNTIME_ROOT` (and `NEXUM_ATTACHMENT_ROOT`) at persistent, backed-up volumes in production.

---

**English** | [简体中文](README.zh-CN.md) | [日本語](README.ja.md) | [한국어](README.ko.md)
