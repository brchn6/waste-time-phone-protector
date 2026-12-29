package com.wastetimeprotector;

import static com.wastetimeprotector.GuardBrain.Action.*;
import static com.wastetimeprotector.UrlRules.Kind.*;

import java.time.LocalDate;

final class GuardBrainTest {
    private static Budgets fresh() { return new Budgets(new BudgetTest.MapStore()); }

    static void run() {
        youtube();
        facebookAndMarketplace();
        situations();
    }

    private static void youtube() {
        LocalDate d = LocalDate.of(2026, 12, 10);
        int limitS = Zone.YOUTUBE.defaultLimitMin * 60;
        Budgets budgets = fresh();
        Budget budget = budgets.get(Zone.YOUTUBE);
        GuardBrain g = new GuardBrain(budgets);

        T.eq("off youtube", NONE, g.tick(true, true, false, OTHER, 0, d));
        T.eq("no zone off the guarded sites", null, g.zone());
        // Arriving on YouTube: 5 s of grace before the pause, to leave a stale tab.
        T.eq("arrival starts grace", GRACE, g.tick(true, true, false, YOUTUBE, 1000, d));
        T.eq("zone is youtube", Zone.YOUTUBE, g.zone());
        T.eq("grace starts at 5 s", 5, g.graceSecondsLeft(1000));
        T.eq("still grace under 5 s", GRACE, g.tick(true, true, false, YOUTUBE, 5000, d));
        T.eq("last second of grace", 1, g.graceSecondsLeft(5000));
        T.ok("no pause during grace", !g.pauseShowing());
        T.eq("grace does not count", 0, budget.usedSeconds(d));
        T.eq("pause once grace is over", SHOW_PAUSE, g.tick(true, true, false, YOUTUBE, 6000, d));
        T.eq("no grace left", 0, g.graceSecondsLeft(6000));
        T.ok("pause showing", g.pauseShowing());
        T.eq("pause does not count", 0, budget.usedSeconds(d));
        g.pauseAnswered(7000);
        T.ok("pause gone", !g.pauseShowing());
        T.eq("counts after pause", COUNT, g.tick(true, true, false, YOUTUBE, 8000, d));
        T.eq("one second counted", 1, budget.usedSeconds(d));
        T.eq("typing an address no count", NONE, g.tick(true, true, true, YOUTUBE, 9000, d));
        T.eq("no zone while typing", null, g.zone());
        T.eq("screen off no count", NONE, g.tick(false, true, false, YOUTUBE, 10_000, d));
        T.eq("brave background no count", NONE, g.tick(true, false, false, YOUTUBE, 11_000, d));
        T.eq("still one second", 1, budget.usedSeconds(d));
        T.eq("back within 5 min: no grace, no pause", COUNT, g.tick(true, true, false, YOUTUBE, 9000 + 300_000, d));
        g.tick(true, true, false, OTHER, 400_000, d);
        T.eq("back after >5 min: grace first", GRACE, g.tick(true, true, false, YOUTUBE, 400_000 + 300_001, d));
        T.eq("back after >5 min pauses", SHOW_PAUSE, g.tick(true, true, false, YOUTUBE, 400_000 + 305_001, d));
        T.eq("shorts leave even mid-pause", BOUNCE, g.tick(true, true, false, SHORTS, 800_000, d));
        T.eq("shorts still there after Back", BOUNCE, g.tick(true, true, false, SHORTS, 801_000, d));
        T.eq("nothing on the other clocks", 0,
                budgets.get(Zone.FACEBOOK).usedSeconds(d) + budgets.get(Zone.MARKETPLACE).usedSeconds(d));

        // A stale YouTube tab left during the grace: no pause, and the next arrival gets a full grace.
        GuardBrain gLeave = new GuardBrain(fresh());
        T.eq("stale tab: grace", GRACE, gLeave.tick(true, true, false, YOUTUBE, 0, d));
        T.eq("switched away in time", NONE, gLeave.tick(true, true, false, OTHER, 3000, d));
        T.ok("never paused", !gLeave.pauseShowing());
        T.eq("next arrival: grace again", GRACE, gLeave.tick(true, true, false, YOUTUBE, 60_000, d));
        T.eq("a full 5 s again", 5, gLeave.graceSecondsLeft(60_000));

        // Typing in the address bar is leaving: the pause never lands mid-typing.
        GuardBrain gType = new GuardBrain(fresh());
        gType.tick(true, true, false, YOUTUBE, 0, d);
        T.eq("typing during grace", NONE, gType.tick(true, true, true, YOUTUBE, 2000, d));
        T.eq("typing past the grace: no pause", NONE, gType.tick(true, true, true, YOUTUBE, 30_000, d));
        T.ok("no pause while typing", !gType.pauseShowing());
        T.eq("back on the page without leaving: grace again", GRACE, gType.tick(true, true, false, YOUTUBE, 31_000, d));
        T.eq("shorts leave even mid-grace", BOUNCE, gType.tick(true, true, false, SHORTS, 32_000, d));

        // Lock: a fresh brain on a budget already at the limit.
        Budgets fullAll = fresh();
        Budget full = fullAll.get(Zone.YOUTUBE);
        for (int i = 0; i < limitS; i++) full.addSecond(d);
        GuardBrain gFull = new GuardBrain(fullAll);
        T.eq("locked: grace first", GRACE, gFull.tick(true, true, false, YOUTUBE, 0, d));
        T.eq("locked shows lock, not pause", SHOW_LOCK, gFull.tick(true, true, false, YOUTUBE, 5000, d));
        T.eq("locked grace does not count", limitS, full.usedSeconds(d));
        T.eq("shorts beats lock", BOUNCE, gFull.tick(true, true, false, SHORTS, 6000, d));
        T.eq("lock lifts next day -> pause", SHOW_PAUSE, gFull.tick(true, true, false, YOUTUBE, 7000, d.plusDays(1)));

        // Crossing the limit: the last second still counts, the next tick locks.
        Budgets edgeAll = fresh();
        Budget edge = edgeAll.get(Zone.YOUTUBE);
        for (int i = 0; i < limitS - 1; i++) edge.addSecond(d);
        GuardBrain gEdge = new GuardBrain(edgeAll);
        gEdge.tick(true, true, false, YOUTUBE, 0, d);
        gEdge.tick(true, true, false, YOUTUBE, 5000, d);
        gEdge.pauseAnswered(5000);
        T.eq("last second counts", COUNT, gEdge.tick(true, true, false, YOUTUBE, 6000, d));
        T.eq("then locked at once", SHOW_LOCK, gEdge.tick(true, true, false, YOUTUBE, 7000, d));

        // A pass from yesterday does not carry over midnight.
        GuardBrain gMid = new GuardBrain(fresh());
        gMid.tick(true, true, false, YOUTUBE, 0, d);
        gMid.tick(true, true, false, YOUTUBE, 5000, d);
        gMid.pauseAnswered(5000);
        T.eq("watching before midnight", COUNT, gMid.tick(true, true, false, YOUTUBE, 6000, d));
        T.eq("new day asks again", SHOW_PAUSE, gMid.tick(true, true, false, YOUTUBE, 7000, d.plusDays(1)));
    }

    private static void facebookAndMarketplace() {
        LocalDate d = LocalDate.of(2026, 12, 15);
        Budgets all = fresh();
        Budget yt = all.get(Zone.YOUTUBE), fb = all.get(Zone.FACEBOOK), market = all.get(Zone.MARKETPLACE);
        GuardBrain g = new GuardBrain(all);

        // Facebook: the same guard as YouTube, on its own clock.
        T.eq("facebook arrival: grace", GRACE, g.tick(true, true, false, FACEBOOK, 0, d));
        T.eq("zone is facebook", Zone.FACEBOOK, g.zone());
        T.eq("facebook pause", SHOW_PAUSE, g.tick(true, true, false, FACEBOOK, 5000, d));
        g.pauseAnswered(5000);
        T.eq("facebook counts", COUNT, g.tick(true, true, false, FACEBOOK, 6000, d));
        T.eq("on the facebook clock", 1, fb.usedSeconds(d));
        T.eq("not on the youtube clock", 0, yt.usedSeconds(d));

        // A pass on Facebook is not a pass on YouTube.
        T.eq("youtube asks for itself: grace", GRACE, g.tick(true, true, false, YOUTUBE, 7000, d));
        T.eq("youtube asks for itself: pause", SHOW_PAUSE, g.tick(true, true, false, YOUTUBE, 12_000, d));
        T.eq("back on facebook within 5 min: no pause", COUNT, g.tick(true, true, false, FACEBOOK, 13_000, d));
        T.ok("the youtube pause is gone with youtube", !g.pauseShowing());
        T.eq("youtube was never passed: grace again", GRACE, g.tick(true, true, false, YOUTUBE, 14_000, d));
        g.tick(true, true, false, FACEBOOK, 15_000, d);

        // Reels are left at once and never counted.
        T.eq("reels bounce", BOUNCE, g.tick(true, true, false, REELS, 16_000, d));
        T.eq("zone of a reel is facebook", Zone.FACEBOOK, g.zone());
        T.eq("reels do not count", 3, fb.usedSeconds(d));

        // Marketplace: no pause, no grace, its own clock.
        T.eq("marketplace counts at once", COUNT, g.tick(true, true, false, MARKETPLACE, 17_000, d));
        T.eq("zone is marketplace", Zone.MARKETPLACE, g.zone());
        T.eq("on the marketplace clock", 1, market.usedSeconds(d));
        T.eq("the facebook clock stands still", 3, fb.usedSeconds(d));
        T.eq("typing on marketplace no count", NONE, g.tick(true, true, true, MARKETPLACE, 18_000, d));

        // Drifting from Marketplace to the feed after more than 5 minutes: the pause is back.
        g.tick(true, true, false, MARKETPLACE, 19_000, d);
        g.tick(true, true, false, MARKETPLACE, 400_000, d);
        T.eq("feed after a long marketplace stay: grace", GRACE, g.tick(true, true, false, FACEBOOK, 401_000, d));
        T.eq("then the pause", SHOW_PAUSE, g.tick(true, true, false, FACEBOOK, 406_000, d));
        T.eq("marketplace again: no pause", COUNT, g.tick(true, true, false, MARKETPLACE, 407_000, d));

        // Marketplace used up: grace, then its own lock. Facebook and YouTube stay open.
        Budgets usedUp = fresh();
        for (int i = 0; i < Zone.MARKETPLACE.defaultLimitMin * 60; i++) usedUp.get(Zone.MARKETPLACE).addSecond(d);
        GuardBrain gm = new GuardBrain(usedUp);
        T.eq("marketplace locked: grace first", GRACE, gm.tick(true, true, false, MARKETPLACE, 0, d));
        T.eq("marketplace lock", SHOW_LOCK, gm.tick(true, true, false, MARKETPLACE, 5000, d));
        T.eq("the lock is marketplace's", Zone.MARKETPLACE, gm.zone());
        T.eq("facebook is not locked with it: grace", GRACE, gm.tick(true, true, false, FACEBOOK, 6000, d));
        T.eq("facebook asks, does not lock", SHOW_PAUSE, gm.tick(true, true, false, FACEBOOK, 11_000, d));
        gm.pauseAnswered(11_000);
        T.eq("facebook counts", COUNT, gm.tick(true, true, false, FACEBOOK, 12_000, d));
        T.eq("marketplace opens next day, no pause", COUNT, gm.tick(true, true, false, MARKETPLACE, 13_000, d.plusDays(1)));

        // Facebook used up: Marketplace still works.
        Budgets fbFull = fresh();
        for (int i = 0; i < Zone.FACEBOOK.defaultLimitMin * 60; i++) fbFull.get(Zone.FACEBOOK).addSecond(d);
        GuardBrain gf = new GuardBrain(fbFull);
        gf.tick(true, true, false, FACEBOOK, 0, d);
        T.eq("facebook lock", SHOW_LOCK, gf.tick(true, true, false, FACEBOOK, 5000, d));
        T.eq("marketplace still open", COUNT, gf.tick(true, true, false, MARKETPLACE, 6000, d));
        T.eq("reels beat the lock", BOUNCE, gf.tick(true, true, false, REELS, 7000, d));
    }

    /** A brain on the pause screen of a zone at 5 s, answered with a situation. */
    private static GuardBrain inSession(Budgets all, Situation why, LocalDate d) {
        GuardBrain g = new GuardBrain(all);
        g.tick(true, true, false, YOUTUBE, 0, d);
        g.tick(true, true, false, YOUTUBE, 5000, d);
        g.pauseAnswered(5000, why);
        return g;
    }

    private static void situations() {
        LocalDate d = LocalDate.of(2026, 12, 29);
        T.eq("bathroom minutes", 10, Situation.BATHROOM.minutes);
        T.eq("eating minutes", 20, Situation.EATING.minutes);
        T.eq("transit minutes", 30, Situation.TRANSIT.minutes);

        for (Situation why : Situation.values()) {
            long end = 5000 + why.minutes * 60_000L;
            GuardBrain g = inSession(fresh(), why, d);
            T.eq(why + " counts", COUNT, g.tick(true, true, false, YOUTUBE, 6000, d));
            T.eq(why + " time left", why.minutes * 60 - 1, g.sessionSecondsLeft(6000));
            T.eq(why + " last moment", COUNT, g.tick(true, true, false, YOUTUBE, end - 1, d));
            T.eq(why + " over: asks again", SHOW_PAUSE, g.tick(true, true, false, YOUTUBE, end, d));
            T.eq(why + " over: no session", -1, g.sessionSecondsLeft(end));
            // A normal reason after a session has no end.
            g.pauseAnswered(end + 1000);
            T.eq(why + " then a reason", COUNT, g.tick(true, true, false, YOUTUBE, end + 2000, d));
            T.eq(why + " reason has no end", COUNT, g.tick(true, true, false, YOUTUBE, end + 7_200_000, d));
            T.eq(why + " reason shows no session", -1, g.sessionSecondsLeft(end + 7_200_000));
        }

        // Leaving for less than 5 minutes neither extends nor ends the session.
        long end = 5000 + 600_000;
        GuardBrain back = inSession(fresh(), Situation.BATHROOM, d);
        back.tick(true, true, false, OTHER, 400_000, d);
        T.eq("back inside the session", COUNT, back.tick(true, true, false, YOUTUBE, 500_000, d));
        T.eq("session not extended", SHOW_PAUSE, back.tick(true, true, false, YOUTUBE, end, d));

        // Coming back after it ran out: a new arrival, so grace first.
        GuardBrain late = inSession(fresh(), Situation.BATHROOM, d);
        late.tick(true, true, false, OTHER, end - 10_000, d);
        T.eq("back after the end: grace", GRACE, late.tick(true, true, false, YOUTUBE, end + 10_000, d));
        T.eq("then the pause", SHOW_PAUSE, late.tick(true, true, false, YOUTUBE, end + 15_000, d));

        // A session opens one place only, and never Shorts.
        GuardBrain one = inSession(fresh(), Situation.EATING, d);
        T.eq("shorts bounce in a session", BOUNCE, one.tick(true, true, false, SHORTS, 6000, d));
        one.tick(true, true, false, FACEBOOK, 7000, d);
        T.eq("facebook still asks", SHOW_PAUSE, one.tick(true, true, false, FACEBOOK, 12_000, d));

        // The daily limit beats a session.
        Budgets nearly = fresh();
        for (int i = 0; i < Zone.YOUTUBE.defaultLimitMin * 60 - 1; i++) nearly.get(Zone.YOUTUBE).addSecond(d);
        GuardBrain full = inSession(nearly, Situation.TRANSIT, d);
        T.eq("last second of the day", COUNT, full.tick(true, true, false, YOUTUBE, 6000, d));
        T.eq("lock beats the session", SHOW_LOCK, full.tick(true, true, false, YOUTUBE, 7000, d));
    }
}
