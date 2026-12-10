# Waste Time Phone Protector - design

Date: 2026-12-10. Status: approved by Bar 2026-12-10; built as v0.1. Later addition (Bar): raising the limit above 20 min needs 3 solved puzzles.

## Intent

Bar watches YouTube on his Android phone (Samsung) only inside the Brave browser; he does not have the YouTube app. Some of that is worth it: long videos from creators he likes. The waste is scrolling: Shorts, the homepage feed, recommendations. He wants an app that ends the scrolling for him: Shorts never, YouTube as a whole capped at a small daily budget, and a pause before each visit that breaks the "open YouTube because I'm bored" reflex.

Success: on a normal day YouTube time stays at or under 20 minutes, Shorts are never watched, and the app is never in the way anywhere except YouTube in Brave.

## Goals

1. **Shorts are always blocked.** Any `youtube.com/shorts/...` page in Brave is left immediately, regardless of remaining budget.
2. **"Why are you here?" pause** before entering YouTube.
3. **Total daily YouTube limit**, default and Bar's chosen value 20 minutes. Counts only seconds when a YouTube page is on screen in Brave.
4. **Hard lock until tomorrow** when the budget is spent. No password, no extension, no override.
5. **Remaining time is visible** while on YouTube.

## Non-goals

- Other apps (Instagram, TikTok, etc.) and other sites. Only YouTube.
- Other browsers (Chrome, Samsung Internet) and the YouTube app. Known loophole, accepted for now.
- Partner password / unlock key. Bar explicitly chose: no password, just locked until tomorrow.
- Guarding the Settings pages (accessibility switch, uninstall, force stop). With no key, a guard could never be unlocked; Bar accepted that a determined Bar (or Bar with adb) can always switch it off. The app targets the bored, impulsive moment, not a planned bypass.
- Sync, accounts, cloud, analytics.
- Background playback. Bar (2026-12-10): "I only want to prevent me from looking at the screen." Audio that keeps playing after Leave or the lock is fine; the app never pauses media. Picture-in-picture windows are not tracked either (Claude's call: small, rare, keeps the plan simple).

## Anti-goals (failure even if it "works")

- Touching anything outside YouTube in Brave. Earlier experience with an accessibility tool (Select to Speak) made the phone unusable on a train; this app must be invisible everywhere else.
- Any network access or logging of what Bar watches (URLs, titles) to logcat or disk beyond day totals.
- Counting time that was not actually spent on YouTube (screen off, Brave in background, other tab).

## Constraints

- Same toolchain as ClipSpeak (`~/dev/clipspeak`): plain Java, no gradle, `build.sh` using Android SDK platform 35 + build-tools 35 at `/home/barc/Android/Sdk` and JDK 17 at `/home/barc/tools/jdk17`. minSdk 26, targetSdk 35.
- Zero manifest permissions (so no internet). Overlays use `TYPE_ACCESSIBILITY_OVERLAY`, which needs no permission (as ClipSpeak's bubble does).
- Signing key outside `out/`: `~/.config/waste-time-phone-protector/debug.keystore` (ClipSpeak lesson: a key inside `out/` was wiped every build).
- Installed via adb; accessibility service enabled by adb or the Settings switch (Android 13+ sideloaded APKs need "Allow restricted settings").

## Approaches considered

1. **Accessibility service reading Brave's address bar (chosen by Bar).** Knows the exact URL, so it can tell Shorts from videos and count real on-screen YouTube time; draws pause/lock screens over Brave. Reuses ClipSpeak's service, overlay and build patterns. Zero permissions.
2. Usage-stats API + overlay. Rejected: sees only "Brave is open", not which site, so it would limit all of Brave.
3. Local VPN that blocks youtube.com. Rejected: cannot tell Shorts from long videos (HTTPS), cannot measure watch time, heavier, touches all traffic.

## How it works (decided)

**Package / names:** app label "Waste Time Protector"; package `com.wastetimeprotector` (builder may adjust). One accessibility service (`GuardService`), one settings activity (`MainActivity`).

**Detecting YouTube in Brave.** The service watches window and content events for package `com.brave.browser`. It reads the address bar text (Chromium's URL bar view, e.g. `com.brave.browser:id/url_bar`; verify the real id on the phone). A page "is YouTube" when its host is `youtube.com`, `m.youtube.com`, `www.youtube.com` or `youtu.be`. `music.youtube.com` is out of scope (Bar does not use it in Brave), so the exact host list stays as is. Brave hides the address bar while scrolling: the service keeps the last URL it read until the bar shows a different one or Brave leaves the foreground.

**Active time.** A once-per-second tick adds to today's total only when all hold: screen is on, Brave is the foreground window, and the current URL is YouTube, and no pause/lock screen is showing. Totals are stored per calendar day (local time, reset at midnight) in SharedPreferences, written at least every few seconds so a killed service loses little.

**Shorts.** When the URL path starts with `/shorts/`, the service sends Back (`performGlobalAction(GLOBAL_ACTION_BACK)`). If still on a Shorts URL after a moment (e.g. opened from a link with no history), it shows a short "Shorts are blocked" overlay with a Leave button (Home). Always on, budget or not. Seconds on a Shorts page are not credited as watch time beyond the moment it takes to leave.

**Pause ("Why are you here?").** Shown full-screen over Brave when Bar enters YouTube after being away from it for more than 5 minutes (builder's call, see below) or for the first time today. Shows today's remaining minutes, a few reason buttons ("A specific video", "A creator I follow", "Just bored"), and a 10-second countdown before the reasons become tappable. "Just bored" leaves YouTube (Home). Time does not count while the pause shows.

**Lock.** When today's total reaches the limit, any YouTube page in Brave shows a full-screen "YouTube is locked until tomorrow" overlay with one button: Leave (Home). No way to dismiss it into YouTube. Lifts at local midnight.

**Remaining-time pill.** A small non-touchable overlay in a top corner while a YouTube page is on screen, showing minutes left (e.g. "12m"). Turns warning-colored in the last 3 minutes.

**Settings app (MainActivity).** Today: used / remaining, lock status. Daily limit control: lowering applies immediately; raising is saved as "from tomorrow" so the lock cannot be escaped mid-day. A simple 7-day history (minutes per day). Instructions and adb commands for enabling the service. Light/dark following the system.

**Privacy.** No permissions, no network, logcat shows only state changes (entered/left YouTube, seconds, lock), never URLs or titles.

## Left to the builder

- Exact Brave view ids and fallback if the URL bar id differs (inspect with `uiautomator dump` on the phone).
- Re-pause gap (5 minutes proposed) and countdown length (10 seconds proposed); both constants.
- Overlay look and wording; follow ClipSpeak's style.
- Whether incognito tabs need anything extra (they use the same URL bar, expected to be covered).
- Verification approach. Suggested: open URLs with `adb shell am start -a android.intent.action.VIEW -d <url> com.brave.browser` (a Shorts URL, a watch URL, the homepage) and watch `adb logcat -s WasteTime`. To test the lock, lower the limit to 1 minute in the app (lowering applies immediately). Decided (Claude's call): no adb test hook ships, because `build.sh` makes one APK and there is no separate debug build.

## Project setup

New folder `~/dev/waste-time-phone-protector` with the ClipSpeak layout: `AndroidManifest.xml`, `build.sh`, `java/com/wastetimeprotector/`, `res/`, `README.md`, `.memory/`, `.gitignore` (out/, *.apk, .memory/). Git repo initialised at scaffold time.
