# WhatsApp: UI automation now, Cloud API later

> Status: design + first phase. Written 2026-12-07. App name **JHA**,
> assistant **Junior**.

সংক্ষেপে: আগে ফোনের WhatsApp অ্যাপ Junior নিজে চালাবে (accessibility, approval
কার্ডসহ)। পরে Meta-র WhatsApp Business Cloud API দিয়ে আসল চ্যানেল হবে — ফোন
বা একটি কম্পিউটার কানেক্টরে webhook নেবে, আর কাজটা ফোনের task API-তে পাঠাবে।

## 1. Two different products

| | UI automation (shipping first) | WhatsApp Business Cloud API |
|---|---|---|
| Account | The user's own WhatsApp / WhatsApp Business app | A separate Meta business phone number |
| Transport | Android accessibility on the phone | HTTPS Graph API + webhook |
| Inbound | The user opens WhatsApp; Junior reads the screen | Webhook pushes messages to a server |
| Outbound | Junior types in the app and taps Send | `POST /{phone_number_id}/messages` |
| Setup | Install WhatsApp; grant accessibility | Meta app, business account, number, token, public webhook |
| Works offline | Phone only | Connector/server must stay online |

They are not interchangeable: UI automation uses the user's personal chats;
Cloud API uses a business number and has Meta's 24-hour customer-service window,
template rules and per-number limits.

## 2. Phase 1 — UI automation (this release)

What exists and what changed:

- `core/src/main/resources/knowledge/apps/whatsapp/APP.md` covers both
  `com.whatsapp` and `com.whatsapp.w4b`, Bengali/English labels, search and
  contact verification, send/receive steps, delivery ticks, groups, attachments,
  dual-app/work-profile cases and the confirmation rule.
- `core/src/main/resources/skills/messaging/SKILL.md` now lists `whatsapp`, so
  WhatsApp tasks pull in the messaging skill (read → find the right chat →
  draft → confirm → send → verify).
- The existing chat idea “Tell the family group on WhatsApp I’ll be late tonight”
  already targets `com.whatsapp`.
- Sending is an outward action: `ApprovalPolicy` asks the user on the confirmation
  card; unattended or non-UI runs are denied. No auto-send path exists.

Verification still needed on the phone (Redmi 9T, Android 12/MIUI):

1. Open WhatsApp from a Bengali voice command.
2. Search a contact by name and by number; open a group and read sender names.
3. Draft a Bengali message, check the confirmation card, send, and read the ticks.
4. Send a photo/document through the attachment picker.
5. Test WhatsApp Business (`com.whatsapp.w4b`) and a dual-app/work-profile copy.
6. Test failure paths: wrong contact, no network, red exclamation mark, revoked
   accessibility permission.

Known limits: WhatsApp's UI changes between versions and languages; the agent
must read the screen instead of assuming fixed coordinates. Voice messages are
not recorded on the user's behalf.

## 3. Phase 2 — Cloud API architecture

```
WhatsApp user
   │  message
   ▼
Meta Cloud API ──webhook──► connector (Python, always online)
   │                              │  POST /api/v1 tasks (private LAN/VPN)
   │                              ▼
   │                         JHA phone (plans + executes)
   │                              │  result / question
   │  Graph API send ◄────────────┘
   ▼
WhatsApp user
```

The connector is a companion, not a second agent: the phone still plans and
executes, exactly like `companions/mika-feishu`. This keeps the Android app free
of Meta SDKs, secrets and webhook code, and lets the connector run on a small
server or a home computer.

### 3.1 Why a connector is required

Cloud API has no long-polling receive API. Meta only delivers inbound messages
to a public HTTPS webhook. A phone-only implementation would still need a tunnel
and a foreground service; a companion is simpler, testable and works with the
existing task API.

### 3.2 Credentials and setup

The user creates a Meta app with the WhatsApp product and provides:

- `phone_number_id` (the business number, not the display phone number)
- a permanent System User access token (`whatsapp_business_messaging`)
- the app secret (webhook signature verification)
- a random verify token chosen by the user
- the business number itself, verified in Meta Business Manager

The connector stores them locally with mode 600, never prints them, and never
commits them. `doctor` checks the Graph API token and the phone's task API
version without sending a message.

### 3.3 Webhook

- `GET /webhook` answers Meta's `hub.challenge` only when `hub.verify_token`
  matches.
- `POST /webhook` verifies `X-Hub-Signature-256` (HMAC-SHA256 of the raw body
  with the app secret) before parsing anything; invalid signatures get 403.
- Deduplicate by WhatsApp message id in SQLite; a retried webhook must not run
  the task twice.
- Accept only private text messages from the paired owner, ignore groups,
  statuses, bot echoes and messages older than five minutes.
- Answer Meta quickly (200) and process asynchronously; failures are logged
  without leaking message text.

### 3.4 Pairing and ownership

The first inbound message is not trusted. As with the Feishu connector, `run`
prints a one-time code; the owner sends `/pair <code>` from the business
number within ten minutes. Only that WhatsApp id may submit tasks. Pairing is
local state, revocable with `unpair`.

### 3.5 Graph API send rules

- Send only replies to the owner, as plain text first.
- Respect the 24-hour customer-service window. Outside it, only approved
  templates are allowed; the first version reports this instead of inventing a
  template.
- Chunk long results; retry only on 429/5xx with bounded backoff and idempotent
  client keys where possible.
- Media (images/documents) comes after text; downloads are size-limited and
  scanned by type.
- Phone-side confirmation still wins: the connector cannot approve an outward
  action for the user. If the task asks a question, relay it verbatim; payment,
  login, verification codes and takeover stay on the phone.

### 3.6 State

SQLite tables: `settings`, `pairing`, `messages` (id, direction, wa_id, text
hash, received_at, status), `tasks` (task_id, conversation_id, last_status,
question, result, verified), `dedupe` (webhook message id). Message text is kept
only as long as needed to answer and deduplicate; logs redact it.

## 4. Phases

1. **P0 (done):** app knowledge + messaging skill; phone verification checklist.
2. **P1:** connector skeleton — config, webhook verification/signature, Graph
   send client, fake-server tests; no real credentials needed in CI.
3. **P2:** task API bridge (submit, poll, answer, cancel), pairing, dedupe.
4. **P3:** media, templates, deployment guide (systemd/Docker, Cloudflare Tunnel
   or Tailscale Funnel), Bengali docs.
5. **P4:** Meta app review if the number must message people outside the owner;
   until then the connector is owner-only.

## 5. Tests

- Unit: signature accept/reject, verify-token handshake, dedupe, owner filter,
  24-hour window, chunking, retry/backoff, redaction.
- Contract: fake Graph API and fake phone task API, asserting exact JSON and no
  secrets in logs.
- Manual: one real owner number, one read-only task, one question, one long
  result, one expired window; verify no duplicate task after webhook replay.
- CI: Python matrix like `mika-feishu`; Android tests cover only phase 1.

## 6. Open questions

- Which number: a new eSIM/second SIM, or a number the user already owns?
- Where does the connector run: home computer with a tunnel, or a small VPS?
- Is the owner-only mode enough for now, or is messaging other people required
  (that needs Meta review and templates)?
- Should phase 2 also mirror WhatsApp Cloud messages into JHA's in-app channel
  list, or keep them in the companion only?
