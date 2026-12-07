# JHA - Junior Harness Agent

A Bangla-first Android phone agent, forked from **Mika**
([`wangzan101/Mika`](https://github.com/wangzan101/Mika), Apache-2.0).
The goal is a Maya-style assistant that can actually operate the phone — with
a visible plan, a confirmation before sensitive actions, and an audit trail.

The product name is **JHA** (short) and **JHA - Junior Harness Agent** (full).
Technical identifiers keep the upstream `mika` spelling (`com.wangzan101.mika`,
`mika.local` page hosts, `mika_*` tool names, `.mikaapp` packages) so upstream
merges and existing data keep working.

**Status: Phase 0 spike.** This is not a finished product. The first job is to
prove the upstream build runs on the target phone and that the core phone-control
loop is reliable enough to justify an MVP.

## Relationship to upstream

- Upstream commit at fork time: `4c0c183` (2026-12-05).
- License: Apache-2.0. The original `LICENSE` and `NOTICE` are retained; see
  `NOTICE` for the fork statement.
- The Kotlin/Compose code, agent loop, accessibility driver, skills, and voice
  stack come from Mika. JHA-specific changes are marked in commits and docs.
- Not affiliated with Maya AI, The Hunter AI, or `getmaya.online`.

## Fork changes so far

| Area | Change |
|---|---|
| App identity | Launcher label `JHA`; `applicationId` `com.jhsoft.jha` (new identity since 0.3.0 - installs beside the old `com.jha2.app`, data moves via backup/restore). Kotlin namespace stays `com.wangzan101.mika` for now; the full package refactor is tracked in the roadmap. |
| Build | `tools/phone-build-wrappers.sh` runs the x86-64 `aapt`/`aidl`/`zipalign` through `qemu-x86_64`; `core/build.gradle.kts` uses the container's arm64 `/usr/bin/protoc`; Gradle heap and workers reduced for a 4 GB phone. |
| Safety | `ApprovalPolicy` asks for every `External`, `Irreversible`, and `Unknown` action, not just payment; unattended or off-phone runs deny those actions. `ApprovalPolicyTest` and the MCP unattended-call test lock this in. |
| Docs | `FORK.md` (this file) and the Phase 0 plan in `../JHA 2/docs/maya-spike-plan.md`. |

## Known gaps

- No wake word: Mika ships hold-to-talk. Wake-word detection is a P1 feature.
- No Bengali UI yet. Bangla STT can be tested by setting the phone's system
  language to Bengali; Bangla TTS needs a speech-language setting or a Bengali
  UI, because the TTS locale follows the app language.
- Mika's autonomous mode is an explicit opt-in that bypasses confirmations.
  Ask mode is the default; the autonomous mode needs a product/safety decision
  before release.

## Phase 0 target

1. Build and install on the Redmi 9T (Android 12, arm64).
2. Run a text command through a BYOK model.
3. Open 10 apps and tap/type/read the screen through Accessibility.
4. Test Bangla STT with the bundled Dolphin/Whisper catalog and system TTS.
5. Enforce a preview + explicit confirmation before one sensitive action.
6. Measure background survival and battery.

The detailed pass/fail criteria live in `../JHA 2/docs/maya-spike-plan.md`.

## Building on this phone

This checkout is built inside the proot Ubuntu container with the `adev`
launcher, not with the host Gradle:

```sh
adev 'sh tools/phone-build-wrappers.sh'
adev './gradlew :app:assembleDebug --console=plain --no-daemon'
```

`tools/phone-build-wrappers.sh` makes the x86-64 `aapt`/`aidl`/`zipalign`
build-tools run through `qemu-x86_64`. Mika's protobuf plugin uses the
container's arm64 `/usr/bin/protoc` when it exists and falls back to the
official Maven `protoc` artifact otherwise, so the same tree builds on a normal
desktop. These are phone-only workarounds.

### CI fallback

`.github/workflows/android-debug.yml` builds the debug APK on an Ubuntu runner
with JDK 17 and Android SDK 36, then uploads the `jha-agent-debug` artifact.
Run it manually from the Actions tab after pushing the fork to your own GitHub
repository. Do not push to `wangzan101/Mika`; the `origin` remote still points
there and is read-only for us.

APK: `app/build/outputs/apk/debug/app-debug.apk`.

## Safety and scope

- The full agent is intended for **direct APK distribution**, not Google Play:
  Play policy prohibits autonomous AccessibilityService automation by general
  assistants.
- Sensitive actions (send, call, pay, delete) must be previewed and explicitly
  confirmed. No auto-send.
- WhatsApp/Instagram automation can violate their terms and risk account bans;
  only user-initiated actions with a warning.
- Do not copy Maya's code, skill text, or branding.

## Documentation

- Upstream docs: [`docs/README.en.md`](docs/README.en.md) and [`docs/`](docs/).
- Upstream setup guide: [`docs/setup-guide.en.md`](docs/setup-guide.en.md).
- Research and spike plan: `../JHA 2/docs/maya-ai-research.md`,
  `../JHA 2/docs/maya-spike-plan.md`.
