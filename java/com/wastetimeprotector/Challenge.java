package com.wastetimeprotector;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * The puzzle that guards raising a zone's daily limit above its default:
 * three problems in a row (multiplication, number sequence, a small coding
 * question). One wrong answer means a fresh set. Zones with puzzle = false
 * (Marketplace) never ask. Pure Java: unit-tested.
 */
public final class Challenge {
    public static final class Problem {
        public final String question;
        public final int answer;

        Problem(String question, int answer) {
            this.question = question;
            this.answer = answer;
        }

        public boolean check(String typed) {
            if (typed == null) return false;
            try {
                return Integer.parseInt(typed.trim()) == answer;
            } catch (NumberFormatException e) {
                return false;
            }
        }
    }

    private Challenge() { }

    /** Limits up to the zone's default are free, so the default is never behind the puzzle. */
    public static boolean needed(Zone zone, int newLimitMinutes) {
        return zone.puzzle && newLimitMinutes > zone.defaultLimitMin;
    }

    public static Problem multiply(int a, int b) {
        return new Problem("What is " + a + " × " + b + "?", a * b);
    }

    /** Terms a·n² + b·n for n = 1..4; the answer is the 5th term. */
    public static Problem sequence(int a, int b) {
        int[] t = new int[5];
        for (int n = 1; n <= 5; n++) t[n - 1] = a * n * n + b * n;
        return new Problem("Next number: " + t[0] + ", " + t[1] + ", " + t[2] + ", " + t[3] + ", ?", t[4]);
    }

    /** Count distinct value pairs (x ≤ y, taken from different positions) with x + y = target. */
    public static Problem pairs(int[] nums, int target) {
        Map<Integer, Integer> count = new HashMap<>();
        for (int v : nums) count.merge(v, 1, Integer::sum);
        int found = 0;
        for (int x : count.keySet()) {
            int y = target - x;
            if (x > y || !count.containsKey(y)) continue;
            if (x == y && count.get(x) < 2) continue;
            found++;
        }
        return new Problem("nums = " + Arrays.toString(nums) + ", target = " + target
                + ". How many distinct value pairs (x ≤ y, from different positions) sum to target?", found);
    }

    public static List<Problem> make(Random r) {
        List<Problem> out = new ArrayList<>();
        out.add(multiply(12 + r.nextInt(88), 12 + r.nextInt(88)));
        out.add(sequence(1 + r.nextInt(4), r.nextInt(7) - 3));
        int[] nums = new int[7];
        for (int i = 0; i < nums.length; i++) nums[i] = 1 + r.nextInt(9);
        out.add(pairs(nums, 6 + r.nextInt(8)));
        return out;
    }
}
