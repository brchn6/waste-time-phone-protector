package com.wastetimeprotector;

import java.util.Objects;

/** Tiny assert harness: no JUnit needed. */
final class T {
    static int passes = 0, failures = 0;

    static void eq(String name, Object expected, Object actual) {
        if (Objects.equals(expected, actual)) { passes++; }
        else { failures++; System.out.println("FAIL " + name + ": expected " + expected + " got " + actual); }
    }

    static void ok(String name, boolean cond) { eq(name, true, cond); }
}
