package com.wastetimeprotector;

import static com.wastetimeprotector.GuardBrain.Action.*;
import static com.wastetimeprotector.UrlRules.Kind.*;

import java.time.LocalDate;

final class GuardBrainTest {
    static void run() {
        LocalDate d = LocalDate.of(2026, 12, 10);
        int limitS = Budget.DEFAULT_LIMIT_MIN * 60;
        Budget budget = new Budget(new BudgetTest.MapStore());
        GuardBrain g = new GuardBrain(budget);

        T.eq("off youtube", NONE, g.tick(true, true, NOT_YOUTUBE, 0, d));
        T.eq("first visit pauses", SHOW_PAUSE, g.tick(true, true, YOUTUBE, 1000, d));
        T.ok("pause showing", g.pauseShowing());
        T.eq("pause does not count", 0, budget.usedSeconds(d));
        g.pauseAnswered(2000);
        T.ok("pause gone", !g.pauseShowing());
        T.eq("counts after pause", COUNT, g.tick(true, true, YOUTUBE, 3000, d));
        T.eq("one second counted", 1, budget.usedSeconds(d));
        T.eq("screen off no count", NONE, g.tick(false, true, YOUTUBE, 4000, d));
        T.eq("brave background no count", NONE, g.tick(true, false, YOUTUBE, 5000, d));
        T.eq("still one second", 1, budget.usedSeconds(d));
        T.eq("back within 5 min no pause", COUNT, g.tick(true, true, YOUTUBE, 4000 + 300_000, d));
        g.tick(true, true, NOT_YOUTUBE, 400_000, d);
        T.eq("back after >5 min pauses", SHOW_PAUSE, g.tick(true, true, YOUTUBE, 400_000 + 300_001, d));
        T.eq("shorts leave even mid-pause", LEAVE_SHORTS, g.tick(true, true, SHORTS, 800_000, d));
        T.eq("shorts still there after Back", LEAVE_SHORTS, g.tick(true, true, SHORTS, 801_000, d));

        // Lock: a fresh brain on a budget already at the limit.
        Budget full = new Budget(new BudgetTest.MapStore());
        for (int i = 0; i < limitS; i++) full.addSecond(d);
        GuardBrain gFull = new GuardBrain(full);
        T.eq("locked shows lock, not pause", SHOW_LOCK, gFull.tick(true, true, YOUTUBE, 0, d));
        T.eq("shorts beats lock", LEAVE_SHORTS, gFull.tick(true, true, SHORTS, 1000, d));
        T.eq("lock lifts next day -> pause", SHOW_PAUSE, gFull.tick(true, true, YOUTUBE, 2000, d.plusDays(1)));

        // Crossing the limit: the last second still counts, the next tick locks.
        Budget edge = new Budget(new BudgetTest.MapStore());
        for (int i = 0; i < limitS - 1; i++) edge.addSecond(d);
        GuardBrain gEdge = new GuardBrain(edge);
        gEdge.tick(true, true, YOUTUBE, 0, d);
        gEdge.pauseAnswered(0);
        T.eq("last second counts", COUNT, gEdge.tick(true, true, YOUTUBE, 1000, d));
        T.eq("then locked", SHOW_LOCK, gEdge.tick(true, true, YOUTUBE, 2000, d));

        // A pass from yesterday does not carry over midnight.
        Budget mid = new Budget(new BudgetTest.MapStore());
        GuardBrain gMid = new GuardBrain(mid);
        gMid.tick(true, true, YOUTUBE, 0, d);
        gMid.pauseAnswered(0);
        T.eq("watching before midnight", COUNT, gMid.tick(true, true, YOUTUBE, 1000, d));
        T.eq("new day asks again", SHOW_PAUSE, gMid.tick(true, true, YOUTUBE, 2000, d.plusDays(1)));
    }
}
