package com.wastetimeprotector;

/**
 * Where Bar is when he only wants to fill dead time. Offered on the pause
 * screen without the wait, but it opens a short session: when the minutes are
 * over the pause comes back. Pure Java.
 */
public enum Situation {
    BATHROOM("\uD83D\uDCA9", "Bathroom", 10),
    EATING("\uD83C\uDF7D\uFE0F", "Eating", 20),
    TRANSIT("\uD83D\uDE8C", "Train / bus", 30);

    public final String emoji;
    public final String label;
    /** Length of the session, by the wall clock. */
    public final int minutes;

    Situation(String emoji, String label, int minutes) {
        this.emoji = emoji;
        this.label = label;
        this.minutes = minutes;
    }
}
