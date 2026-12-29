package com.wastetimeprotector;

/** Runs every *Test.run() and exits 1 on any failure. */
public final class RunAll {
    public static void main(String[] args) {
        UrlRulesTest.run();
        PageTrackerTest.run();
        BudgetTest.run();
        GuardBrainTest.run();
        ChallengeTest.run();
        System.out.println(T.failures == 0 ? "PASS " + T.passes : "FAIL " + T.failures + " (passed " + T.passes + ")");
        System.exit(T.failures == 0 ? 0 : 1);
    }
}
