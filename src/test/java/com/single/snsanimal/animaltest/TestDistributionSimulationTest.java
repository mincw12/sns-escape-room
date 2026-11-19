package com.single.snsanimal.animaltest;

import com.single.snsanimal.animal.ThemeCode;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 동물 분포 시뮬레이션 (설계서 5.6).
 * 실제 문항 풀(V2 시드 SQL)을 그대로 읽어서, "그렇다/아니다" 를 무작위로 고르는 응답을 2만 번 돌린 뒤
 * 1등 동물 분포를 본다. 무작위 응답은 가장 쏠리기 쉬운 경우라서, 이 분포가 괜찮으면 실제 사용자는 더 고르게 나온다.
 *
 * 시드 문항이나 점수 규칙을 바꿨을 때 이 테스트가 깨지면 동물 쏠림이 생긴 것이다.
 * (DB 없이 도는 단위 테스트. 동점은 모두 인원 0 이라 id 순으로 정해진다)
 */
class TestDistributionSimulationTest {

    private static final int RUNS = 20_000;
    private static final Map<Integer, ThemeCode> THEME_BY_ID = Map.of(1, ThemeCode.SPEED, 2, ThemeCode.ENERGY, 3, ThemeCode.JUDGE);
    private static final Pattern ROW = Pattern.compile("\\((\\d+), (\\d+), (-?\\d+)\\)");

    /** 조건 개수(1~3) → 그 개수의 문항들(각 문항의 조건 목록) */
    private static Map<Integer, List<List<TestScorer.Condition>>> questionsByConditionCount;
    private static List<TestScorer.AnimalProfile> animals;

    @BeforeAll
    static void loadSeed() throws IOException {
        String sql;
        try (InputStream in = TestDistributionSimulationTest.class.getResourceAsStream("/db/migration/V2__seed_master_data.sql")) {
            sql = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }

        Map<Long, List<TestScorer.Condition>> conditionsByQuestion = new LinkedHashMap<>();
        Map<Long, Map<ThemeCode, Integer>> sidesByAnimal = new TreeMap<>();
        String section = "";
        for (String line : sql.split("\\R")) {
            if (line.startsWith("INSERT INTO")) {
                section = line.substring("INSERT INTO ".length()).split(" ")[0];
                continue;
            }
            Matcher m = ROW.matcher(line);
            if (!m.find()) {
                continue;
            }
            long id = Long.parseLong(m.group(1));
            ThemeCode theme = THEME_BY_ID.get(Integer.parseInt(m.group(2)));
            int value = Integer.parseInt(m.group(3));
            switch (section) {
                case "test_question_theme" -> conditionsByQuestion
                        .computeIfAbsent(id, k -> new ArrayList<>()).add(new TestScorer.Condition(theme, value));
                case "animal_theme" -> sidesByAnimal
                        .computeIfAbsent(id, k -> new EnumMap<>(ThemeCode.class)).put(theme, value);
                default -> {
                }
            }
        }

        questionsByConditionCount = new HashMap<>();
        conditionsByQuestion.values().forEach(conditions ->
                questionsByConditionCount.computeIfAbsent(conditions.size(), k -> new ArrayList<>()).add(conditions));
        animals = sidesByAnimal.entrySet().stream()
                .map(e -> new TestScorer.AnimalProfile(e.getKey(), e.getValue(), 0))
                .toList();
    }

    /** 모드별로 RUNS 번 무작위 응답 → 1등 동물 비율 (animalId → 0.0~1.0) */
    private static Map<Long, Double> simulate(TestMode mode, long seed) {
        Random random = new Random(seed);
        Map<Long, Integer> wins = new TreeMap<>();
        for (int run = 0; run < RUNS; run++) {
            List<TestScorer.Answer> answers = new ArrayList<>();
            for (int count = 1; count <= 3; count++) {
                List<List<TestScorer.Condition>> pool = new ArrayList<>(questionsByConditionCount.get(count));
                for (int i = 0; i < mode.countFor(count); i++) {
                    // 중복 없이 뽑기 (서비스의 ORDER BY RAND() LIMIT n 과 같은 효과)
                    List<TestScorer.Condition> question = pool.remove(random.nextInt(pool.size()));
                    answers.add(new TestScorer.Answer(question, random.nextBoolean()));
                }
            }
            long first = TestScorer.rank(answers, mode, animals).get(0).animalId();
            wins.merge(first, 1, Integer::sum);
        }
        Map<Long, Double> share = new TreeMap<>();
        animals.forEach(a -> share.put(a.animalId(), wins.getOrDefault(a.animalId(), 0) / (double) RUNS));
        System.out.printf("[%s] %s%n", mode, share);
        return share;
    }

    @Test
    void 시드_문항_풀이_설계서_수치와_같다() {
        assertThat(questionsByConditionCount.get(1)).hasSize(96);
        assertThat(questionsByConditionCount.get(2)).hasSize(252);
        assertThat(questionsByConditionCount.get(3)).hasSize(152);
        assertThat(animals).hasSize(8);
    }

    @Test
    void NORMAL_은_8마리가_고르게_나온다() {
        Map<Long, Double> share = simulate(TestMode.NORMAL, 1L);
        // 기대값 12.5%. 무작위 응답 기준으로 모든 동물이 10~15% 안
        assertThat(share.values()).allSatisfy(s -> assertThat(s).isBetween(0.10, 0.15));
    }

    @Test
    void FAST_는_직진_동물이_신중_동물보다_많이_나온다() {
        Map<Long, Double> share = simulate(TestMode.FAST, 2L);
        double minFast = minOf(share, 1, 4);   // 호랑이·개·여우·돌고래
        double maxSlow = maxOf(share, 5, 8);   // 고양이·토끼·거북이·펭귄
        assertThat(minFast).isGreaterThan(maxSlow);
    }

    @Test
    void SLOW_는_신중_동물이_직진_동물보다_많이_나온다() {
        Map<Long, Double> share = simulate(TestMode.SLOW, 3L);
        assertThat(minOf(share, 5, 8)).isGreaterThan(maxOf(share, 1, 4));
    }

    private static double minOf(Map<Long, Double> share, long from, long to) {
        return share.entrySet().stream().filter(e -> e.getKey() >= from && e.getKey() <= to)
                .mapToDouble(Map.Entry::getValue).min().orElseThrow();
    }

    private static double maxOf(Map<Long, Double> share, long from, long to) {
        return share.entrySet().stream().filter(e -> e.getKey() >= from && e.getKey() <= to)
                .mapToDouble(Map.Entry::getValue).max().orElseThrow();
    }
}
