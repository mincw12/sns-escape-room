package com.single.snsanimal.animaltest;

import com.single.snsanimal.animal.ThemeCode;

import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * 성향 테스트 점수 계산 (설계서 5.3 · 5.4). DB·Spring 없이 값만 받아 계산하는 순수 로직이라 단위 테스트가 쉽다.
 * 점수는 저장하지 않고 필요할 때 다시 계산한다.
 *
 * 문항 종류별 점수
 *   조건 1개: 그렇다 → 해당 방향 +3 / 아니다 → 반대 방향 +3
 *   조건 2개: 그렇다 → 각 조건 해당 방향 +2 / 아니다 → 각 조건 반대 방향 +2
 *   조건 3개: 그렇다 → 각 조건 해당 방향 +3 / 아니다 → 점수 없음
 *
 * 계산 순서
 *   1. 테마별로 + 쪽 점수와 - 쪽 점수를 따로 모은다
 *   2. 모드 보너스: SPEED 의 한쪽 점수에만 곱한다 (FAST: 직진 ×1.5, SLOW: 신중 ×1.25)
 *      합친 뒤 곱하면 안 된다 — 합계가 음수일 때 곱하면 반대 방향이 더 강해진다
 *   3. 테마 점수 = (+ 쪽) − (- 쪽)
 *   4. 동물 점수 = Σ (동물의 테마 방향 side × 테마 점수)
 *   5. 동물 점수 내림차순. 동점이면 현재 인원이 적은 동물, 그래도 같으면 id 가 작은 동물
 */
public final class TestScorer {

    private TestScorer() {
    }

    /** 문항의 조건 하나: 테마와 "그렇다" 일 때 점수가 가는 방향(+1/-1) */
    public record Condition(ThemeCode theme, int direction) {
    }

    /** 문항 하나에 대한 답 */
    public record Answer(List<Condition> conditions, boolean agree) {
    }

    /** 동물 하나: 테마별 방향(+1/-1)과 현재 메인 동물 인원 */
    public record AnimalProfile(long animalId, Map<ThemeCode, Integer> sides, long population) {
    }

    /** 순위가 매겨진 동물 (점수는 응답에 내보내지 않는다) */
    public record RankedAnimal(long animalId, double score) {
    }

    /** 1~3번: 테마별 최종 점수 */
    static Map<ThemeCode, Double> themeScores(List<Answer> answers, TestMode mode) {
        Map<ThemeCode, Double> positive = zeroMap();
        Map<ThemeCode, Double> negative = zeroMap();

        for (Answer answer : answers) {
            int conditionCount = answer.conditions().size();
            int points = pointsFor(conditionCount, answer.agree());
            if (points == 0) {
                continue;
            }
            for (Condition condition : answer.conditions()) {
                // 그렇다면 문항 방향 그대로, 아니다면 반대 방향
                int side = answer.agree() ? condition.direction() : -condition.direction();
                Map<ThemeCode, Double> bucket = side > 0 ? positive : negative;
                bucket.merge(condition.theme(), (double) points, Double::sum);
            }
        }

        // 2. 모드 보너스는 합치기 전에 SPEED 의 한쪽에만
        positive.computeIfPresent(ThemeCode.SPEED, (k, v) -> v * mode.getSpeedPositiveMultiplier());
        negative.computeIfPresent(ThemeCode.SPEED, (k, v) -> v * mode.getSpeedNegativeMultiplier());

        Map<ThemeCode, Double> scores = new EnumMap<>(ThemeCode.class);
        for (ThemeCode theme : ThemeCode.values()) {
            scores.put(theme, positive.get(theme) - negative.get(theme));
        }
        return scores;
    }

    /** 4~5번: 동물 순위 (1등부터) */
    public static List<RankedAnimal> rank(List<Answer> answers, TestMode mode, List<AnimalProfile> animals) {
        Map<ThemeCode, Double> themeScores = themeScores(answers, mode);

        record Scored(AnimalProfile animal, double score) {
        }

        return animals.stream()
                .map(animal -> new Scored(animal, animalScore(animal, themeScores)))
                .sorted(Comparator.<Scored>comparingDouble(Scored::score).reversed()
                        .thenComparingLong(s -> s.animal().population())
                        .thenComparingLong(s -> s.animal().animalId()))
                .map(s -> new RankedAnimal(s.animal().animalId(), s.score()))
                .toList();
    }

    private static double animalScore(AnimalProfile animal, Map<ThemeCode, Double> themeScores) {
        double score = 0;
        for (Map.Entry<ThemeCode, Integer> side : animal.sides().entrySet()) {
            score += side.getValue() * themeScores.get(side.getKey());
        }
        return score;
    }

    private static int pointsFor(int conditionCount, boolean agree) {
        return switch (conditionCount) {
            case 1 -> 3;
            case 2 -> 2;
            case 3 -> agree ? 3 : 0;
            default -> throw new IllegalArgumentException("문항 조건은 1~3개: " + conditionCount);
        };
    }

    private static Map<ThemeCode, Double> zeroMap() {
        Map<ThemeCode, Double> map = new EnumMap<>(ThemeCode.class);
        for (ThemeCode theme : ThemeCode.values()) {
            map.put(theme, 0.0);
        }
        return map;
    }
}
