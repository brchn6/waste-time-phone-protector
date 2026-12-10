package com.wastetimeprotector;

/** Runs every *Test.run() and exits 1 on any failure. */
public final class RunAll {
    public static void main(String[] args) {
        // Tests are added here as each task lands.
        System.out.println(T.failures == 0 ? "PASS " + T.passes : "FAIL " + T.failures + " (passed " + T.passes + ")");
        System.exit(T.failures == 0 ? 0 : 1);
    }
}
