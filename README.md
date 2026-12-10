# Waste Time Phone Protector

A tiny Android app that stops YouTube scrolling in Brave. Long videos from creators you like stay possible; Shorts and endless feed time do not.

## What it does

| Situation | What happens |
|---|---|
| A YouTube Shorts page in Brave (link or the in-page Shorts button) | Sent Back at once. If still there, "Shorts are blocked" covers it with a Leave button. Always, budget or not. |
| Opening YouTube in Brave (first time today, or after more than 5 minutes away) | "Why are you here?" pause. Reasons unlock after a 10-second wait; "Just bored" goes Home. |
| Watching YouTube in Brave | Counts seconds only while a YouTube page is on screen (screen on, Brave in front). A small "12m" label shows time left; it turns red in the last 3 minutes. |
| Daily limit used up (default 20 min) | "YouTube is locked until tomorrow" with one button: Leave. No password, no override. Lifts at midnight. |
| Lowering the limit in the app | Applies immediately. |
| Raising the limit up to 20 min | Applies from tomorrow. |
| Raising above 20 min | Each +5 step needs 3 solved problems in a row (multiplication, number sequence, a small coding question). One wrong answer starts over with new problems. Still applies from tomorrow. |

The app screen shows protection status, today's minutes, the limit, and the last 7 days.

## Download

Grab the APK from the [Releases](https://github.com/brchn6/waste-time-phone-protector/releases) page, copy it to your phone and open it (allow "Install unknown apps" for your file manager when asked). Then turn the service on (below).

## Not covered (by design)

Other browsers (Chrome, Samsung Internet), the YouTube app, picture-in-picture windows, and audio that keeps playing after you leave. The protection can always be switched off in Settings or over adb: it guards against the bored, impulsive moment, not a planned bypass.

## Turning it on

It is an accessibility service: the only way Android lets an app read Brave's address bar.

- **Over adb.** This setting is a `:`-separated list. Read it first and append, or you switch off your other services:

  ```bash
  CUR=$(adb shell settings get secure enabled_accessibility_services | tr -d '\r')
  adb shell settings put secure enabled_accessibility_services "$CUR:com.wastetimeprotector/com.wastetimeprotector.GuardService"
  adb shell settings put secure accessibility_enabled 1
  ```

  If `CUR` is `null` (no services on), put only the new entry.
- **On the phone (Samsung):** Settings -> Accessibility -> Installed apps -> Waste Time Protector -> On.
- **Installed from a downloaded APK** (not adb), Android 13+: if the switch is greyed out as "Restricted setting", go to Settings -> Apps -> Waste Time Protector -> ⋮ -> Allow restricted settings.

## Privacy

- **No internet:** the app requests zero permissions. Check: `$ANDROID_HOME/build-tools/35.0.0/aapt2 dump permissions out/WasteTimeProtector.apk` prints only the package line.
- **Only Brave:** the service subscribes to `com.brave.browser` events only and acts only on YouTube pages.
- **Nothing about what you watch is stored or logged:** only seconds per day (`used_<date>`) and the limit live in the app's private preferences. Logcat shows only actions (`action COUNT used=67`), never addresses.

## How it reads Brave

Brave's address bar (`com.brave.browser:id/url_bar`) normally shows only the host (`m.youtube.com`), but it shows the full address (`m.youtube.com/shorts/<id>`) for a moment on every navigation, including YouTube's in-page Shorts button. The service reads the bar on each Brave event and keeps the last value, so that flash is what catches Shorts. Text is ignored while the bar is focused (you are typing). The once-a-second tick looks at the topmost app window (not the active window, so the app's own overlays do not count as "left Brave").

## Code map

| File | Role |
|---|---|
| `java/com/wastetimeprotector/UrlRules.java` | Address-bar text -> NOT_YOUTUBE / YOUTUBE / SHORTS (pure Java) |
| `java/com/wastetimeprotector/Budget.java` | Seconds per day, limit rules, 7-day history (pure Java) |
| `java/com/wastetimeprotector/GuardBrain.java` | Per-second decision: count, pause, lock, leave Shorts (pure Java) |
| `java/com/wastetimeprotector/Challenge.java` | The puzzle for raising the limit above 20 min (pure Java) |
| `java/com/wastetimeprotector/GuardService.java` | Accessibility service: reads Brave, ticks, applies decisions |
| `java/com/wastetimeprotector/Overlays.java` | Pause, lock, Shorts and time-left screens |
| `java/com/wastetimeprotector/MainActivity.java` | Settings screen |
| `docs/superpowers/specs/`, `docs/superpowers/plans/` | Design and implementation plan |

## Build (no gradle)

Requires an Android SDK (platform 35 + build-tools 35) and a JDK 17.

```bash
./test.sh                                    # unit tests on the desktop JVM, prints PASS 71
./build.sh                                   # produces out/WasteTimeProtector.apk
adb install -r --no-incremental out/WasteTimeProtector.apk
```

Set `ANDROID_HOME` and `JAVA_HOME` if your SDK/JDK live elsewhere (defaults: `/home/barc/Android/Sdk`, `/home/barc/tools/jdk17`).

**Signing key:** `~/.config/waste-time-phone-protector/debug.keystore` (override with `WTP_KEYSTORE`), created on the first build. Keep it: an APK signed with a new key cannot update the installed app. Never commit it.

## Verify on a phone

```bash
adb logcat -c; adb logcat -s WasteTime          # in one terminal
adb shell am start -a android.intent.action.VIEW -d https://m.youtube.com/ com.brave.browser
#   -> action SHOW_PAUSE, the pause screen appears
adb shell am start -a android.intent.action.VIEW -d https://m.youtube.com/shorts/ com.brave.browser
#   -> action LEAVE_SHORTS, Brave goes back
```

Lock: in the app lower the limit to 1 minute, then open YouTube in Brave -> `action SHOW_LOCK` and the lock screen. (This really locks YouTube until midnight.)

Note: Samsung blocks `adb shell input tap` unless "USB debugging (Security settings)" is on, so taps inside pages are tested by hand.
