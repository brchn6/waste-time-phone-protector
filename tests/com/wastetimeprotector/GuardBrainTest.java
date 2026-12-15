package com.wastetimeprotector;

import static com.wastetimeprotector.GuardBrain.Action.*;
import static com.wastetimeprotector.UrlRules.Kind.*;

import java.time.LocalDate;

final class GuardBrainTest {
    static void run() {
        LocalDate d = LocalDate.of(2026, 12, 10);
        int limitS = Zone.YOUTUBE.defaultLimitMin * 60;
        Budget budget = new Budget(new BudgetTest.MapStore(), Zone.YOUTUBE);
        GuardBrain g = new GuardBrain(budget);

        T.eq("off youtube", NONE, g.tick(true, true, false, NOT_YOUTUBE, 0, d));
        // Arriving on YouTube: 5 s of grace before the pause, to leave a stale tab.
        T.eq("arrival starts grace", GRACE, g.tick(true, true, false, YOUTUBE, 1000, d));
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
        T.eq("screen off no count", NONE, g.tick(false, true, false, YOUTUBE, 10_000, d));
        T.eq("brave background no count", NONE, g.tick(true, false, false, YOUTUBE, 11_000, d));
        T.eq("still one second", 1, budget.usedSeconds(d));
        T.eq("back within 5 min: no grace, no pause", COUNT, g.tick(true, true, false, YOUTUBE, 9000 + 300_000, d));
        g.tick(true, true, false, NOT_YOUTUBE, 400_000, d);
        T.eq("back after >5 min: grace first", GRACE, g.tick(true, true, false, YOUTUBE, 400_000 + 300_001, d));
        T.eq("back after >5 min pauses", SHOW_PAUSE, g.tick(true, true, false, YOUTUBE, 400_000 + 305_001, d));
        T.eq("shorts leave even mid-pause", LEAVE_SHORTS, g.tick(true, true, false, SHORTS, 800_000, d));
        T.eq("shorts still there after Back", LEAVE_SHORTS, g.tick(true, true, false, SHORTS, 801_000, d));

        // A stale YouTube tab left during the grace: no pause, and the next arrival gets a full grace.
        GuardBrain gLeave = new GuardBrain(new Budget(new BudgetTest.MapStore(), Zone.YOUTUBE));
        T.eq("stale tab: grace", GRACE, gLeave.tick(true, true, false, YOUTUBE, 0, d));
        T.eq("switched away in time", NONE, gLeave.tick(true, true, false, NOT_YOUTUBE, 3000, d));
        T.ok("never paused", !gLeave.pauseShowing());
        T.eq("next arrival: grace again", GRACE, gLeave.tick(true, true, false, YOUTUBE, 60_000, d));
        T.eq("a full 5 s again", 5, gLeave.graceSecondsLeft(60_000));

        // Typing in the address bar is leaving: the pause never lands mid-typing.
        GuardBrain gType = new GuardBrain(new Budget(new BudgetTest.MapStore(), Zone.YOUTUBE));
        gType.tick(true, true, false, YOUTUBE, 0, d);
        T.eq("typing during grace", NONE, gType.tick(true, true, true, YOUTUBE, 2000, d));
        T.eq("typing past the grace: no pause", NONE, gType.tick(true, true, true, YOUTUBE, 30_000, d));
        T.ok("no pause while typing", !gType.pauseShowing());
        T.eq("back on the page without leaving: grace again", GRACE, gType.tick(true, true, false, YOUTUBE, 31_000, d));
        T.eq("shorts leave even mid-grace", LEAVE_SHORTS, gType.tick(true, true, false, SHORTS, 32_000, d));

        // Lock: a fresh brain on a budget already at the limit.
        Budget full = new Budget(new BudgetTest.MapStore(), Zone.YOUTUBE);
        for (int i = 0; i < limitS; i++) full.addSecond(d);
        GuardBrain gFull = new GuardBrain(full);
        T.eq("locked: grace first", GRACE, gFull.tick(true, true, false, YOUTUBE, 0, d));
        T.eq("locked shows lock, not pause", SHOW_LOCK, gFull.tick(true, true, false, YOUTUBE, 5000, d));
        T.eq("locked grace does not count", limitS, full.usedSeconds(d));
        T.eq("shorts beats lock", LEAVE_SHORTS, gFull.tick(true, true, false, SHORTS, 6000, d));
        T.eq("lock lifts next day -> pause", SHOW_PAUSE, gFull.tick(true, true, false, YOUTUBE, 7000, d.plusDays(1)));

        // Crossing the limit: the last second still counts, the next tick locks.
        Budget edge = new Budget(new BudgetTest.MapStore(), Zone.YOUTUBE);
        for (int i = 0; i < limitS - 1; i++) edge.addSecond(d);
        GuardBrain gEdge = new GuardBrain(edge);
        gEdge.tick(true, true, false, YOUTUBE, 0, d);
        gEdge.tick(true, true, false, YOUTUBE, 5000, d);
        gEdge.pauseAnswered(5000);
        T.eq("last second counts", COUNT, gEdge.tick(true, true, false, YOUTUBE, 6000, d));
        T.eq("then locked at once", SHOW_LOCK, gEdge.tick(true, true, false, YOUTUBE, 7000, d));

        // A pass from yesterday does not carry over midnight.
        Budget mid = new Budget(new BudgetTest.MapStore(), Zone.YOUTUBE);
        GuardBrain gMid = new GuardBrain(mid);
        gMid.tick(true, true, false, YOUTUBE, 0, d);
        gMid.tick(true, true, false, YOUTUBE, 5000, d);
        gMid.pauseAnswered(5000);
        T.eq("watching before midnight", COUNT, gMid.tick(true, true, false, YOUTUBE, 6000, d));
        T.eq("new day asks again", SHOW_PAUSE, gMid.tick(true, true, false, YOUTUBE, 7000, d.plusDays(1)));
    }
}
