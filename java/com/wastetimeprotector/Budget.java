package com.wastetimeprotector;

import java.time.LocalDate;

/**
 * Daily budget of one zone. Seconds are stored per calendar day, so midnight
 * resets the count by itself. Lowering the limit applies now; raising it
 * applies from tomorrow, so the lock cannot be escaped mid-day.
 */
public final class Budget {
    public static final int MIN_LIMIT = 1;
    public static final int MAX_LIMIT = 240;

    private final Store store;
    private final Zone zone;
    private final String LIMIT, PENDING, PENDING_FROM;

    public Budget(Store store, Zone zone) {
        this.store = store;
        this.zone = zone;
        LIMIT = zone.keyPrefix + "limit";
        PENDING = zone.keyPrefix + "pending_limit";
        PENDING_FROM = zone.keyPrefix + "pending_from";
    }

    private String usedKey(LocalDate day) { return zone.keyPrefix + "used_" + day; }

    public void addSecond(LocalDate today) {
        store.putInt(usedKey(today), usedSeconds(today) + 1);
    }

    public int usedSeconds(LocalDate today) {
        return store.getInt(usedKey(today), 0);
    }

    public int limitMinutes(LocalDate today) {
        int pending = store.getInt(PENDING, 0);
        String from = store.getString(PENDING_FROM, null);
        if (pending > 0 && from != null && !LocalDate.parse(from).isAfter(today)) {
            store.putInt(LIMIT, pending);
            store.remove(PENDING);
            store.remove(PENDING_FROM);
        }
        return store.getInt(LIMIT, zone.defaultLimitMin);
    }

    public int remainingSeconds(LocalDate today) {
        return Math.max(0, limitMinutes(today) * 60 - usedSeconds(today));
    }

    public boolean isLocked(LocalDate today) {
        return usedSeconds(today) >= limitMinutes(today) * 60;
    }

    public void requestLimit(int minutes, LocalDate today) {
        int m = Math.max(MIN_LIMIT, Math.min(MAX_LIMIT, minutes));
        if (m <= limitMinutes(today)) {
            store.putInt(LIMIT, m);
            store.remove(PENDING);
            store.remove(PENDING_FROM);
        } else {
            store.putInt(PENDING, m);
            store.putString(PENDING_FROM, today.plusDays(1).toString());
        }
    }

    /** Pending higher limit, or null. */
    public Integer pendingLimit() {
        int p = store.getInt(PENDING, 0);
        return p > 0 ? p : null;
    }

    /** Minutes used per day, oldest first, today last. */
    public int[] lastDaysMinutes(LocalDate today, int days) {
        int[] out = new int[days];
        for (int i = 0; i < days; i++) {
            out[i] = usedSeconds(today.minusDays(days - 1 - i)) / 60;
        }
        return out;
    }
}
