# Waste Time Phone Protector

A tiny Android app that stops YouTube and Facebook scrolling in Brave. Long videos from creators you like and Facebook Marketplace stay possible; Shorts, Reels and endless feed time do not.

## What it does

Three places are guarded, each with its own daily clock:

| Place | Default limit | Pause "Why are you here?" | Puzzle to raise the limit | Blocked outright |
|---|---|---|---|---|
| YouTube | 25 min | yes | above 25 min | Shorts |
| Facebook (feed, groups, profiles) | 25 min | yes | above 25 min | Reels |
| Facebook Marketplace | 60 min | no | never | - |

A lock in one place leaves the other two open. The rows below say "YouTube"; Facebook behaves the same way.

| Situation | What happens |
|---|---|
| A YouTube Shorts page or a Facebook Reel in Brave (link or an in-page button) | Sent Back at once. If still there, "Shorts are blocked" / "Reels are blocked" covers it with a Leave button. Always, budget or not. |
| Opening YouTube in Brave (first time today, or after more than 5 minutes away) | 5 seconds of grace (a yellow "Pause in 5s" label), then the "Why are you here?" pause. The buttons unlock after a 10-second wait: the three situations below, and on Facebook two more reasons. "Just bored" works at once and goes Home. |
| Tapping 💩 Bathroom, 🍽️ Eating or 🚌 Train / bus on the pause | Opens the site for a session of 10, 20 or 30 minutes by the wall clock. Then the pause comes back, also in mid-video. The label shows the session or the daily limit, whichever ends first. The minutes count toward the daily limit, the lock still wins, and Shorts and Reels stay blocked. |
| Brave opens on a YouTube tab you did not want | Use the 5 seconds of grace to switch tab, go Back, or tap the address bar. While you type in the address bar nothing covers the screen, however long it takes. Grace seconds are not counted. |
| Watching YouTube in Brave | Counts seconds only while a YouTube page is on screen (screen on, Brave in front). A small "12m" label shows time left; it turns red in the last 3 minutes. On Facebook the label says which clock is running: "FB 12m" or "Market 38m". |
| Facebook Marketplace | Counts on its own clock, with no pause. Going from Marketplace to the feed after more than 5 minutes brings the Facebook pause back. |
| Daily limit used up (default 25 min) | "YouTube is locked until tomorrow" with one button: Leave. No password, no override. Lifts at midnight. The same 5 seconds of grace come first ("Lock in 5s"), so a locked YouTube tab never traps you in Brave. |
| Lowering the limit in the app | Applies immediately. |
| Raising the limit up to 25 min | Applies from tomorrow. |
| Raising above 25 min (YouTube, Facebook) | Each +5 step needs 3 solved problems in a row (multiplication, number sequence, a small coding question). One wrong answer starts over with new problems. Still applies from tomorrow. |
| Raising the Marketplace limit | No puzzle, up to 240 min. Applies from tomorrow. |

The app screen shows protection status and one tab per place (green, or red when locked) with today's minutes, the limit, and the last 7 days.

## Changes

- **0.3.2:** the 10-second wait is back on YouTube and now also holds the 💩 / 🍽️ / 🚌 buttons, on YouTube and Facebook.
- **0.3.1:** "A specific video" and "A creator I follow" are gone from the YouTube pause, and the wait with them.
- **0.3:** 💩 / 🍽️ / 🚌 buttons on the pause: no 10-second wait, but a session of 10 / 20 / 30 minutes. The pause screen scrolls when it does not fit.
- **0.2:** 5 seconds of grace before the pause or the lock; typing in the address bar counts as leaving; default limit 25 min, and the puzzle starts above 25. Facebook in Brave is guarded like YouTube on its own clock, Reels are bounced like Shorts, and Marketplace has its own 60 min clock with no pause and no puzzle.
- **0.1:** first version.

## Download

Grab the APK from the [Releases](https://github.com/brchn6/waste-time-phone-protector/releases) page, copy it to your phone and open it (allow "Install unknown apps" for your file manager when asked). Then turn the service on (below).

## Not covered (by design)

Other browsers (Chrome, Samsung Internet), the YouTube and Facebook apps, Messenger, picture-in-picture windows, and audio that keeps playing after you leave. The protection can always be switched off in Settings or over adb: it guards against the bored, impulsive moment, not a planned bypass.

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
- **Only Brave:** the service subscribes to `com.brave.browser` events only and acts only on YouTube and Facebook pages.
- **Nothing about what you watch is stored or logged:** only seconds per day and the limit of each place live in the app's private preferences (`used_<date>` and `limit` for YouTube, the same with `fb_` and `market_` in front for Facebook and Marketplace). Logcat shows only the action and the place (`action COUNT YOUTUBE used=67`), never addresses.

## How it reads Brave

Brave's address bar (`com.brave.browser:id/url_bar`) normally shows only the host (`m.youtube.com`), but it shows the full address (`m.youtube.com/shorts/<id>`) for a moment on every navigation, including YouTube's in-page Shorts button. The service reads the bar on each Brave event and keeps the last value, so that flash is what catches Shorts. While the bar is focused (you are typing) its text is ignored and the page counts as left: no pause, no lock, no counting. The bar is looked up in every Brave window, so a menu or paste popup on top does not hide it. The once-a-second tick looks at the topmost app window (not the active window, so the app's own overlays do not count as "left Brave").

**Marketplace.** Because Brave shortens the address to the bare host (`facebook.com`) between navigations, a bare host means "still on this site", not "on the front page". `PageTracker` therefore remembers Marketplace from the last address that had `/marketplace` in it, until an address with another path, or another site, shows up. Two consequences:

- A Marketplace tab that Brave reopens after you visited another site reads as plain Facebook (pause, Facebook clock) if its address is already shortened, until you open something inside Marketplace. Seen on the phone 2026-12-15: an untouched Marketplace tab still showed `facebook.com/marketplace/` 40 seconds after loading, and coming back to Brave on it read as Marketplace.
- Known gap: going from Marketplace to Facebook's front page, whose address is the bare host, looks the same as staying. That page runs on the Marketplace clock until the next address with a path.

## Code map

| File | Role |
|---|---|
| `java/com/wastetimeprotector/Zone.java` | The three guarded places: store keys, default limit, pause or not, puzzle or not (pure Java) |
| `java/com/wastetimeprotector/UrlRules.java` | Address-bar text -> OTHER / YOUTUBE / SHORTS / FACEBOOK / REELS / MARKETPLACE (pure Java) |
| `java/com/wastetimeprotector/PageTracker.java` | Remembers Marketplace across bare-host readings of the bar (pure Java) |
| `java/com/wastetimeprotector/Budget.java`, `Budgets.java` | Seconds per day, limit rules, 7-day history, one budget per place (pure Java) |
| `java/com/wastetimeprotector/Situation.java` | Bathroom, eating, train / bus: emoji, label, session minutes (pure Java) |
| `java/com/wastetimeprotector/GuardBrain.java` | Per-second decision for the place on screen: count, grace, pause, lock, bounce Shorts and Reels (pure Java) |
| `java/com/wastetimeprotector/Challenge.java` | The puzzle for raising a limit above its default; never for Marketplace (pure Java) |
| `java/com/wastetimeprotector/GuardService.java` | Accessibility service: reads Brave, ticks, applies decisions |
| `java/com/wastetimeprotector/Overlays.java` | Pause, lock and "blocked" screens; the time-left and grace label |
| `java/com/wastetimeprotector/MainActivity.java` | Settings screen, one tab per place |
| `docs/superpowers/specs/`, `docs/superpowers/plans/` | Design and implementation plan |

## Build (no gradle)

Requires an Android SDK (platform 35 + build-tools 35) and a JDK 17.

```bash
./test.sh                                    # unit tests on the desktop JVM, prints PASS 236
./build.sh                                   # produces out/WasteTimeProtector.apk
adb install -r --no-incremental out/WasteTimeProtector.apk
```

Set `ANDROID_HOME` and `JAVA_HOME` if your SDK/JDK live elsewhere (defaults: `/home/barc/Android/Sdk`, `/home/barc/tools/jdk17`).

**Signing key:** `~/.config/waste-time-phone-protector/debug.keystore` (override with `WTP_KEYSTORE`), created on the first build. Keep it: an APK signed with a new key cannot update the installed app. Never commit it.

## Verify on a phone

```bash
adb logcat -c; adb logcat -s WasteTime          # in one terminal
adb shell am start -a android.intent.action.VIEW -d https://m.youtube.com/ com.brave.browser
#   -> action GRACE YOUTUBE and a yellow "Pause in 5s" label, then after 5 s action SHOW_PAUSE YOUTUBE and the pause screen
adb shell am start -a android.intent.action.VIEW -d https://m.youtube.com/shorts/ com.brave.browser
#   -> action BOUNCE YOUTUBE, Brave goes back
adb shell am start -a android.intent.action.VIEW -d https://www.facebook.com/ com.brave.browser
#   -> action GRACE FACEBOOK, then after 5 s action SHOW_PAUSE FACEBOOK
adb shell am start -a android.intent.action.VIEW -d https://www.facebook.com/marketplace/ com.brave.browser
#   -> action COUNT MARKETPLACE and a "Market 59m" label, no pause
adb shell am start -a android.intent.action.VIEW -d https://www.facebook.com/reel/1234567890 com.brave.browser
#   -> action BOUNCE FACEBOOK, Brave goes back
```

The three Facebook lines were run on the Galaxy A73 on 2026-12-15 and gave these log lines. Do not run `adb shell uiautomator dump` while checking: it restarts the phone's accessibility services, so the app logs `service connected` and starts its grace and pause memory from zero.

Grace: open Brave on a YouTube tab and tap the address bar within 5 seconds -> `action GRACE YOUTUBE`, then `action NONE`, and no pause while you type.

Lock: in the app lower the limit to 1 minute, then open YouTube in Brave -> `action GRACE YOUTUBE`, then `action SHOW_LOCK YOUTUBE` and the lock screen. (This really locks YouTube until midnight.)

Note: Samsung blocks `adb shell input tap` unless "USB debugging (Security settings)" is on, so taps inside pages are tested by hand.
