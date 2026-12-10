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
        MapStore s = new MapStore();
        Budget a = new Budget(s);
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
        a.requestLimit(999, d2);
        T.eq("clamp max 240 pending", 240, a.pendingLimit());
        // history
        int[] h = a.lastDaysMinutes(d2, 7);
        T.eq("history length", 7, h.length);
        T.eq("yesterday 5 min", 5, h[5]);
        T.eq("today 0", 0, h[6]);
    }
}
