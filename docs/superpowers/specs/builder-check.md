# Builder check: open questions before planning

Ranked by importance.

1. **What should happen to video that keeps playing after "Leave" or the lock?** Brave can keep YouTube audio playing in the background and in picture-in-picture. Pressing Home on the lock or the Shorts overlay does not stop that playback. The doc counts only on-screen seconds, so a video started before the lock could keep playing after the budget runs out, uncounted. Does leaving have to stop playback (for example by sending a media pause key or closing the tab), and does a PiP window count as "on screen" and get locked? If the answer is yes, the plan needs media-session handling and PiP detection. If it is no, both are an accepted loophole like the other browsers, and the plan stays simple.

2. **Is `music.youtube.com` in scope?** The host list is exact and leaves it out, so YouTube Music in Brave would be neither counted nor locked. If Bar listens to music there, putting it in scope would use up the 20 minutes on background listening and lock his music. The answer decides the host-matching rule, and whether audio-only use counts at all.

3. **Can the one build Bar installs include the test hook that shrinks the limit?** `build.sh` (as in ClipSpeak) makes a single debug-signed APK; there is no separate release build. An adb broadcast that resets or shrinks the limit would ship to the phone. That is probably fine, since adb is already an accepted bypass, but the doc says "debug builds only", which this toolchain does not have. Should the plan add a build flag for it, or is it acceptable to ship the hook?

Nothing else important is left. The view ids, the constants, incognito handling and the overlay look are the builder's to decide.
