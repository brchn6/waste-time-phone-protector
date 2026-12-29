package com.wastetimeprotector;

import java.util.EnumMap;

/** One Budget per zone, all over the same store. Pure Java. */
public final class Budgets {
    private final EnumMap<Zone, Budget> byZone = new EnumMap<>(Zone.class);

    public Budgets(Store store) {
        for (Zone z : Zone.values()) byZone.put(z, new Budget(store, z));
    }

    public Budget get(Zone zone) { return byZone.get(zone); }
}
