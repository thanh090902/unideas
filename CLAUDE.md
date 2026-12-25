# CLAUDE.md — Coding principles for Unideas

> This file is read automatically by Claude (Claude Code / Claude in IntelliJ) at the start of
> every work session in this repo. Goal: keep new code consistent with existing code, avoid
> breaking working logic, and avoid repeating these conventions in every prompt.
>
> The full spec (entities, API, roadmap) lives in the "Unideas Distinction Roadmap" document —
> this file does **not** duplicate that content, it only describes *how* to code, not *what* to
> build. When a convention here conflicts with the spec, ask the user instead of picking one.

## 0. Project context

Unideas — a Udemy-style online course platform (graduation project).
Stack: Java 21 · Spring Boot 4.1 · Spring Security (stateless JWT, Argon2) · Spring Data JPA +
Flyway · PostgreSQL 16 · RabbitMQ · Stripe · springdoc-openapi. Frontend follows the style in
`Sample/frontend`: Next.js App Router + TypeScript + Tailwind.

The repo contains a `Sample/` folder — a **separate, older project by the same author**, kept
only as a code-style reference (not Unideas code, never modify/deploy it). When unsure about a
convention, check `Sample/` before inventing a new approach.

## 1. Overarching principles — before and after implementing

**Before coding:**
- Read the related code already in the repo first (controller/service/entity in the same
  domain, or the equivalent in `Sample/`) — reuse existing patterns, don't invent a new one for
  something that already has a standard approach.
- For changes touching an existing file/class: briefly list what else depends on it (who calls
  this service, who uses this entity) before editing.
- Don't change the signature of a public method, an API route, or an existing table structure
  without being explicitly asked — if a new feature seems to need that, stop and ask instead of
  deciding unilaterally.
- Don't add a new dependency to `pom.xml` / `package.json` if an existing library in the project
  can already do the job.

**After coding:**
- Run the full existing test suite before reporting completion: `./mvnw test`. Never edit/
  delete/skip an existing test just to make it pass — if an old test fails because of a
  legitimate change, fix that test and explain why.
- Any new feature with business logic (service layer) must ship with tests — unit tests for
  pure logic, integration tests (Testcontainers, already in `pom.xml`) for anything touching a
  real DB.
- CI (`.github/workflows/ci.yml`) re-runs the full suite against real Postgres + RabbitMQ on
  every push/PR to `main` — a green CI run is a hard requirement before merging, never bypassed.

## 2. Architecture & package structure (backend)

```
config/          Security, JWT, OpenAPI
controller/      REST controllers — only call services through their interface, no business logic
dto/request/     Request DTOs — records + validation annotations
dto/response/    Response DTOs — records
entities/<domain>/
enums/
exception/       ErrorCode, AppException, GlobalExceptionHandler
mappers/         Entity <-> DTO, each mapper is its own @Component, hand-written methods (no MapStruct)
repositories/<domain>/
service/interfaces/       Controllers and other classes depend on this interface
service/implementation/   Never depended on directly (by Impl) from outside the service layer
```

Entities and repositories are split by sub-domain (`entities/auth/`, `entities/organization/`,
...) — when adding a new domain, create a new subfolder following this pattern, don't dump
everything into one flat folder.

## 3. Response & errors — must follow the existing format exactly

Every endpoint returns `ApiResponse<T>` (via its builder), never a raw entity/DTO:

```java
return ApiResponse.<XxxResponse>builder()
        .result(service.doThing(request))
        .message("Short description of the action that just succeeded")
        .path(http.getRequestURI())
        .timestamp(System.currentTimeMillis())
        .build();
```

Errors: always `throw new AppException(ErrorCode.XXX)`, never throw a raw `RuntimeException` or
build an error `ResponseEntity` by hand in a controller/service — `GlobalExceptionHandler`
handles this centrally.

New `ErrorCode` entries must use the correct domain range and never reuse a code already in use:
`1000` validation · `2000` user · `3000` auth · `4000` token · `5000` course · `6000` cart ·
`7000` order · `8000` payment · `9000` certificate · `10000` urgency · `11000` quiz/exam ·
`12000` discussion · `13000` reaction · `14000` notification · `15000` rating.

Keep the distinction exact: **401 (UNAUTHENTICATED)** = not logged in / invalid token,
**403 (FORBIDDEN)** = logged in but lacking permission — never merge these two cases.

## 4. Other coding conventions

- Lombok: `@FieldDefaults(level = AccessLevel.PRIVATE)` + `@RequiredArgsConstructor` for
  constructor injection — never field injection (`@Autowired` on a field).
- Security: stateless JWT (no session, no `UserDetailsServiceAutoConfiguration`), passwords
  hashed with Argon2 (`Argon2PasswordEncoder`).
- DB schema: **Flyway only**, new files named `V{n}__description.sql` under
  `src/main/resources/db/migration/`. Never use `ddl-auto=update`, never edit an already-applied
  migration — fix mistakes with a new migration instead.
- Secrets: never commit a real secret. Every secret is read from an environment variable with a
  safe dev default in `application.properties`. Production uses AWS Secrets Manager (see README).
- Comments: written in English, only explaining **why** when a decision isn't obvious (e.g. why
  an auto-config was excluded, why 401 was chosen over the default 403). Don't write a comment
  that just restates what the code already says clearly.
- Controllers use a banner comment `// ================= ACTION NAME =================` above
  each endpoint — keep this style when adding new endpoints.

## 5. Frontend (follows the style in `Sample/frontend`)

- Next.js App Router + TypeScript (`strict: true`), Tailwind v4 utility-first — no separate CSS
  file per component.
- Reuse UI components from `components/ui/` (shadcn/ui) instead of writing them from scratch.
- A separate context provider per concern (Auth, Language/i18n, Theme) — following the
  `AuthProvider.tsx`, `LanguageProvider.tsx` pattern.
- Only mark `"use client"` on components that genuinely need state/hooks/browser APIs; prefer
  server components wherever possible.
- Icons via `lucide-react`, API calls via `axios`, notifications via `react-hot-toast` — stay
  consistent, don't mix in an equivalent library.

## 6. When unsure

If a request is ambiguous, or implementing it would require changing an existing schema / an
existing API contract / the auth flow / the payment flow — stop and ask before coding, instead
of guessing and implementing.
