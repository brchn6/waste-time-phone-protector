package com.wastetimeprotector;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

final class BudgetTest {
    static final class MapStore implements Store {
        final Map<String, Object> m = new HashMap<>();
        public int getInt(String k, int def) { Object v = m.get(k); return v == null ? def : (Integer) v; }
        public void putInt(String k, int v) { m.put(k, v); }
        public String getString(String k, String def) { Object v = m.get(k); return v == null ? def : (String) v; }
        public void putString(String k, String v) { if (v == null) m.remove(k); else m.put(k, v); }
        public void remove(String k) { m.remove(k); }
    }

    static void run() {
        LocalDate d1 = LocalDate.of(2026, 12, 10), d2 = d1.plusDays(1);
        Budget b = new Budget(new MapStore(), Zone.YOUTUBE);
        T.eq("default limit", 25, b.limitMinutes(d1));
        for (int i = 0; i < 1499; i++) b.addSecond(d1);
        T.ok("not locked at 1499s", !b.isLocked(d1));
        T.eq("remaining 1s", 1, b.remainingSeconds(d1));
        b.addSecond(d1);
        T.ok("locked at 1500s", b.isLocked(d1));
        T.eq("remaining 0", 0, b.remainingSeconds(d1));
        // midnight
        T.ok("unlocked next day", !b.isLocked(d2));
        T.eq("used resets", 0, b.usedSeconds(d2));
        // persistence across restart
        MapStore s = new MapStore();
        Budget a = new Budget(s, Zone.YOUTUBE);
        for (int i = 0; i < 300; i++) a.addSecond(d1);
        T.eq("survives restart", 300, new Budget(s, Zone.YOUTUBE).usedSeconds(d1));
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
        a.requestLimit(999, d2);
        T.eq("clamp max 240 pending", 240, a.pendingLimit());
        // history
        int[] h = a.lastDaysMinutes(d2, 7);
        T.eq("history length", 7, h.length);
        T.eq("yesterday 5 min", 5, h[5]);
        T.eq("today 0", 0, h[6]);

        // Zones: each has its own clock and limit in the same store.
        MapStore z = new MapStore();
        Budgets all = new Budgets(z);
        Budget yt = all.get(Zone.YOUTUBE), fb = all.get(Zone.FACEBOOK), market = all.get(Zone.MARKETPLACE);
        T.eq("facebook default limit", 25, fb.limitMinutes(d1));
        T.eq("marketplace default limit", 60, market.limitMinutes(d1));
        for (int i = 0; i < 90; i++) yt.addSecond(d1);
        for (int i = 0; i < 30; i++) fb.addSecond(d1);
        T.eq("youtube clock", 90, yt.usedSeconds(d1));
        T.eq("facebook clock is its own", 30, fb.usedSeconds(d1));
        T.eq("marketplace clock is its own", 0, market.usedSeconds(d1));
        fb.requestLimit(5, d1);
        T.eq("facebook limit lowered", 5, fb.limitMinutes(d1));
        T.eq("youtube limit untouched", 25, yt.limitMinutes(d1));
        for (int i = 0; i < 3600; i++) market.addSecond(d1);
        T.ok("marketplace locked at 60 min", market.isLocked(d1));
        T.ok("youtube not locked by marketplace", !yt.isLocked(d1));
        market.requestLimit(120, d1);
        T.eq("marketplace raise pending", 120, market.pendingLimit());
        T.eq("youtube has no pending", null, yt.pendingLimit());
        T.ok("marketplace raise does not open today's lock", market.isLocked(d1));
        T.eq("marketplace raise applies tomorrow", 120, market.limitMinutes(d2));
        // v0.1 stored YouTube under unprefixed keys: they must keep working.
        T.eq("youtube keeps the v0.1 used key", 90, z.getInt("used_" + d1, -1));
        MapStore old = new MapStore();
        old.putInt("limit", 15);
        old.putInt("used_" + d1, 600);
        Budget upgraded = new Budgets(old).get(Zone.YOUTUBE);
        T.eq("v0.1 limit read after update", 15, upgraded.limitMinutes(d1));
        T.eq("v0.1 minutes read after update", 600, upgraded.usedSeconds(d1));
        T.eq("facebook starts clean after update", 0, new Budgets(old).get(Zone.FACEBOOK).usedSeconds(d1));
    }
}
