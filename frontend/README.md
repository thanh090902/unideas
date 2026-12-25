# Unideas — Frontend

The web UI for the Unideas course platform. Next.js App Router + TypeScript (strict) + Tailwind
v4, a custom look for Unideas (no off-the-shelf theme) — a cool-gray background, copper/amber
accent, Bricolage Grotesque (display) + IBM Plex Sans (body).

## Running locally

1. The backend must already be running at `http://localhost:8080/api/v1` (see the README at the
   project root).
2. Install dependencies:
   ```
   npm install
   ```
3. (Optional) create `.env.local` if the backend isn't running on the default port:
   ```
   NEXT_PUBLIC_API_URL=http://localhost:8080/api/v1
   ```
   The app works fine without this file — the value above is also the hardcoded default in
   `lib/axiosClient.ts`.
4. Run the dev server:
   ```
   npm run dev
   ```
   Open `http://localhost:3000`.

## Checks before submitting

```
npx tsc --noEmit   # type-check
npm run build      # production build - catches Next.js-specific issues (e.g. missing Suspense)
```

## Structure

```
app/                     App Router routes (public, auth, cart/checkout, learning, instructor, admin)
components/               Shared components (Navbar, CourseCard, AuthProvider, CartProvider...)
components/ui/            Hand-written primitives in a shadcn-style (Button, Input, Checkbox, RadioGroup...)
lib/api/                  One file per domain, calling axios + unwrapping ApiResponse<T>
lib/types.ts              Types matching the backend DTOs 1-1
lib/axiosClient.ts        Axios instance: attaches the JWT, auto-refreshes on 401, unwraps responses
hooks/useRequireRole.ts   Protects a page by role (redirects if not logged in / wrong role)
```

## Features

| Role | Implemented |
|---|---|
| Guest/Student | Home page (search, category filter, free-only filter), course detail, register/login, cart, Stripe checkout, learning (video player + progress, anti-skip), quizzes, exams, discussion, certificates, wallet linking, order history, profile editing |
| Instructor | My-courses dashboard, create/edit courses, publish, video upload (presign S3 → PUT → complete), quiz/exam builders, discussion moderation, urgency alert dashboard |
| Admin | Category/user/order management, course moderation, admin stats |

## Known limitations (not bugs)

- **Video/S3**: needs real AWS environment variables on the backend for presign/playback to
  work — without them, the endpoint returns a clear error instead of crashing.
- **Checkout/Stripe**: needs a real `STRIPE_SECRET_KEY` on the backend to create a Checkout
  Session — without it, a clear 502 error is returned.
- **Registration always creates a STUDENT role** (matches the backend design) — Instructor/Admin
  accounts are created through `/admin/users` by an existing admin, or via SQL for the very
  first admin (see `TESTING.md` at the project root).
