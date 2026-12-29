# JUNIOR OS Launcher — Update List (2026-12-29)

> ভিত্তি: build-120 (`junior-os-launcher` branch) ব্যবহার করে পাওয়া সমস্যা +
> open-source launcher (KISS, Lawnchair/Launcher3) structure বিশ্লেষণ।
> লক্ষ্য: AI-controlled, voice-controlled, Jarvis-এর মতো launcher।

## 1. এখনই ঠিক করতে হবে (P0) — ব্যবহারকারীর বলা ৩ সমস্যা

### 1.1 Settings-এ Launcher option নেই
- এখন MainActivity Settings-এ launcher-এর কোনো entry নেই, launcher থেকেও
  settings-এ যাওয়ার পথ নেই (Hub-এর gear শুধু theme toggle করে)।
- যোগ করতে হবে:
  - JHA Settings-এ নতুন **"JUNIOR OS Launcher"** section:
    - Status: এখন default Home app কোনটা (resolve HOME intent দিয়ে দেখা)
    - Button: **Open JUNIOR OS Home** (সরাসরি `JuniorLauncherActivity`)
    - Button: **Set as default Home app** (`RoleManager.ROLE_HOME` request,
      না হলে `Settings.ACTION_HOME_SETTINGS`)
    - Launcher prefs: শুরুতে কোন panel, robot animation on/off,
      icon override reset, wake-word status
  - একই section-এ যাওয়ার জন্য MainActivity-তে models-এর মতো
    `EXTRA_OPEN_ROUTE`-ধাঁচের extra (route id সহ)।
  - Launcher Hub থেকে gear → settings-এর launcher section-এ।

### 1.2 App Drawer থেকে কোনো app খোলে না — root cause পাওয়া গেছে
- `JuniorLauncherActivity`-তে `busy` flag: Voice / Draft / Robot-tap path-এ
  `busy = true` করা হয় কিন্তু **কখনো false করা হয় না**
  (OpenVoice, OpenDraft, onWake — তিন জায়গায়ই reset নেই)।
- একবার mic/robot/command ব্যবহার করলেই `busy` চিরদিন true থাকে:
  - `submit()` early-return করে (কিছুই হয় না)
  - `AppsPanel.onOpen` guard `if (!busy)` — drawer tap আর কাজ করে না
- Fix: app tap-এ busy guard তুলে দেওয়া (app সবসময় সাথে সাথে খুলবে),
  voice/draft path-এ সবসময় reset (try/finally), ON_RESUME-এ busy reset।

### 1.3 Robot-এ কথা বললে call screen-এ চলে যায়, জায়গায় শোনা যায় না
- এখন robot/mic tap → `MainActivity` + `EXTRA_OPEN_VOICE_CALL` →
  full-screen voice-call page। ব্যবহারকারী JUNIOR OS-এর জায়গাতেই
  শুনতে/কথা বলতে চায়, call পেছনে চলুক।
- নতুন আচরণ (in-place voice):
  - Robot tap / mic → robot `listening`, island expand, waveform —
    **activity বদলাবে না**।
  - শোনার কাজ চলবে existing voice stack দিয়ে (`app.voice`:
    SystemSpeech / VoiceInput) launcher activity-র ভেতরেই;
    transcript island/pill-এ দেখাবে।
  - Final transcript → একই command plan (theme/panel/app/draft);
    draft হলে তবেই MainActivity chat-এ যাবে (ব্যবহারকারীর ইচ্ছায়)।
  - অন্য app-এ থাকলে আগের মতো capsule hold-to-talk/arc কাজ করবে।
  - Wake word (`HotwordService`) এখন MainActivity খোলে — launcher
    foreground হলে in-place listening শুরু করার flow যোগ করতে হবে।

## 2. Performance (সবচেয়ে দ্রুত ও smooth করার জন্য)

- **Icon loading:** এখন সব launchable activity-র icon 128px bitmap করে
  আগেই decode হয় (একই app-এর একাধিক activity হলে duplicate) —
  drawer প্রথমবার খুলতে দেরি। Fix: package অনুযায়ী dedupe,
  per-item lazy icon load + in-memory cache, ছোট size (96px)।
- **Animations:** Robot-এর halo/float/blink infinite animation চলতেই
  থাকে যখন panel-টা composed থাকে (pager-এর পাশের panel-ও composed
  থাকে, অন্য app সামনে থাকলেও composition বেঁচে থাকে)।
  Fix: panel != Home বা activity paused হলে animation pause।
- **Cold start:** Hub-এর summary `ProviderStore.get()` দিয়ে file load
  করে — IO-তে আছে, তবু প্রথমবার jank হতে পারে। Summary cache করা।
- **Baseline Profile:** perf build variant আছেই; launcher cold-start
  path-এর জন্য baseline profile generate করা (P2)।

## 3. Navigation ঠিক করা

- Edge arrow `38dp` — touch target ছোট, pager gesture-এর সাথে লাগে।
  48dp করা + panel বদলালে লুকানো।
- Gesture pill `132x5dp` clickable এলাকা খুব ছোট, কোনো label/semantics নেই।
- Dots: ছোট Box clickable, semantics নেই — TalkBack-এ পড়া যায় না।
- **Swipe-up = drawer** (সব launcher-এর standard) এখন নেই — যোগ করতে হবে।
- Double-tap / swipe-down gesture assignable করা (KISS/Lawnchair ধাঁচ) — P2।
- Back behavior: panel-এ থাকলে Home panel-এ ফেরা ঠিক আছে; shade খোলা
  থাকলে shade বন্ধ — এটা রাখতে হবে, TalkBack semantics সহ।

## 4. Notification shade আসল বানানো

- এখন shade-এর Wi-Fi/BT/DND tile শুধু settings খোলে, state দেখায় না;
  notification card দুটো hardcoded fake লেখা।
- আসল করতে হবে:
  - Notifications: app-এর নিজস্ব `NoticeListenerService` (proactive
    system-এর notification listener) থেকে বর্তমান notifications পড়ে
    Junior AI Summary-তে দেখানো। Permission না থাকলে guide।
  - Wi-Fi/BT state: `ConnectivityManager` / `BluetoothAdapter` থেকে পড়া,
    tap করলে system settings (state বদলানো যায় না normal app দিয়ে)।
  - DND state: `NotificationManager.isNotificationPolicyAccessGranted`
    + `currentInterruptionFilter`।
  - Brightness/volume slider আসল — brightness-এ WRITE_SETTINGS
    permission flow রাখা (এখন আছে)।
- সীমাবদ্ধতা: system status-bar pull-down system shade-এর জন্য reserve
  থাকে; আমাদের strip status bar-এর নিচে রাখতে হবে (এখন 44dp আছে,
  একটু বাড়ানো যেতে পারে)।

## 5. Open-source launcher থেকে নেওয়া structure (KISS + Lawnchair)

| অংশ | KISS | Lawnchair (Launcher3) | JUNIOR OS-এ অবস্থা |
|---|---|---|---|
| মূল পৃষ্ঠা | search-first list, favorites bar | workspace pages + hotseat dock | ৩ panel swipe আছে; dock/pinned row নেই |
| App drawer | search (app/contact/setting), frecency ranking | all-apps list + search + predicted row | search+category আছে; frecency/predicted নেই |
| Search | সবকিছুর একটাই search | global search (app/contact/web) | command bar আছে, contact/setting search নেই |
| Widgets | widget picker আছে | AppWidgetHost + full picker | নেই (সবচেয়ে বড় কাজ) |
| Folders | favorites দিয়ে | workspace folders | নেই |
| Icon customization | theme color | icon packs, themed icons, font | Icon Studio (in-drawer render) আছে; icon pack নেই |
| Notification dots | আছে (listener দিয়ে) | আছে | নেই — listener permission লাগবে |
| Gestures | swipe/double-tap actions | assignable gestures | শুধু panel swipe |
| Settings | search/history/favorites settings | grouped: Home/Drawer/Dock/Gestures/Notifications/Search/Advanced + backup | নেই (§1.1) |
| Recents | — | QuickStep (root/priv required) | অসম্ভব normal app দিয়ে — capsule দিয়ে চলবে |

## 6. Update list (priority অনুযায়ী)

### P0 — পরের build-এই (কার্যক্ষমতা)
1. busy-flag bug fix (§1.2) — drawer থেকে app খোলা।
2. Settings-এ Launcher section + "Open launcher" + "Set as default HOME" (§1.1)।
3. In-place voice: robot tap = জায়গায় listening, transcript দেখানো,
   call screen-এ না যাওয়া (§1.3)।
4. Icon lazy-load + dedupe (§2)।

### P1 — প্রতিদিন ব্যবহারযোগ্য করা
5. Shade-এ আসল notifications + device state (§4)।
6. Navigation: swipe-up drawer, arrow/pill touch target, semantics (§3)।
7. Robot animation off-panel pause (§2)।
8. Dock: pinned/favorite apps row Home panel-এর নিচে (frecency সহ)।
9. Long-press app menu: App info, Uninstall, Icon Studio shortcut।
10. Hub-এ আসল quota: provider allowance + KeyPool cooldown state
    (শুধু key সংখ্যা নয়)।

### P2 — launcher পূর্ণতা
11. Widget host (AppWidgetHost + picker) — বড় কাজ, আলাদা করে পরিকল্পনা।
12. Folders (drag বা menu দিয়ে)।
13. Notification badging/dots on icons (listener permission সহ)।
14. Gesture customization (double-tap, swipe up/down-এ action)।
15. Launcher settings backup/restore।
16. Baseline profile (§2)।

### P3 — Jarvis স্তর (AI control)
17. **Gemini JSON planner**: blueprint অনুযায়ী structured plan —
    কিন্তু execution হবে JHA-এর আসল agent/task/capsule দিয়ে
    (virtual display-তে background-এ কাজ, ব্যবহারকারী Home-এই থাকবে,
    capsule arc-এ progress)। Fly-to-app animation = cosmetic layer।
18. Confirmation: sensitive action-এ আগের ApprovalPolicy preview —
    launcher কখনো চুপিচুপি পাঠাবে/কিনবে না।
19. Memory surfacing: সর্বশেষ lesson + proactive summary Home card-এ।
20. Wake word → in-place listening (§1.3), TTS reply in-place,
    stop/barge-in control island-এ।

## 7. যা করা যাবে না (Android সীমা, আগেই জানানো)
- Recents screen replace (QuickStep — system-privileged/root লাগে)।
- System status-bar pull-down intercept (system shade-এর জন্য reserve)।
- অন্য app-এর icon সত্যিকারে বদলে দেওয়া (Icon Studio শুধু নিজের
  drawer/home-এর rendering বদলায়)।
- Play Store release (accessibility automation policy) — sideload APK-ই পথ।
