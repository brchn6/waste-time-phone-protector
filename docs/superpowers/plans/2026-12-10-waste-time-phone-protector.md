# Waste Time Phone Protector Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** An Android app that blocks YouTube Shorts in Brave, shows a "Why are you here?" pause before YouTube, and locks YouTube in Brave until midnight after 20 on-screen minutes a day.

**Architecture:** One accessibility service (`GuardService`) reads Brave's address bar, ticks once a second, and asks a pure-Java decision class (`GuardBrain`) what to do: count, show pause, show lock, leave Shorts, or nothing. All rules (URL classification, budget, pause timing) live in plain Java classes with no `android.*` imports, so they are unit-tested on the desktop JVM. Overlays are `TYPE_ACCESSIBILITY_OVERLAY` windows (no permission needed). A settings activity shows today's usage, the limit, and 7-day history.

**Tech Stack:** Java 17 (`--release 17`), Android SDK platform 35 + build-tools 35, no gradle (raw aapt2/javac/d8/zipalign/apksigner like `~/dev/clipspeak/build.sh`), desktop `java` for unit tests with a hand-rolled assert harness (no JUnit, no new dependencies).

**Spec:** `docs/superpowers/specs/2026-12-10-waste-time-phone-protector-design.md`

## Global Constraints

- Project root: `/home/barc/dev/waste-time-phone-protector`. Package `com.wastetimeprotector`. App label "Waste Time Protector". Log tag `WasteTime`.
- `minSdkVersion 26`, `targetSdkVersion 35`. SDK `${ANDROID_HOME:-/home/barc/Android/Sdk}`, JDK `${JAVA_HOME:-/home/barc/tools/jdk17}` (system has no javac).
- Zero `<uses-permission>` entries. `aapt2 dump permissions out/WasteTimeProtector.apk` must print only the package line.
- Signing key: `${WTP_KEYSTORE:-$HOME/.config/waste-time-phone-protector/debug.keystore}`, never inside `out/`, never committed.
- Watched package: `com.brave.browser` only. YouTube hosts: `youtube.com`, `www.youtube.com`, `m.youtube.com`, `youtu.be`. `music.youtube.com` is NOT YouTube.
- Default daily limit 20 minutes. Lowering applies now; raising applies from tomorrow. Day = local calendar date, resets at midnight.
- Pause shows on first YouTube visit of the day or after more than 5 minutes away (`PAUSE_GAP_MS = 300_000`); countdown 10 s (`PAUSE_COUNTDOWN_S = 10`). Reasons: "A specific video", "A creator I follow", "Just bored" ("Just bored" = Home).
- Pill turns warning-colored at 3 minutes left or less (`WARN_SECONDS = 180`).
- Never log URLs or titles. Never pause media. Never act outside Brave.
- No package-manager installs. No `git push` without Bar's go.

## Review Focus

1. Address bar while typing (e.g. "youtube shorts funny", "m.youtube.co") must classify as NOT_YOUTUBE, never trigger pause/lock. Test in Task 2.
2. Lookalike hosts (`youtube.com.evil.net`, `notyoutube.com`, `music.youtube.com`) must be NOT_YOUTUBE. Test in Task 2.
3. Midnight passes while Bar is on YouTube: used resets to 0, lock lifts, a pending higher limit takes effect. Test in Task 3.
4. Service killed and restarted mid-day: today's used seconds survive (read from the Store). Test in Task 3.
5. Shorts opened with no Back history (Back does not leave): after the Back attempt the brain still says LEAVE_SHORTS, and the service shows the Shorts overlay. Test in Task 4; on-phone check in Task 6.

---

## File Structure

| File | Responsibility |
|---|---|
| `AndroidManifest.xml` | activity + accessibility service, no permissions |
| `build.sh` | build signed APK to `out/WasteTimeProtector.apk` |
| `test.sh` | compile pure classes + tests with javac, run on desktop JVM |
| `java/com/wastetimeprotector/UrlRules.java` | pure: address-bar text -> `Kind` |
| `java/com/wastetimeprotector/Store.java` | pure: tiny key-value interface |
| `java/com/wastetimeprotector/Budget.java` | pure: per-day used seconds, limit rules, history |
| `java/com/wastetimeprotector/GuardBrain.java` | pure: per-tick decision |
| `java/com/wastetimeprotector/PrefsStore.java` | Android: `Store` over SharedPreferences |
| `java/com/wastetimeprotector/GuardService.java` | Android: read URL bar, tick, apply decisions |
| `java/com/wastetimeprotector/Overlays.java` | Android: pause, lock, Shorts, pill views |
| `java/com/wastetimeprotector/MainActivity.java` | Android: settings screen |
| `tests/com/wastetimeprotector/*Test.java`, `tests/.../T.java`, `tests/.../RunAll.java` | desktop tests |
| `res/xml/guard_service.xml`, `res/values/strings.xml`, `res/drawable/ic_launcher.xml` | resources |
| `README.md`, `.gitignore`, `.memory/{progress,decisions,lessons}.md` | handoff |

---

### Task 1: Scaffold, build and test pipeline

**Files:**
- Create: `.gitignore` (`out/`, `*.apk`, `*.keystore`, `.memory/`, `.idea/`, `*.iml`), `AndroidManifest.xml`, `build.sh`, `test.sh`, `res/values/strings.xml`, `res/xml/guard_service.xml`, `res/drawable/ic_launcher.xml`, `java/com/wastetimeprotector/MainActivity.java` (stub: TextView "Waste Time Protector"), `java/com/wastetimeprotector/GuardService.java` (stub: empty `onAccessibilityEvent`, `onInterrupt`), `tests/com/wastetimeprotector/T.java`, `tests/com/wastetimeprotector/RunAll.java`, `README.md` (build section only), `.memory/progress.md`, `.memory/decisions.md`, `.memory/lessons.md`

**Interfaces:**
- Produces: `T.eq(String name, Object expected, Object actual)`, `T.ok(String name, boolean cond)`; `RunAll.main` calls each `*Test.run()` and exits 1 if `T.failures > 0`, printing `PASS n` / `FAIL n`.
- Produces: `./build.sh` -> `out/WasteTimeProtector.apk`; `./test.sh` -> runs RunAll.

- [ ] **Step 1:** `git init` in the project root (Bar asked to set up the project). The spec file already exists under `docs/`.
- [ ] **Step 2:** Write `build.sh` adapted from `~/dev/clipspeak/build.sh`: java dir `java/com/wastetimeprotector`, output name `WasteTimeProtector.apk`, keystore path from Global Constraints. Use a glob that includes nested classes (`find "$OUT/classes" -name '*.class'`) for d8.
- [ ] **Step 3:** `res/xml/guard_service.xml`: `typeWindowStateChanged|typeWindowContentChanged|typeViewTextChanged`, `feedbackGeneric`, flags `flagRetrieveInteractiveWindows|flagReportViewIds|flagIncludeNotImportantViews`, `canRetrieveWindowContent="true"`, `android:packageNames="com.brave.browser"`, `notificationTimeout="200"`, description string.
- [ ] **Step 4:** Manifest: launcher `MainActivity` (exported), `GuardService` with `BIND_ACCESSIBILITY_SERVICE` and the meta-data; versionCode 1, versionName 0.1; theme `@android:style/Theme.DeviceDefault.DayNight` (follows system light/dark).
- [ ] **Step 5:** `test.sh`: `javac --release 17 -d out/test` over `UrlRules.java Store.java Budget.java GuardBrain.java` (only those that exist) plus `tests/com/wastetimeprotector/*.java`, then `java -cp out/test com.wastetimeprotector.RunAll`. Same `JAVA_HOME` default.
- [ ] **Step 6: Verify build.** Run `./build.sh && $ANDROID_HOME/build-tools/35.0.0/aapt2 dump permissions out/WasteTimeProtector.apk`. Expected: `DONE: out/WasteTimeProtector.apk`, permissions output is only `package: com.wastetimeprotector`.
- [ ] **Step 7: Verify tests run.** `./test.sh` with zero tests. Expected: `PASS 0`, exit 0.
- [ ] **Step 8: Commit** `git add .gitignore AndroidManifest.xml build.sh test.sh res java tests README.md docs && git commit -m "Scaffold Waste Time Protector: build and test pipeline"`.

### Task 2: UrlRules

**Files:**
- Create: `java/com/wastetimeprotector/UrlRules.java`, `tests/com/wastetimeprotector/UrlRulesTest.java`; Modify: `RunAll.java`

**Interfaces:**
- Produces: `enum UrlRules.Kind { NOT_YOUTUBE, YOUTUBE, SHORTS }`; `static UrlRules.Kind UrlRules.classify(String addressBarText)` (null/blank -> NOT_YOUTUBE).

- [ ] **Step 1: Failing tests** in `UrlRulesTest.run()`:

```java
T.eq("watch", YOUTUBE, classify("https://m.youtube.com/watch?v=abc"));
T.eq("no scheme", YOUTUBE, classify("m.youtube.com/@creator"));
T.eq("home", YOUTUBE, classify("youtube.com"));
T.eq("www upper", YOUTUBE, classify("HTTPS://WWW.YouTube.com/feed/subscriptions"));
T.eq("short link", YOUTUBE, classify("youtu.be/abc"));
T.eq("shorts", SHORTS, classify("https://m.youtube.com/shorts/xyz"));
T.eq("shorts no scheme", SHORTS, classify("youtube.com/shorts/xyz?feature=share"));
T.eq("shorts root", SHORTS, classify("m.youtube.com/shorts"));
T.eq("typing search", NOT_YOUTUBE, classify("youtube shorts funny"));
T.eq("partial host", NOT_YOUTUBE, classify("m.youtube.co"));
T.eq("lookalike suffix", NOT_YOUTUBE, classify("youtube.com.evil.net/shorts/x"));
T.eq("lookalike prefix", NOT_YOUTUBE, classify("notyoutube.com"));
T.eq("music", NOT_YOUTUBE, classify("music.youtube.com/watch?v=1"));
T.eq("path mention", NOT_YOUTUBE, classify("google.com/search?q=youtube.com/shorts"));
T.eq("null", NOT_YOUTUBE, classify(null));
T.eq("blank", NOT_YOUTUBE, classify("  "));
```

- [ ] **Step 2:** `./test.sh` -> compile failure (UrlRules missing).
- [ ] **Step 3:** Implement: trim, lowercase, strip scheme, reject anything containing whitespace, host = text up to first `/ ? #`, strip `:port`; exact host match against the set; SHORTS when path equals `/shorts` or starts with `/shorts/`.
- [ ] **Step 4:** `./test.sh` -> `PASS 16`.
- [ ] **Step 5: Commit** `"UrlRules: classify Brave address bar text"`.

### Task 3: Store and Budget

**Files:**
- Create: `java/com/wastetimeprotector/Store.java`, `java/com/wastetimeprotector/Budget.java`, `tests/com/wastetimeprotector/BudgetTest.java` (with a `MapStore` test double inside); Modify: `RunAll.java`

**Interfaces:**
- Produces: `interface Store { int getInt(String key, int def); void putInt(String key, int value); String getString(String key, String def); void putString(String key, String value); }`
- Produces: `class Budget` with `Budget(Store store)`, `static final int DEFAULT_LIMIT_MIN = 20`, and:
  - `void addSecond(LocalDate today)` (rolls over first, then +1 used)
  - `int usedSeconds(LocalDate today)`
  - `int limitMinutes(LocalDate today)` (applies a pending limit whose effective date <= today)
  - `int remainingSeconds(LocalDate today)` (never negative)
  - `boolean isLocked(LocalDate today)` (`usedSeconds >= limitMinutes*60`)
  - `void requestLimit(int minutes, LocalDate today)` (clamp 1..240; lower or equal -> now, clears pending; higher -> pending from `today+1`)
  - `Integer pendingLimit()` (null if none)
  - `int[] lastDaysMinutes(LocalDate today, int days)` (oldest first, today last, minutes rounded down)
- Keys: `used_<yyyy-MM-dd>`, `limit`, `pending_limit`, `pending_from`. Keep at most 14 `used_` days (delete older on rollover is optional; reading only 7).

- [ ] **Step 1: Failing tests:**

```java
LocalDate d1 = LocalDate.of(2026,12,10), d2 = d1.plusDays(1);
Budget b = new Budget(new MapStore());
T.eq("default limit", 20, b.limitMinutes(d1));
for (int i = 0; i < 1199; i++) b.addSecond(d1);
T.ok("not locked at 1199s", !b.isLocked(d1));
T.eq("remaining 1s", 1, b.remainingSeconds(d1));
b.addSecond(d1);
T.ok("locked at 1200s", b.isLocked(d1));
T.eq("remaining 0", 0, b.remainingSeconds(d1));
// midnight
T.ok("unlocked next day", !b.isLocked(d2));
T.eq("used resets", 0, b.usedSeconds(d2));
// persistence across restart
MapStore s = new MapStore(); Budget a = new Budget(s);
for (int i = 0; i < 300; i++) a.addSecond(d1);
T.eq("survives restart", 300, new Budget(s).usedSeconds(d1));
// lower now
a.requestLimit(5, d1);
T.eq("lower applies now", 5, a.limitMinutes(d1));
T.ok("locked after lowering to 5", a.isLocked(d1));
// raise tomorrow
a.requestLimit(30, d1);
T.eq("raise waits", 5, a.limitMinutes(d1));
T.eq("pending", 30, a.pendingLimit());
T.eq("raise applies tomorrow", 30, a.limitMinutes(d2));
T.eq("pending cleared", null, a.pendingLimit());
// clamp
a.requestLimit(0, d2);
T.eq("clamp min 1", 1, a.limitMinutes(d2));
// history
int[] h = a.lastDaysMinutes(d2, 7);
T.eq("history length", 7, h.length);
T.eq("yesterday 5 min", 5, h[5]);
T.eq("today 0", 0, h[6]);
```

- [ ] **Step 2:** `./test.sh` -> compile failure.
- [ ] **Step 3:** Implement `Store` and `Budget` per Interfaces.
- [ ] **Step 4:** `./test.sh` -> all pass.
- [ ] **Step 5: Commit** `"Budget: daily seconds, limit rules, history"`.

### Task 4: GuardBrain

**Files:**
- Create: `java/com/wastetimeprotector/GuardBrain.java`, `tests/com/wastetimeprotector/GuardBrainTest.java`; Modify: `RunAll.java`

**Interfaces:**
- Consumes: `UrlRules.Kind`, `Budget`.
- Produces: `enum GuardBrain.Action { NONE, COUNT, SHOW_PAUSE, SHOW_LOCK, LEAVE_SHORTS }`; `GuardBrain(Budget budget)`; `static final long PAUSE_GAP_MS = 300_000`;
  - `Action tick(boolean screenOn, boolean braveOnTop, UrlRules.Kind kind, long nowMs, LocalDate today)` called once a second
  - `void pauseAnswered(long nowMs)` (Bar passed the pause; stop showing it)
  - `boolean pauseShowing()`
- Rules, in order: not on YouTube (screen off, Brave not on top, or NOT_YOUTUBE) -> record `lastOnYoutubeMs = nowMs` only when previously on YouTube, return NONE. SHORTS -> LEAVE_SHORTS (no count). Locked -> SHOW_LOCK. Pause needed (no pass yet today, or `nowMs - lastOnYoutubeMs > PAUSE_GAP_MS` since leaving) and not yet answered for this visit -> SHOW_PAUSE (no count). Otherwise `budget.addSecond(today)` and COUNT. Crossing the limit on this tick still returns COUNT; the next tick returns SHOW_LOCK.

- [ ] **Step 1: Failing tests** (t in ms, d = 2026-12-10):

```java
T.eq("off youtube", NONE, g.tick(true, true, NOT_YOUTUBE, 0, d));
T.eq("first visit pauses", SHOW_PAUSE, g.tick(true, true, YOUTUBE, 1000, d));
T.eq("pause does not count", 0, budget.usedSeconds(d));
g.pauseAnswered(2000);
T.eq("counts after pause", COUNT, g.tick(true, true, YOUTUBE, 3000, d));
T.eq("screen off no count", NONE, g.tick(false, true, YOUTUBE, 4000, d));
T.eq("brave background no count", NONE, g.tick(true, false, YOUTUBE, 5000, d));
T.eq("back within 5 min no pause", COUNT, g.tick(true, true, YOUTUBE, 5000 + 299_000, d));
g.tick(true, true, NOT_YOUTUBE, 400_000, d);
T.eq("back after >5 min pauses", SHOW_PAUSE, g.tick(true, true, YOUTUBE, 400_000 + 300_001, d));
T.eq("shorts leave even mid-pause", LEAVE_SHORTS, g.tick(true, true, SHORTS, 800_000, d));
T.eq("shorts still there after Back", LEAVE_SHORTS, g.tick(true, true, SHORTS, 801_000, d));
// lock: fresh brain on a budget already at limit
for (int i = 0; i < 1200; i++) full.addSecond(d);
T.eq("locked shows lock, not pause", SHOW_LOCK, gFull.tick(true, true, YOUTUBE, 0, d));
T.eq("shorts beats lock", LEAVE_SHORTS, gFull.tick(true, true, SHORTS, 1000, d));
T.eq("lock lifts next day -> pause", SHOW_PAUSE, gFull.tick(true, true, YOUTUBE, 2000, d.plusDays(1)));
```

- [ ] **Step 2:** `./test.sh` -> compile failure.
- [ ] **Step 3:** Implement per rules above. Pause "answered today" resets when `today` changes.
- [ ] **Step 4:** `./test.sh` -> all pass.
- [ ] **Step 5: Commit** `"GuardBrain: per-second decisions for pause, lock, Shorts"`.

### Task 5: GuardService reads Brave and counts (no overlays yet)

**Files:**
- Create: `java/com/wastetimeprotector/PrefsStore.java`; Modify: `GuardService.java`

**Interfaces:**
- Consumes: `UrlRules.classify`, `Budget`, `GuardBrain`, `Store`.
- Produces: `PrefsStore(Context ctx)` over prefs file `"wtp"`; `GuardService` static `GuardService.instance` (null when not running) and `Budget GuardService.budget()` for MainActivity; a hook `void apply(GuardBrain.Action a)` that Task 6 fills (here: only logs action changes and performs `GLOBAL_ACTION_BACK` on LEAVE_SHORTS).

- [ ] **Step 1: Find Brave's URL bar id on the phone.** With Brave showing `m.youtube.com`: `adb shell uiautomator dump /sdcard/u.xml && adb pull /sdcard/u.xml /tmp/claude-1000/s/491765814127/scratchpad/u.xml` and search for the node whose text is the URL. Expected: `com.brave.browser:id/url_bar`. Record the id found in `.memory/lessons.md` if different.
- [ ] **Step 2: Implement.** On events from `com.brave.browser`, read `findAccessibilityNodeInfosByViewId(<url bar id>)` on the active window root; if found and non-empty keep it as `lastUrl`. A `Handler` posts a 1 s tick: `screenOn = PowerManager.isInteractive()`, `braveOnTop` = active window root's package is `com.brave.browser` (via `getRootInActiveWindow()`; our own overlay windows are excluded because overlays are not the active window), `kind = UrlRules.classify(lastUrl)`, then `apply(brain.tick(...))`. Log only `Action` transitions and `used=<s>`; never the URL.
- [ ] **Step 3: Build and install.** `./build.sh && adb install -r --no-incremental out/WasteTimeProtector.apk && adb shell settings put secure enabled_accessibility_services <existing>:com.wastetimeprotector/com.wastetimeprotector.GuardService && adb shell settings put secure accessibility_enabled 1` (read the existing list first with `settings get`, keep ClipSpeak's entry).
- [ ] **Step 4: Verify on phone.** `adb logcat -c; adb logcat -s WasteTime` while running `adb shell am start -a android.intent.action.VIEW -d https://m.youtube.com/watch?v=dQw4w9WgXcQ com.brave.browser`. Expected: `SHOW_PAUSE` (logged, no overlay yet). Then a Shorts URL: `LEAVE_SHORTS` and Brave goes back. Then `https://example.com`: `NONE`. Screen off: `NONE`. No URL appears in the log.
- [ ] **Step 5: Commit** `"GuardService: read Brave URL bar, tick once a second"`.

### Task 6: Overlays

**Files:**
- Create: `java/com/wastetimeprotector/Overlays.java`; Modify: `GuardService.java`

**Interfaces:**
- Consumes: `GuardBrain.Action`, `GuardBrain.pauseAnswered`, `Budget.remainingSeconds`.
- Produces: `Overlays(AccessibilityService svc)` with `showPause(int remainingMin, Runnable onPass, Runnable onBored)`, `showLock()`, `showShorts()`, `showPill(int remainingSeconds)`, `hideAll()`; all windows `TYPE_ACCESSIBILITY_OVERLAY`, full-screen ones `MATCH_PARENT` and touchable, pill `FLAG_NOT_TOUCHABLE|FLAG_NOT_FOCUSABLE` top-end corner.
- Copy (exact): pause title "Why are you here?", subtitle "<n> minutes of YouTube left today", buttons "A specific video", "A creator I follow", "Just bored", enabled after a 10-second countdown shown as "Wait 10…1". Lock: "YouTube is locked until tomorrow", button "Leave". Shorts: "Shorts are blocked", button "Leave". Pill: "<n>m" (or "<s>s" under one minute), warning color at <= 180 s.

- [ ] **Step 1: Implement** `apply()`: SHOW_PAUSE -> `showPause` (if not already showing); the two reasons call `brain.pauseAnswered(now)` and hide; "Just bored", "Leave" -> `performGlobalAction(GLOBAL_ACTION_HOME)` and hide. SHOW_LOCK -> `showLock`. LEAVE_SHORTS -> Back on the first tick of a Shorts visit; if still SHORTS on the next tick -> `showShorts`. COUNT -> `showPill(remaining)`. NONE -> `hideAll()`.
- [ ] **Step 2: Build, install, verify on phone** (same URLs as Task 5):
  - Watch URL: pause appears, reasons disabled for 10 s, tapping "A creator I follow" shows the video with the pill.
  - In the app (or temporarily via Task 7 if done) set limit to 1 minute; after the remaining time: lock screen; "Leave" goes Home; reopening Brave on YouTube shows the lock again.
  - Shorts link opened fresh (`am start` in a new tab, no history): Back happens, then "Shorts are blocked" overlay if still on Shorts (Review Focus 5).
  - Any non-YouTube page and any other app: no overlay, ever.
- [ ] **Step 3: Commit** `"Overlays: pause, lock, Shorts block, remaining-time pill"`.

### Task 7: Settings screen, README, memory

**Files:**
- Modify: `MainActivity.java`, `README.md`, `.memory/progress.md`, `.memory/decisions.md`

**Interfaces:**
- Consumes: `Budget` (built over `PrefsStore`), `Budget.requestLimit`, `Budget.lastDaysMinutes`, `Budget.pendingLimit`.

- [ ] **Step 1: Implement MainActivity** (built in code, like ClipSpeak): service status line ("Protection on" / "Protection off - turn it on in Settings"), button opening `Settings.ACTION_ACCESSIBILITY_SETTINGS`; today "used X of Y min" + "Locked until tomorrow" chip when locked; limit with − / + buttons calling `requestLimit` and showing "From tomorrow: N min" when pending; 7-day bars from `lastDaysMinutes(today, 7)`. Refresh in `onResume`.
- [ ] **Step 2: Verify on phone:** lowering to 1 applies immediately (status shows used vs 1); raising shows "From tomorrow"; history bars match logged minutes.
- [ ] **Step 3: README**: what it does, usage table, enabling over adb (with the "read the existing list and join with `:`" warning, like ClipSpeak), restricted settings note, privacy (no permissions check command), build (`./build.sh`), tests (`./test.sh`), on-phone verification commands from Tasks 5-6, known loopholes (other browsers, YouTube app, PiP, background audio, adb/Settings switch-off).
- [ ] **Step 4: Full run:** `./test.sh` (all PASS) and `./build.sh` (DONE) once more.
- [ ] **Step 5:** Update `.memory/progress.md` and `.memory/decisions.md` (accessibility approach, no password, raise-from-tomorrow, no test hook).
- [ ] **Step 6: Commit** `"Settings screen, README"`.
