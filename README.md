# Unideas

A Udemy-style online learning platform — built end to end as a graduation project: Spring Boot
backend, a FastAPI micro-service for AI content moderation, a Solidity smart contract for NFT
course certificates, and a Next.js frontend, deployed to production.

**Live**: [unideas.vercel.app](https://unideas.vercel.app) · Backend API: `https://unideas-backend.onrender.com/api/v1` · [Swagger UI](https://unideas-backend.onrender.com/api/v1/swagger-ui.html)

> Render's free tier puts the backend/AI service to sleep after 15 minutes idle — the first
> request after that takes ~20-40s to wake up. Not a bug, just the trade-off of a $0/month deploy.

## Screenshots

<table>
<tr>
<td width="50%"><img src=".github/screenshots/home-catalog.jpg" alt="Course catalog"><br>Course catalog — search, category, and free-only filters</td>
<td width="50%"><img src=".github/screenshots/login.jpg" alt="Login page"><br>JWT login, with OAuth2 (Google/GitHub) as alternatives</td>
</tr>
<tr>
<td width="50%"><img src=".github/screenshots/instructor-course-builder.jpg" alt="Instructor course builder"><br>Instructor course builder — video lectures, per-video quizzes, midterm/final exams</td>
<td width="50%"><img src=".github/screenshots/admin-statistics.jpg" alt="Admin statistics dashboard"><br>Admin statistics dashboard with PDF export</td>
</tr>
</table>

## What this project demonstrates

- **REST API design & backend architecture** — a layered Spring Boot backend (controller →
  service interface/implementation → repository) with a consistent response envelope, a
  centralized error-code system, and stateless JWT authentication.
- **Database design** — PostgreSQL schema evolved through 21 versioned Flyway migrations, no
  `ddl-auto`, FK constraints modeling real cascade/no-action rules across courses, orders,
  payments, quizzes, exams, and discussions.
- **Third-party integrations done properly** — Stripe Checkout + webhook-driven order
  fulfillment (with a documented fix for a real API-version deserialization bug), AWS S3
  presigned uploads for video/images, a Groq-backed AI service for content moderation and
  urgency detection, OAuth2 (Google/GitHub) alongside classic JWT auth, and a Solidity contract
  + relayer wallet for gasless NFT certificate minting on Polygon Amoy.
- **Testing discipline** — 239 backend unit/integration tests, 9 Python tests for the AI
  service, 4 Hardhat tests for the smart contract, all enforced by CI on every push/PR. See
  [`TESTING.md`](TESTING.md) for the full manual regression checklist and a written history of
  real bugs found and fixed (timezone handling, gas estimation, Stripe SDK version mismatch, an
  LLM "reasoning model" silently eating its own output token budget).
- **Realtime features** — WebSocket/STOMP for live instructor alerts, RabbitMQ for async
  order-paid enrollment, certificate minting, and SLA-escalation email jobs.
- **Shipping to production, not just localhost** — deployed across Vercel, Render, Neon, and
  CloudAMQP for $0/month, with CI running the full test suite against real Postgres + RabbitMQ
  before every merge.

## Features

- **Courses**: catalog with search/category/price filters, instructor authoring (videos,
  thumbnails via S3 presigned upload, free/paid pricing), publish workflow, ownership checks.
- **Learning**: per-video progress tracking with anti-skip protection (forward-seeking is
  blocked in strict-progress courses until a video is watched through once), end-of-lecture
  quizzes, and midterm/final exams with a locked question order, a countdown timer, auto-submit
  on timeout, and tab-switch/fullscreen-exit proctoring signals.
- **Commerce**: cart, Stripe Checkout, webhook-driven order fulfillment, automatic enrollment on
  payment success via RabbitMQ.
- **Certificates**: on course completion, an NFT certificate is minted on Polygon Amoy through a
  relayer wallet (no gas cost to the student) and is publicly verifiable by wallet address, with
  a generated QR code — no login required to verify.
- **Discussion**: per-course Q&A with image attachments, threaded replies, reactions, and
  AI-based moderation (approve/reject) plus urgency detection that raises a realtime alert to the
  owning instructor and escalates by email if left unacknowledged past an SLA.
- **Accounts**: JWT + OAuth2 (Google/GitHub) login, email verification (re-triggered on email
  change), self-service profile editing, wallet linking/login via MetaMask signature, admin
  user/category/order management.

## Architecture

```
├── src/              Spring Boot backend (Java 21)
├── ai-service/        FastAPI micro-service — content moderation & urgency detection (Groq LLM)
├── contracts/         Solidity NFT certificate contract + Hardhat tests (Polygon Amoy)
└── frontend/           Next.js App Router frontend (TypeScript)
```

| Layer | Stack |
|---|---|
| Backend | Java 21 · Spring Boot 4.1 · Spring Security (stateless JWT, Argon2) · Spring Data JPA + Flyway · PostgreSQL 16 · RabbitMQ · Spring WebSocket/STOMP · Stripe · AWS S3 (SDK v2) · web3j · springdoc-openapi |
| AI service | Python · FastAPI · Groq API (`openai/gpt-oss-20b`) |
| Smart contract | Solidity · Hardhat · deployed on Polygon Amoy testnet |
| Frontend | Next.js 16 (App Router) · React 19 · TypeScript · Tailwind CSS v4 · Radix UI primitives · axios · recharts |
| Infra (production) | Vercel (frontend) · Render (backend + AI service) · Neon (Postgres) · CloudAMQP (RabbitMQ) · AWS S3 |

## Getting started locally

Requires Docker, JDK 21, Node 20+, and Python 3.11+.

```bash
# 1. Infrastructure
docker compose up -d                 # Postgres + RabbitMQ

# 2. Backend (Flyway migrates the schema automatically on startup)
./mvnw spring-boot:run

# 3. Frontend
cd frontend && npm install && npm run dev

# 4. AI service (only needed for discussion moderation / urgency detection)
cd ai-service
python3 -m venv .venv && source .venv/bin/activate && pip install -r requirements.txt
uvicorn app.main:app --reload --port 8000
```

- Backend: `http://localhost:8080/api/v1` · Swagger UI: `http://localhost:8080/api/v1/swagger-ui.html`
- Frontend: `http://localhost:3000`

No environment variables are required to run the app locally — every integration (S3, Stripe,
Web3, the AI service's Groq key) has a safe default that fails in a controlled, clearly-logged
way rather than crashing the app when unset. See [`TESTING.md`](TESTING.md#03-environment-variables-needed-per-feature-group)
for exactly which variable unlocks which feature, and how to configure them for full local
testing. Never commit a real secret — production secrets are injected as environment variables
on Render/Vercel.

## Package structure (backend)

```
config/          Security, JWT, OpenAPI, WebSocket, RabbitMQ, S3, Web3
controller/      REST controllers — call service interfaces only, no business logic
dto/request/     Request DTOs — records + validation annotations
dto/response/    Response DTOs — records
entities/<domain>/
enums/
exception/       ErrorCode, AppException, GlobalExceptionHandler
mappers/         Entity <-> DTO, hand-written (no MapStruct)
mq/<domain>/     RabbitMQ producers/listeners per domain (order, certificate, cheer, urgency)
repositories/<domain>/
service/interfaces/       what controllers/other classes depend on
service/implementation/
```

Full coding conventions (response format, error-code ranges, Lombok/security conventions,
frontend conventions) are documented in [`CLAUDE.md`](CLAUDE.md).

## Database

PostgreSQL schema, versioned entirely through Flyway (`src/main/resources/db/migration/`, V1-V21,
never `ddl-auto`) — covering auth, course catalog, cart/order/payment, video progress integrity,
lecture quizzes, course exams with question-bank snapshots, wallet linking, NFT certificates,
discussion + urgency escalation, notifications, OAuth2, course ratings, and user suspension.

## Testing

```bash
./mvnw test                                              # backend: 239 tests
cd ai-service && pytest tests/ -v                        # AI service: 9 tests
cd contracts && npx hardhat test                          # smart contract: 4 tests
cd frontend && npx tsc --noEmit && npx next build         # frontend type-check + build
```

CI (`.github/workflows/ci.yml`) runs all of the above against real Postgres + RabbitMQ
containers on every push/PR to `main`. See [`TESTING.md`](TESTING.md) for the full manual
regression checklist used to verify every feature end to end through the UI, plus a written
history of real bugs found and how they were fixed.
