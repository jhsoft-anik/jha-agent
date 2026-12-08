<div align="center">

# JHA

**Junior Harness Agent** — the AI assistant that lives in your phone.
Say one sentence, and it gets the job done in the background while you keep using your phone as usual.

[![Download APK](https://img.shields.io/badge/Download%20APK-Android%2010%2B-2ea043?style=for-the-badge&logo=android&logoColor=white)](https://github.com/reviewtopperjhanik-a11y/jha-agent/releases/latest)
[![Get started ↓](#get-started)](#get-started)
[![Docs](docs/README.en.md)](docs/README.en.md)

<sub>Bangla-first · Open source</sub>

</div>

## What it can do

- **Operate any app in the background** — messages, WhatsApp, shopping, settings. It works on a separate
  background screen, so your own screen is never taken over.
- **Chat that acts** — ask in Bangla, English or any supported language; set the chat reply language
  separately in Settings.
- **Calls** — in-app voice calls and AI phone calls, with a per-call language you choose in Settings.
- **Offline Bangla voice** — dedicated on-device speech recognition packs, including a Bengali
  FastConformer pack, downloaded on demand.
- **Browse the web** — compare products, gather prices and summarise pages into tables, with sources.
- **Files and code** — read and organise files, photos and documents, and run Python in a built-in
  sandbox to analyse, chart and convert them.
- **Images and video** — generate posters, invitations and short clips from a sentence.
- **Memory and skills** — it remembers your preferences and turns finished jobs into reusable skills.

Sensitive actions (sending a message, paying, deleting) stop for your confirmation by default.
If you prefer, turn on **Approved** mode in Settings and JHA will not ask again.

## Get started

1. **Install** the APK from the [latest release](https://github.com/reviewtopperjhanik-a11y/jha-agent/releases/latest)
   (Android 10 or newer; allow installs from your browser/file manager when prompted).
2. **Add a model** — Settings → Models: add your AI provider and API key (any OpenAI-compatible
   provider works). JHA talks only to the provider you choose; there is no JHA server.
3. **Just ask** — type or speak in chat: *"WhatsApp e Rahim ke kalke 10 tay meeting er kotha bolo"*,
   and watch it work in the background.

Updates arrive in the app: when a new build is published, JHA pops up with what changed,
and one tap downloads and installs it.

Voice input and voice packs are optional extras in Settings → Voice.

## Privacy and safety

- No JHA server, no account, no tracking — your data stays on your phone.
- Confirmation before outward or irreversible actions (turn off only if you choose Approved mode).
- No root needed. The Linux sandbox for code runs entirely on-device.

## Build from source

Requirements: JDK 17 and the Android SDK (platform 35).

```bash
git clone https://github.com/reviewtopperjhanik-a11y/jha-agent.git
cd jha-agent
./gradlew :app:assembleDebug
```

Release APKs are built and signed by GitHub Actions. Offline voice packs are catalogued in
`tools/voice-models/` (see `packs.json` there).

## License

Apache-2.0 — see [LICENSE](LICENSE). Bundled third-party components and their licenses are
listed in [NOTICE](NOTICE) and in Settings → About → Licenses.
