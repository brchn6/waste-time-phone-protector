package com.wastetimeprotector;

import java.util.List;
import java.util.Random;

final class ChallengeTest {
    static void run() {
        Challenge.Problem m = Challenge.multiply(47, 38);
        T.eq("multiply answer", 1786, m.answer);
        T.ok("multiply question shows numbers", m.question.contains("47") && m.question.contains("38"));

        Challenge.Problem s = Challenge.sequence(1, 1); // n^2 + n: 2, 6, 12, 20 -> 30
        T.ok("sequence shows first terms", s.question.contains("2, 6, 12, 20"));
        T.eq("sequence next term", 30, s.answer);
        T.eq("sequence other coefficients", 2 * 25 + 3 * 5, Challenge.sequence(2, 3).answer);

        T.eq("pairs example", 1, Challenge.pairs(new int[] {3, 1, 4, 1, 5}, 6).answer);
        T.eq("pairs duplicates count once", 2, Challenge.pairs(new int[] {1, 5, 5, 1, 2, 4}, 6).answer);
        T.eq("pairs same value needs two copies", 1, Challenge.pairs(new int[] {3, 3, 7}, 6).answer);
        T.eq("pairs none", 0, Challenge.pairs(new int[] {1, 2}, 9).answer);

        List<Challenge.Problem> set = Challenge.make(new Random(42));
        T.eq("three problems", 3, set.size());
        T.ok("answers checked as numbers", set.get(0).check(" " + set.get(0).answer + " "));
        T.ok("wrong answer rejected", !set.get(0).check(String.valueOf(set.get(0).answer + 1)));
        T.ok("garbage rejected", !set.get(0).check("abc"));

        T.ok("the default limit is free", !Challenge.needed(Budget.DEFAULT_LIMIT_MIN));
        T.ok("25 is free", !Challenge.needed(25));
        T.ok("30 needs challenge", Challenge.needed(30));
    }
}
