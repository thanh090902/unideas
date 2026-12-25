# Testing / Regression Guide — Unideas

This document is for re-testing **the entire** system built so far:

- **Week 1**: Auth, Course catalog, S3 video, Enrollment, Cart, Order, Payment, User management
- **Module 08**: End-of-lecture quiz, anti-skip video protection, midterm/final exams with anti-cheat
- **Week 2**: MetaMask wallet linking, wallet login, NFT certificates auto-minted on Polygon Amoy
- **Week 3**: Course discussion with AI moderation + urgency detection, instructor alert queue, realtime alerts via WebSocket/STOMP, SLA-overdue escalation emails
- **Week 4 (deploy)**: actually deployed to production at $0/month — see Section 0.5 for the URLs and how to test directly on production instead of only localhost

Two ways to test:
- **Section A — through the real UI (recommended)**: use a browser, walk through every corner of the app per the checklist below.
- **Section B — through Postman/direct API**: only covers **Week 1** (see the note in Section B) — Module 08 and Week 2 aren't in the Postman collection yet, test those two through the UI or curl.

**Where to test — production or local?** Now that it's deployed (see 0.5), testing directly on **production** (`https://unideas.vercel.app`) is the recommended default — that's the exact environment that will be demoed to the committee, and testing there surfaces real issues. Only use local (0.1-0.4) when deep-debugging a specific issue, or testing a feature that needs `GROQ_API_KEY`/sensitive data you don't want on production yet.

### 0.0. Most recent full regression run — 2026-09-20

Re-ran **the entire** system end to end (automated where possible, manual for the rest), results:

| Layer | Result |
|---|---|
| Backend unit tests | ✅ 134/134 pass |
| AI service (pytest) | ✅ 8/8 pass |
| Smart contract (Hardhat) | ✅ 4/4 pass |
| Frontend type-check + `next build` | ✅ clean, all 23 routes build correctly |
| Frontend ESLint | ⚠️ 12 warnings from new React 19 rules (`setState` inside `useEffect`, accessing `ref` during render) in `VideoPlayer.tsx`, `ThemeToggle.tsx`, `QuizPanel.tsx` — **not a functional bug** (build/tests still pass), tech debt to clean up later, not a demo blocker |
| Production API (curl, ~30 endpoints) | ✅ Auth, Category, User, Course, Video, Enrollment, Quiz, Exam (including proctor-event), Cart, Wallet nonce, Certificate verify, Discussion, Urgency — all correct |
| Real Stripe checkout (browser, production) | ✅ Add to cart → real Stripe Checkout (card 4242) → webhook → order `PAID` → auto-enrolled — no manual intervention |
| Urgency WebSocket (browser, production) | ✅ "Live" status, no console errors |
| Anti-skip video | ✅ Confirmed working as designed: a reported `watchedSeconds` jump from 0→120s in one request gets clamped by the system (no "fake seeking" allowed), exactly as described in doc A.5 |

**No functional bugs found.** A couple of apparent failures during testing turned out to be a typo'd HTTP method (`PUT` instead of the correct `PATCH` for updating a course/completing a video) — noted here so that if you test by hand via curl/Postman, you remember the right method and don't mistake it for a bug.

---

## 0. Environment setup

### 0.1. Start infrastructure + the 2 servers

```bash
docker compose up -d              # Postgres + RabbitMQ
```

Check RabbitMQ is healthy before testing (affects post-payment enrollment and certificate minting):
```bash
docker inspect unideas-rabbitmq --format='{{.State.Health.Status}}'   # must print "healthy"
# if "unhealthy": docker restart unideas-rabbitmq, then restart the backend
```

Backend (needs the full set of environment variables if you want to test **every** feature — see 0.3):
```bash
./mvnw spring-boot:run
```
Wait for the line `Started FinalProjectApplication`.

Frontend (separate terminal):
```bash
cd frontend && npm run dev
```
Open the browser at `http://localhost:3000`.

AI service (separate terminal — **only needed for Week 3**: discussion, moderate, detect-urgency; no other feature touches this service):
```bash
cd ai-service
source .venv/bin/activate   # first time: python3 -m venv .venv && source .venv/bin/activate && pip install -r requirements.txt
uvicorn app.main:app --reload --port 8000
```
Without `GROQ_API_KEY` set (see 0.3), the service still runs fine, but every post **fails open**: auto-APPROVED and not urgent (see Section F) — real moderate/detect-urgency needs a real key.

### 0.2. Create the first Admin account (only once per fresh DB)

`POST /users` (creates an Instructor/Admin) requires an ADMIN token — but with no ADMIN existing yet you can't log in to get one, a chicken-and-egg problem that only happens exactly once:

```bash
# 1. Register a normal STUDENT account through the UI (/register), e.g. username "admin1"
# 2. Promote that exact account to ADMIN (only this one time):
docker exec -i unideas-postgres psql -U unideas -d unideas -c \
  "UPDATE users SET role='ADMIN' WHERE username='admin1';"
```
From here on, every other Instructor/Admin is created through `/admin/users` (logged in as `admin1`), no more SQL needed.

### 0.3. Environment variables needed per feature group

With nothing set, the app still runs — the items below will fail **in a controlled way** (no crash), which is not a bug.

| Feature | Variables needed | What happens if unset |
|---|---|---|
| Video/thumbnail upload (S3) | `AWS_REGION`, `AWS_S3_BUCKET`, `AWS_ACCESS_KEY_ID`, `AWS_SECRET_ACCESS_KEY` | A clear 500 error on presign |
| Real Stripe payment | `STRIPE_SECRET_KEY`, `STRIPE_WEBHOOK_SECRET` | `code:8001 PAYMENT_PROVIDER_ERROR` on checkout |
| Real NFT certificate minting | `WEB3_RPC_URL`, `WEB3_CHAIN_ID`, `WEB3_CONTRACT_ADDRESS`, `WEB3_RELAYER_PRIVATE_KEY` | Certificate stays `FAILED`, backend logs state the reason clearly (app doesn't crash) |
| Real AI moderate/detect-urgency (`ai-service`) | `GROQ_API_KEY` (a real environment variable when running `uvicorn` — `ai-service` does not read the backend's `.env.local`) | Every post auto-APPROVED + not urgent (fail-open) — see Section F |

Example of setting everything (replace with your real values) — recommended: save these into a `.env.local` file at the project root (already in `.gitignore`, never committed) and `source .env.local` each time you start the backend, instead of retyping/repasting secrets:
```bash
export AWS_REGION=ap-southeast-1
export AWS_S3_BUCKET=<your-bucket>
export AWS_ACCESS_KEY_ID=<...>
export AWS_SECRET_ACCESS_KEY=<...>

export STRIPE_SECRET_KEY=sk_test_...
export STRIPE_WEBHOOK_SECRET=whsec_...
# get the webhook secret via: stripe listen --forward-to localhost:8080/api/v1/payments/webhook/stripe

export WEB3_RPC_URL=https://polygon-amoy.drpc.org
export WEB3_CHAIN_ID=80002
export WEB3_CONTRACT_ADDRESS=<deployed-contract-address>
export WEB3_RELAYER_PRIVATE_KEY=<relayer-wallet-private-key>   # NEVER commit the real value to the repo
```

### 0.4. Stripe specifically — `stripe listen` must run THE WHOLE TIME you're testing checkout

⚠️ **This is the most common source of confusion when testing payments** — not a bug, just a quirk of testing Stripe on a personal machine, easy to forget because the backend keeps running normally with no error at all.

`stripe listen` is a **temporary** process that doesn't restart itself with the machine/terminal. Its job is to forward real payment events from Stripe to `localhost:8080` — without it, checkout still generates a working payment link and the payment still **genuinely succeeds on Stripe's side**, but the backend **never finds out**, so it never flips the order to `PAID` or enrolls the student — the order stays `PENDING` forever, looking exactly like a bug.

**Before any test session involving checkout**, check:
```bash
ps aux | grep "stripe listen" | grep -v grep
```
If nothing shows up, open a separate terminal and leave it running for the whole test session (don't close this terminal):
```bash
stripe listen --forward-to localhost:8080/api/v1/payments/webhook/stripe
```

**If you find an order stuck PENDING despite a completed payment** (because `stripe listen` happened to be off at the time) — no need to pay again, just resend that exact event once `stripe listen` is running again:
```bash
# 1. Find the stuck session ID (the provider_session_id column in the orders table, or check the Stripe Dashboard > Payments)
# 2. Confirm Stripe actually received the payment:
stripe checkout sessions retrieve cs_test_xxx | grep payment_status   # must say "paid"
# 3. Find the matching event id:
stripe events list --type checkout.session.completed --limit 10
# 4. Resend that exact event (do NOT use "stripe trigger" - that generates FAKE data that won't match the real order):
stripe events resend evt_xxx
```

### 0.5. Already deployed to production — $0/month, no AWS App Runner/RDS

Deployed on 2026-09-19, fully live-verified (register → buy a course via real Stripe → webhook → auto-enroll → discussion → AI moderate) all passing on the exact URLs below, not localhost:

| Component | Platform | URL |
|---|---|---|
| Frontend | Vercel | https://unideas.vercel.app |
| Backend | Render | https://unideas-backend.onrender.com |
| AI service | Render | https://unideas-ai-service.onrender.com |
| Database | Neon (Postgres) | not public, only the backend connects via connection string |
| Message queue | CloudAMQP (RabbitMQ) | not public, only the backend connects |
| Video/image/NFT metadata | AWS S3 (kept as-is, unchanged) | bucket `unideas-dev-thanhthai-2026` |

**The only trade-off vs. paid infrastructure**: Render's free tier "sleeps" after 15 minutes with no requests — the first call after sleeping takes an extra ~20-40 seconds to "wake up" (cold start), not a bug. Open the site a few minutes early before a live demo in front of the committee.

**Testing on production instead of localhost**: every checklist item in Section A below applies identically, just swap `http://localhost:3000` → `https://unideas.vercel.app`. `stripe listen` is no longer needed — the webhook already points straight at the Render backend through a dedicated endpoint created in the Stripe Dashboard (test mode), with a signing secret different from the one used for local `stripe listen`.

**For the full infrastructure setup walkthrough** (IAM / no-IAM-needed here, creating Neon/CloudAMQP/Render/Vercel accounts, environment variables, troubleshooting Root Directory/Framework Preset issues...) see the "Unideas Deploy Runbook" artifact published alongside this project.

---

## A. UI testing — corner-by-corner checklist

Follow this exact order (each section depends on data created in a previous one). Sample accounts used throughout: `admin1` (created in 0.2), `instructor1`, `student1`.

### A.1. Auth — register / login / logout

- [ ] `/register` — register a new account → auto-redirected into the app, default role STUDENT.
- [ ] Register again with the **same email/username** → a clear error (already exists), no crash.
- [ ] `/login` — log out then log back in with the account just created.
- [ ] Log in with the wrong password → a clear error.
- [ ] Log out (top-right dropdown menu) → back to the home page in a logged-out state.

### A.2. Home page — course search & filters

- [ ] Search box by course name — filters correctly.
- [ ] Category dropdown — filters correctly.
- [ ] Check **"Show free courses only"** — only free courses show.
- [ ] Combine all 3 filters at once — results correctly satisfy all 3 conditions.

### A.3. Instructor — create & manage courses

Log in as `admin1` → `/admin/users` → create `instructor1` (Instructor role) → log out → log in as `instructor1`.

**Create a course:**
- [ ] `/instructor` → **Create course** → fill the form, pick **Free** or **Paid** (Paid shows a price field) → check/uncheck **"Require students to watch lectures in order"** (strict progress).
- [ ] Go to the edit page of the course just created — confirm every field saved correctly.

**Thumbnail:**
- [ ] On the course edit page → click **Upload image** → pick an image file from disk → the image shows a preview and persists (still there after reload).

**Video:**
- [ ] Upload a video (needs `AWS_*` set, see 0.3) → confirm it appears in the list with the correct duration.
- [ ] Click the pencil icon next to a video → rename it → save → the name updates correctly.
- [ ] Click the trash icon next to a video → confirm the popup → delete → the video disappears from the list (and its quiz, if any, disappears too).
- [ ] Toggle **strict progress** (on/off) → save → confirm the student view reflects the change correctly (see A.6).

**Publish:**
- [ ] Click **Publish** → back on `/instructor` confirm the status changed to Published.
- [ ] A Published course shows up on the home page (even when logged out).

**Ownership checks:**
- [ ] Create another instructor `instructor2` via `/admin/users` → log in as `instructor2` → try to edit `instructor1`'s course (navigate directly to `/instructor/courses/<instructor1's-uuid>`) → must be rejected (403).

### A.4. Student — buying courses & learning

Register/log in as `student1`.

**Enroll in a free course:**
- [ ] Open a **free** course → **Enroll** → redirected to `/my-learning`, sees the course just enrolled in.
- [ ] Enroll again in the same course → error "already enrolled", no duplicate created.

**Cart & checkout for a paid course:**
- [ ] Open a **paid** course → **Add to cart** → `/cart` → confirm the total is correct.
- [ ] Remove an item from the cart → updates correctly.
- [ ] **Checkout** (first confirm `stripe listen` is running — see 0.4, otherwise the next step will get stuck PENDING):
  - Stripe not configured: a clear error, no crash (expected).
  - Stripe test key configured + `stripe listen` running: redirected to a real Stripe Checkout, test card `4242 4242 4242 4242`, any future expiry date, any CVC → back on `/checkout/success` → the course auto-appears in `/my-learning` (usually a few seconds, not instant).
- [ ] `/orders` — the order just created shows up with the right status; click into it to see `/orders/[id]`.

### A.5. Student — watching video, progress, anti-skip (Module 08)

Go to `/learn/[uuid]` of an enrolled course that has at least one real video.

- [ ] The video plays; seeking **backward** is unrestricted.
- [ ] While **strict progress is ON**: try dragging the progress bar **forward** into unwatched territory → blocked (cursor shows "not allowed", can't seek there).
- [ ] Watch a video to completion (let it play through, no skipping) → free two-way seeking unlocks for that video.
- [ ] Change playback speed (0.5x - 2x) — works correctly, doesn't break the anti-skip protection.
- [ ] Leave the page mid-video and come back — progress % is preserved correctly (not lost, doesn't jump to 100%).
- [ ] While strict progress is **OFF**: free seeking works right away, nothing blocked.
- [ ] **Re-test a bug that was found and fixed before**: turn strict progress off → seek freely → instructor turns strict progress back on → re-enter the video (use a **new** video never watched before, since the old one got permanently unlocked already) → confirm forward-seeking is blocked again, exactly as if strict had never been turned off.

### A.6. Student — end-of-lecture quiz (Module 08)

Requires the instructor to have already created a quiz for that video (see A.10).

- [ ] Quiz questions are **always visible**, even before the video is finished.
- [ ] The **Submit** button is locked (with an explanation) while the video **hasn't been watched to completion**.
- [ ] Finish watching the video (≥ 90%) → the Submit button **unlocks immediately, no page reload needed**.
- [ ] Submit the quiz → see the score + correct/incorrect answers immediately, with an effect.
- [ ] Retake the quiz multiple times — unlimited, no score penalty.
- [ ] If the course requires passing a video's quiz before unlocking the next video: skip that quiz → the next video is locked (lock icon + message).

### A.7. Student — midterm/final exams (Module 08)

Requires the instructor to have already created a Midterm/Final exam (see A.11).

- [ ] `/learn/[uuid]` → click the **Exams** button → see the exam list with time limit, passing score, attempts remaining.
- [ ] Click **Start exam** → (allow fullscreen if the browser asks) → see the first question + a countdown timer.
- [ ] Answer each question → click **Next question** → **cannot go back to a previous question** (confirm there's no Back button).
- [ ] On the last question → the button changes to **Submit exam** → submit → see the score + Pass/Fail immediately.
- [ ] Back on the exam list → "attempts used" increases by exactly 1.
- [ ] Use up the **maximum number of attempts** → the button becomes "No attempts left", no longer clickable.
- [ ] **Test anti-cheat behavior** (while taking the exam, before submitting): switch to another tab and back, and press Esc to exit fullscreen — the attempt is **not interrupted** in any way (only silently logged, see A.11 to check the instructor can see it).
- [ ] **Test auto-submit on timeout**: create an exam with Time limit = 1 minute (as instructor), Start it but do nothing, wait 1-2 minutes → the instructor dashboard (A.11) shows the status auto-changed to **AUTO_SUBMITTED**.

### A.8. Student — NFT certificates & wallet linking (Week 2)

**Linking a wallet (needs MetaMask installed in the test browser):**
- [ ] Dropdown menu → **Profile** → click **Connect MetaMask** → MetaMask shows a connection-request popup → approve.
- [ ] MetaMask shows a popup asking to sign a message (not a transaction, no gas cost) → sign → the page shows "Wallet linked successfully" with the correct address.
- [ ] Reload `/profile` → the wallet still shows as linked (not lost after reload).
- [ ] Try linking **the same wallet address** from a different Unideas account → must be rejected (that address is already linked to the other account).

**Completing a course → receiving a certificate:**
- [ ] Complete 100% of a course that already has a wallet linked (watch every video, and if the course has a Final exam, pass it too).
- [ ] Dropdown menu → **My Certificates** → see the certificate in a minting state (`PENDING_MINT`), turning into **Issued** within a few seconds to tens of seconds (with a real `WEB3_RELAYER_PRIVATE_KEY`) or **Failed** with a hint (Web3 not configured — see 0.3).
- [ ] An **Issued** certificate → click **View on block explorer** → opens the correct PolygonScan Amoy page for the mint transaction.
- [ ] **Test completing a course BEFORE linking a wallet**: complete a different course on an account with **no** wallet linked → My Certificates shows **"Waiting for wallet"** → then link a wallet on Profile → back on My Certificates → the certificate automatically moves to minting with no further action needed.

**Public verification page (no login required):**
- [ ] Open an incognito window (or log out) → go to `/certificates/verify?wallet=<address-that-just-minted>` → see the correct certificate info (course title, student name, token ID, block-explorer link) **without logging in**.
- [ ] The page auto-shows a QR code — scan it with a phone (or any QR scanner app) and it opens that exact same URL.
- [ ] Enter any wallet address that **never minted anything** → shows "No minted certificates found", no error.
- [ ] Web3 login (optional extra test): per the docs — `/auth/web3/nonce` + `/auth/web3/verify` allow logging in directly with a wallet signature, no username/password (there's no dedicated UI button yet, test via curl if needed — see Section B.3).

### A.9. Admin — administration

- [ ] `/admin/categories` — create a new category → appears in the list and in the dropdown when an Instructor creates a course.
- [ ] `/admin/orders` — filter by status (PENDING/PAID/FAILED/CANCELLED/REFUNDED) → correct.
- [ ] `/admin/users` — filter by role → `student1`/`instructor1`/`admin1` show up correctly; create another Instructor/Admin through the form.
- [ ] **Retry a FAILED certificate mint**: no UI button yet — use curl (needs an admin token):
  ```bash
  curl -X POST http://localhost:8080/api/v1/certificates/<certificate-uuid>/retry-mint \
    -H "Authorization: Bearer <admin-token>"
  ```

### A.10. Instructor — creating a quiz for a video (Module 08)

- [ ] On the course edit page → next to a video → click the quiz icon → add questions (2-6 options each), check the correct answer → **Save quiz**.
- [ ] Reopen the quiz form just saved → confirm the old questions load back correctly (not a blank form).
- [ ] Edit/add/remove questions → save → confirm the update is correct.

### A.11. Instructor — creating Midterm/Final exams (Module 08)

- [ ] On the course edit page → the **Exams** section → the **Final exam** row (or Midterm) → **Create**.
- [ ] Fill in Title, Time limit, Passing score, Max attempts, Questions per attempt.
- [ ] Add questions to the **question bank** — the bank must have **more** questions than "Questions per attempt".
- [ ] Save → click **Edit** again → confirm all the old data (including correct answers) loads back correctly, not a blank form.
- [ ] **Edit the exam after students have already taken it** (reuse the exam from A.7 once it has at least one attempt) → confirm it **saves successfully**, no longer blocked; the **old** attempt's score doesn't change.
- [ ] Click **Attempts** on an exam that has submissions → see a score table + a **"Suspicious activity"** column (tab-switch/fullscreen-exit counts, if the student triggered any in A.7).

### A.12. Course discussion, AI moderation, realtime urgency alerts (Week 3)

Requires `ai-service` running (see 0.1). Without a real `GROQ_API_KEY`, every post **fails open** to APPROVED + not urgent — you can still test the CRUD/moderate/WebSocket flow, just not **actual AI classification of real content**.

**Posting & commenting (enrolled student):**
- [ ] Open an enrolled course → `/learn/{uuid}` → click **Discussion** (or go directly to `/courses/{uuid}/discussion`) → type content → **Post** → the post appears immediately in the list (AI call is synchronous, no "pending review" state).
- [ ] Click **Comments** under a post → type a comment → **Reply** → the comment appears immediately, no reload needed.
- [ ] A student does **not** see a status badge (Approved/Rejected) or a moderate button — only the instructor/admin see those.

**AI moderation + manual override (the course's owning instructor, or an admin):**
- [ ] Go to the course management page (`/instructor/courses/{uuid}`) → click **Discussion** → see the correct AI-assigned status badge (Approved/Rejected) on each post.
- [ ] Click **Reject** on an Approved post → the badge switches to Rejected immediately, the button becomes **Approve**; another student (not the post's author, not the instructor) reloads the list → the post **disappears** from their list (they only see APPROVED ones).
- [ ] Click **Approve** again → the post reappears for other students.
- [ ] Log in as a **different** instructor (who doesn't own this course) → go directly to this course's discussion URL → does **not** see the badge/moderate button (not the course owner, not an admin).

**Urgency alerts + realtime WebSocket (needs a real `GROQ_API_KEY` for the AI to actually flag `urgent` — if only testing fail-open, skip the "alert appears" part and just test the connection/empty-state UI):**
- [ ] Log in as instructor/admin → menu or navbar → **Alerts** (`/instructor/urgency`) → top-right shows **"Live"** (green wifi dot) meaning the WebSocket/STOMP connection authenticated with the JWT successfully — if it stays stuck on **"Offline"**, check the token hasn't expired and that the backend was restarted after building the Week 3 code (`WebSocketConfig` doesn't hot-reload without a backend restart).
- [ ] (Needs a real `GROQ_API_KEY`, model `openai/gpt-oss-20b` — see Section G) A student posts content that is genuinely urgent (in the context of a course discussion forum) → the AI flags `urgent=true` → the instructor who owns the course, with `/instructor/urgency` open, sees **a red banner appear immediately** (no reload) + a toast "Urgent post in ...". A real, verified example that gets flagged `urgent=true` (active exam cheating): *"I can see a classmate in my class using a phone hidden in their sleeve to look up answers right now during the final exam, please handle this urgently."* — an ordinary complaint (e.g. a video audio glitch) will **not** get flagged urgent.
- [ ] Click **Acknowledge** on an alert → it switches to "Acknowledged by ..." immediately, disappears from the "Only show unacknowledged" filter (on by default).
- [ ] (Needs waiting long enough for `app.urgency.sla-minutes`, default 120 minutes — lower this value in `application.properties` while testing so you don't have to wait) An alert **not acknowledged** past the SLA deadline → the per-minute scanning job (`UrgencyServiceImpl.escalateOverdueAlerts`) automatically sends an escalation email to the instructor — without real `spring.mail.*` configured, the backend logs a send error but the job keeps running normally for other records (fails gracefully, see Section F).

**Authorization (curl, not in the UI):**
- [ ] A student calls `PATCH /posts/{id}/moderate` → `403 POST_MODERATE_NOT_ALLOWED` (12002).
- [ ] An instructor calls `GET /urgency` for a course they don't own → doesn't see that course's alerts (empty list or only their own courses' alerts, no error).

---

## B. Testing via Postman/API (Week 1 only)

> The Postman collection currently **only covers Week 1** (Auth, Course, Video, Enrollment, Cart, Order, Payment) — Module 08 (quiz/exam) and Week 2 (wallet/certificate) **aren't** in the collection yet, test those two through Section A or manual curl.

### B.1. Reset to a clean DB before running (recommended)

The Postman collection assumes a clean DB — if `student1`/`instructor1`/category "Lap trinh" already exist from before, the Register/Create Category steps will error with *already exists* (not a bug, just regression ordering being off).

```bash
docker compose down -v   # DELETES ALL existing data - think before running this
docker compose up -d
```

### B.2. Import & run

1. Postman → **Import** → `postman/Unideas.postman_collection.json` + `postman/Unideas.postman_environment.json`.
2. Select the **"Unideas Local"** environment.
3. Run the 3 Register requests (Student/Instructor/Admin) first, promote roles via SQL (see 0.2), then **Run collection** (Collection Runner) starting from "Login" — following folder order 01→08.
4. The **Test Results** tab must **Pass** everything, including requests named "expect 403/400" (passing means it correctly returned the error the name describes).

**S3 video specifically** (folder 04): after the "Presign Video Upload" request, copy `s3PresignedPutUrl` → create a manual `PUT` request (Body → binary → pick any file) → only then run "Complete Video Upload".

**Real Stripe webhook specifically**: the "Checkout" request doesn't fire a webhook by itself — use the Stripe CLI:
```bash
stripe listen --forward-to localhost:8080/api/v1/payments/webhook/stripe
stripe trigger checkout.session.completed
```

### B.3. Quick Module 08 / Week 2 tests via curl (no Postman needed)

Example command templates (swap in real tokens/uuids):

```bash
# Submit a quiz
curl -X POST http://localhost:8080/api/v1/quiz/<quizId>/attempts \
  -H "Authorization: Bearer <studentToken>" -H "Content-Type: application/json" \
  -d '{"answers":[{"questionId":1,"selectedOptionIndex":0}]}'

# Start an exam attempt
curl -X POST http://localhost:8080/api/v1/exams/<examUuid>/start \
  -H "Authorization: Bearer <studentToken>"

# Request a wallet-link nonce
curl -X POST http://localhost:8080/api/v1/auth/wallet/link/nonce \
  -H "Authorization: Bearer <studentToken>" -H "Content-Type: application/json" \
  -d '{"walletAddress":"0x..."}'

# Public certificate lookup (no token needed)
curl "http://localhost:8080/api/v1/certificates/verify?wallet=0x..."
```

---

## C. Interpreting results — what's a bug vs. "not configured"

| Symptom | Is it a bug? | Note |
|---|---|---|
| `code:8001 PAYMENT_PROVIDER_ERROR` on checkout | No | Real `STRIPE_SECRET_KEY` not set |
| Order stuck `PENDING` forever despite a successful payment on Stripe's page | No | `stripe listen` was off/not running — see 0.4 to check and resend the webhook, no need to pay again |
| HTTP 500 presigning video/thumbnail | No | The 4 AWS variables aren't set |
| Certificate stuck in `FAILED` | No (if Web3 isn't set) | `WEB3_RELAYER_PRIVATE_KEY`/`WEB3_CONTRACT_ADDRESS` not set — backend logs will state this clearly; if they ARE fully set and it's still FAILED, that **is a bug** — check the detailed logs |
| `code:3001 Unauthenticated` despite having a token | **Possibly a bug** | Check the token hasn't expired (30 minutes), and no stray whitespace got copied |
| `code:5002/6002/...` (already exists/in cart) on the very first request | No | DB wasn't reset cleanly |
| Anti-skip allows free seeking despite strict mode being ON, on a video **that never went through a strict-off period** | **Yes, a bug** | A video permanently unlocked while strict was previously off will keep seeking freely forever — this is **known, intended behavior** (see A.5); only report a bug if this happens on a brand-**new** video |
| Missing response field, wrong data type, wrong HTTP status | **Yes** | Report with the full response body |

## D. Error code (ErrorCode) reference — quick lookup for unfamiliar errors

| Range | Domain |
|---|---|
| 1000 | General validation |
| 2000 | User |
| 3000 | Auth (including wallet: 3003-3007) |
| 4000 | Token |
| 5000 | Course |
| 6000 | Cart |
| 7000 | Order |
| 8000 | Payment |
| 9000 | Certificate |
| 10000 | Urgency |
| 11000 | Quiz/Exam |
| 12000 | Discussion (post/comment) |

| Code | Meaning | HTTP |
|---|---|---|
| 2002/2003 | Email/Username already exists | 400 |
| 2004 | Wrong password | 400 |
| 3001 | Not logged in / invalid token | 401 |
| 3002 | Logged in but insufficient permission | 403 |
| 3003 | Wallet address already linked to a different account | 400 |
| 3004 | Didn't request a nonce before verifying a wallet link | 400 |
| 3005 | Nonce expired (5 minutes) | 400 |
| 3006 | Signature doesn't match the wallet address | 400 |
| 3007 | No account linked to this wallet (web3 login) | 404 |
| 5003 | Course doesn't exist | 404 |
| 5004 | Not the course owner | 403 |
| 5008 | Course isn't free, must go through the cart | 400 |
| 5010 | Not enrolled | 403 |
| 5011 | Video locked (prerequisite video quiz not completed) | 403 |
| 6002 | Course already in cart | 400 |
| 8001 | Error from Stripe | 502 |
| 8002 | Invalid webhook signature | 400 |
| 9001 | Certificate doesn't exist | 404 |
| 9002 | Only a FAILED certificate can be retried | 400 |
| 11001 | Video has no quiz yet | 404 |
| 11003 | Video not finished, quiz submission not allowed yet | 403 |
| 10001 | Urgency alert doesn't exist | 404 |
| 10002 | Not the instructor responsible for this alert | 403 |
| 10003 | Alert was already acknowledged | 400 |
| 12001 | Post doesn't exist | 404 |
| 12002 | Only the course's owning instructor or an admin can moderate posts | 403 |
| 11004 | Exam doesn't exist | 404 |
| 11008 | An exam attempt is already in progress | 400 |
| 11009 | All exam attempts used up | 400 |
| 11011 | Time's up | 400 |

Full table: see `src/main/java/com/ThanhT/Final_project/exception/ErrorCode.java`.

## E. Automated tests (unit + context load)

```bash
./mvnw test
```
Currently: **134 tests** (Mockito, no real DB needed, except for 1 full Spring context load test) — covers Auth, Course/Video, Cart/Order/Payment (including a regression test for the Stripe webhook API-version deserialization bug — see Section F), Quiz, Exam (including real signing/verifying signatures via web3j), Wallet (cross-library sign/verify), Certificate (eligibility, mint, retry), Discussion/Urgency from Week 3 (moderate/reject, escalation creation on urgent, list/moderate/acknowledge authorization, overdue-SLA scanning + fail-open on a mail-send error).

`ai-service` (Python) has its own independent test suite, not part of `./mvnw test`:
```bash
cd ai-service && source .venv/bin/activate && pytest tests/ -v
```
8 tests, mocking the Groq calls — covers approved/rejected/fail-open/validation errors for `/moderate`, urgent/not-urgent/fail-open/malformed JSON for `/detect-urgency`.

CI (`.github/workflows/ci.yml`) re-runs this exact suite + builds/tests the smart contract (Hardhat, a simulated local network — never touches a real testnet) on every push/PR to `main`, against a clean Postgres+RabbitMQ container. **Confirmed actually running green on GitHub** (not just locally anymore).

## F. Known limitations (not bugs)

- NFT certificate metadata uses a presigned S3 URL with a 7-day expiry, not true permanent storage (real production would need IPFS/a pinning service) — good enough for demo/grading purposes.
- The relayer wallet used for minting is a testnet wallet created just for this project, holding MATIC/POL with **no real value** — if it runs out, top it up via the Polygon Amoy faucet (`faucet.polygon.technology`, select the Amoy network). A certificate `FAILED` due to running out of funds doesn't need the course redone — just top up and call `POST /certificates/{uuid}/retry-mint` (admin token).
- `stripe listen` is a temporary process that doesn't restart itself — see 0.4 for how to check/recover if an order gets stuck PENDING.
- Testing video/MetaMask with browser automation tools (not a real person) won't be able to play video or open the MetaMask popup — this is a tool limitation, not an app bug. These two must be tested by hand in a real browser.
- Realtime WebSocket (Week 3) uses Spring's internal `SimpleBroker` (not relayed through RabbitMQ/Amazon MQ) — simple and correct enough for a single backend instance running locally/for a demo, but it does **not** work correctly if scaled to multiple backend instances at once (each instance has its own broker, so a client connected to one instance only receives alerts that instance itself processed). Upgrade to a STOMP relay through an external broker if deploying multiple real instances in Week 4.
- Real-content AI classification (moderate/detect-urgency) was fully live-tested with a real `GROQ_API_KEY` on production (2026-09-20) — all 4 scenarios (urgent/not urgent, toxic/not toxic) classified correctly. Details of the bug found and the fix: see Section G (model change + `groq` SDK upgrade).
- `npx eslint .` on the frontend reports 12 warnings (not build/test failures) — all from new React 19 rules about calling `setState` inside `useEffect` and accessing `ref.current` during render, in `VideoPlayer.tsx`, `ThemeToggle.tsx`, `QuizPanel.tsx`. No functional impact (these pages have been live-tested and work correctly), left for later cleanup if time allows — not required before defending the project.
- A student loses visibility of their own discussion post if an instructor REJECTs it — `list()` only shows APPROVED posts to anyone who isn't the course owner/admin, including the post's own author. This is a simplification in the design (filtering by status, not by "are you the author"), not a bug, but worth knowing before demoing the discussion feature so it doesn't come as a surprise question.

## G. Real bugs found and fixed during testing (history, for reference)

The bugs below have **already been fixed** — listed here to explain why the current code is written the way it is (to avoid accidentally reverting them during a future refactor):

- **The Stripe webhook didn't update the order** despite returning `200 OK` — root cause: the `stripe-java:29.0.0` library didn't match the API version the Stripe account was actually running, which made the event-data deserialization function (`getObject()`) silently return empty instead of throwing an error. Fixed by adding `deserializeUnsafe()` as a fallback (`PaymentServiceImpl.extractSession`) — this is Stripe's own officially recommended mechanism for exactly this API-version-mismatch situation.
- **Certificate minting reported "insufficient funds" despite the relayer wallet having enough balance** — root cause: `DefaultGasProvider` (the SDK's hardcoded gas price + gas limit) didn't match Amoy network's actual minimum and real cost at the time. Fixed by querying the network directly for the current gas price (`web3j.ethGasPrice()`) and estimating the actual gas needed for that specific mint call (`web3j.ethEstimateGas()`), instead of relying on a hardcoded guess.
- **Exam attempts auto-submitted/expired immediately right after starting (only reproduced on production, never locally)** — root cause: `expiresAt` was stored as `LocalDateTime` (no timezone), computed by the backend running on a Render server in UTC, but the frontend ran in a Vietnamese browser (UTC+7) that parsed that string with `new Date(...)` and misread it as the client machine's local time — a 7-hour offset made the exam deadline look already passed the moment it was created. Fixed by switching `expiresAt` to `Instant` (an absolute UTC point in time) across the entity/DTO/service layers; Jackson serializes it with a trailing `Z`, so JS parses it correctly regardless of the browser's timezone; paired with migration `V12` converting the DB column from `TIMESTAMP` to `TIMESTAMPTZ`.
- **The AI never flagged `urgent=true` for genuinely urgent posts, and `/moderate` didn't catch toxic content** — two root causes: (1) the `llama-3.3-70b-versatile` model configured since Week 3 had been deprecated by Groq (`model_not_found`) — switched to `openai/gpt-oss-20b` (the official release, not Preview); (2) the new model is a "reasoning model" that spends tokens on internal reasoning (`message.reasoning`) *before* emitting the real answer into `message.content` — with `/moderate`'s old `max_tokens=5`, the entire budget got consumed by reasoning, `content` came back empty, and the service failed open to "approved" even for genuinely toxic content. Fixed with `max_tokens=150` + `reasoning_effort="low"`; this also required upgrading the `groq` SDK from `0.15.0` to `1.7.0`, since the old version didn't support the `reasoning_effort` parameter (calling it against the real Groq API would throw a `TypeError`, not a logic error).
