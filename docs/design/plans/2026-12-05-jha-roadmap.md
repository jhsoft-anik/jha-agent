# JHA roadmap: from Mika fork to Bangla-first agent platform

> Status: living document. Product name: **JHA** (full name: **JHA - Junior Harness Agent**).
> Application id and code namespace are `com.jhsoft.jha` (package refactor
> completed in 0.4.0). Assistant name: **Junior**. Written 2026-12-05.

সংক্ষেপে: বাংলা-প্রথম ভয়েস এজেন্ট → মিনি অ্যাপ ইকোসিস্টেম → চ্যানেল ইন্টিগ্রেশন (WhatsApp সহ)।

## 1. Bengali-first assistant (in progress)

What exists: full Bengali UI (`values-bn`, machine translated first pass), Bengali
speech-language mapping for STT/TTS, Bengali memory phrases, Bengali call-farewell
patterns, Bengali approval wording.

Next:
- Native-speaker review of the machine translation (core screens first: onboarding,
  chat, permissions, confirmation card).
- Test Bengali TTS (Google TTS `bn-BD` voice) and STT (Gemini or the on-device
  Dolphin pack) on the Redmi 9T; record which sounds best per use (chat vs calls).
- Keep `values-bn` in sync with every new upstream string (regeneration script).

## 2. Mini app platform (system exists, ecosystem missing)

The fork already contains Mika's mini app system: per-app SQLite database, WebView UI
with a component library, actions, feeds (schedule / web check / notification), undo,
versioning, `.mikaapp` export/import, a market that reads a public GitHub repo
(`miniapps/index.json` + `miniapps/<name>.mikaapp`), and the `miniapp_*` tools the
model uses to build and operate apps.

Next:
- Create the catalog repository `jha-miniapps` (public) with `miniapps/index.json`.
- Ship the first Bengali-first apps:
  - class routine and alerts (Gono Bishwabidyalay, like gbdesk)
  - expense ledger (খরচের হিসাব)
  - medicine reminder (notification feed)
  - prayer times / qibla
  - exam countdown and study tracker
- Point the app's market setting at the catalog and document the Bengali authoring
  guide so others can contribute.
- On-demand apps: "Junior, make me an app for X" via `miniapp_save`; verify the loop
  end to end on the phone.

## 3. Messaging channels

What exists upstream: Telegram, Discord, Slack, WeChat bots as private channels.

Next:
- **WhatsApp via UI automation (possible now)**: the app knowledge for
  `com.whatsapp` and `com.whatsapp.w4b` is updated (Bengali labels, send/verify
  steps, confirmation rule), and the messaging skill now lists WhatsApp. Sending
  goes through the approval card (outward-action policy). Device verification is
  still pending because ADB was unavailable.
- **WhatsApp Business Cloud API (later)**: a real channel needs a Meta business
  account, a phone number, an access token and a public webhook. Architecture,
  security and phases are in
  [2026-12-07-whatsapp-cloud-api.md](2026-12-07-whatsapp-cloud-api.md); the
  connector will submit tasks to the phone's task API like `mika-feishu`.
- A mini app action that hands a message to WhatsApp is a cheap intermediate step.

## 4. Branding and distribution

- All user-facing strings say JHA (app) or Junior (assistant), in every
  language; protocol identifiers keep their upstream spelling where changing
  them would break existing data.
- Launcher label: JHA. Full name shown in About: JHA - Junior Harness Agent.
  The assistant introduces itself as Junior; the default persona nickname is
  Junior.
- Stable release signing in `jha-ci`/`jha-agent` secrets; every build publishes a
  prerelease with the APK so updating keeps app data.
- Sideload distribution only; no Play Store for an accessibility-driven agent.

## 4b. Package identity: `com.jhsoft.jha`

Decision (2026-12-07): the application id becomes `com.jhsoft.jha`. The earlier
blueprint draft said `com.jsoft.jceagent`; the user's later choice wins.

Two separate phases, because they carry very different risk:

- Phase A - applicationId only (small, DONE in 0.3.0: `com.jhsoft.jha`): change `applicationId` in
  `app/build.gradle.kts` (keep the Kotlin namespace for now). It installs as a
  NEW app next to `com.jha2.app`: the old data does not carry over, so back up
  and restore through the app's backup/restore (settings, chats, mini apps).
- Phase B - full package refactor (DONE in 0.4.0): Kotlin namespace
  `com.wangzan101.mika` -> `com.jhsoft.jha` across ~1,670 source files and
  ~3,075 files referencing the package, including the AIDL package, manifests,
  resources, baseline profile and tests. Remaining `mika` spellings are
  protocol identifiers that would break existing data if changed: `mika.local`
  hosts, `mika_*` tool names, `.mikaapp`, `MIKA_*` variables, the `IMikaShell`
  interface name and the `mikarun` binary. The upstream voice-model download
  URL still points at the upstream release because JHA does not mirror the
  ~100 MB packs yet.

## 4c. WhatsApp Cloud API integration

Goal: the user tells JHA to send a WhatsApp message, and the agent gets
delivery feedback. Source: the user's blueprint (2026-12-07).

Two independent paths:

- UI automation (available today): WhatsApp app knowledge exists, so the agent
  can drive the WhatsApp app through accessibility with the usual approval card
  before sending. No backend needed.
- Official Cloud API (new project, needs external accounts): Meta WhatsApp
  Business Cloud API plus a small backend.
  - Meta Business account, a WhatsApp phone number, `PHONE_NUMBER_ID`,
    `META_APP_SECRET`, `META_VERIFY_TOKEN`, permanent access token.
  - Next.js dashboard on Vercel: webhook verify + receive, send endpoint
    (bearer-token auth for the app), status endpoint, per-contact AI auto-reply
    toggle, message/log views.
  - Firebase Firestore as shared real-time state
    (`whatsapp_contacts`, `whatsapp_messages`, `whatsapp_logs`).
  - Android side: a `channel/whatsapp` bridge in the app calling the backend,
    agent tools `send_whatsapp_message(phone, message)` and
    `get_recent_whatsapp_chats(limit)`, and the Menia UI showing live messages
    and AI action logs.
  - Keep it separate from the existing WeChat accessibility channel.
  - Webhook requests must be verified with `X-Hub-Signature-256` (HMAC-SHA256
    with `META_APP_SECRET`); the dashboard needs real auth.


### Wake word

- Entry points today: hold-to-talk in the chat and capsule, and the Android
  default-assistant role (long-press). With the assistant named Junior, saying
  "Junior, ..." at any of those entry points addresses it by name.
- Always-on "Junior" detection is not implemented. It needs a foreground
  microphone service, an on-device keyword spotter (the bundled sherpa-onnx
  stack can host one), battery/doze exemptions and a clear privacy switch.
  This is a P2 item; do not fake it with a background recognizer that drains
  the battery.

## 5. Testing and hardware

- Only one phone (Redmi 9T, Android 12 / MIUI) is available today; the planned
  3-OEM matrix is on hold.
- Add a Bengali voice test checklist that runs after each APK: TTS, STT, call
  handling, approval wording.

## 6. Upstream sync

- Our fork base is Mika upstream `4c0c183`. Cherry-pick upstream fixes as they land
  (tracked in git log), re-run the golden regeneration workflow
  (`update_snapshots=true`) whenever prompts or tool schemas change.
