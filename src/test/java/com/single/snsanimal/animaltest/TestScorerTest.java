package com.single.snsanimal.animaltest;

import com.single.snsanimal.animal.ThemeCode;
import com.single.snsanimal.animaltest.TestScorer.AnimalProfile;
import com.single.snsanimal.animaltest.TestScorer.Answer;
import com.single.snsanimal.animaltest.TestScorer.Condition;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static com.single.snsanimal.animal.ThemeCode.ENERGY;
import static com.single.snsanimal.animal.ThemeCode.JUDGE;
import static com.single.snsanimal.animal.ThemeCode.SPEED;
import static org.assertj.core.api.Assertions.assertThat;

class TestScorerTest {

    /** V2 시드와 같은 동물 8마리 (SPEED +직진/-신중, ENERGY +함께/-혼자, JUDGE +마음/-머리) */
    private static List<AnimalProfile> animals(long... populations) {
        long[] pop = populations.length == 8 ? populations : new long[8];
        return List.of(
                new AnimalProfile(1, Map.of(SPEED, 1, ENERGY, -1, JUDGE, 1), pop[0]),   // 호랑이
                new AnimalProfile(2, Map.of(SPEED, 1, ENERGY, 1, JUDGE, 1), pop[1]),    // 개
                new AnimalProfile(3, Map.of(SPEED, 1, ENERGY, -1, JUDGE, -1), pop[2]),  // 여우
                new AnimalProfile(4, Map.of(SPEED, 1, ENERGY, 1, JUDGE, -1), pop[3]),   // 돌고래
                new AnimalProfile(5, Map.of(SPEED, -1, ENERGY, -1, JUDGE, 1), pop[4]),  // 고양이
                new AnimalProfile(6, Map.of(SPEED, -1, ENERGY, 1, JUDGE, 1), pop[5]),   // 토끼
                new AnimalProfile(7, Map.of(SPEED, -1, ENERGY, -1, JUDGE, -1), pop[6]), // 거북이
                new AnimalProfile(8, Map.of(SPEED, -1, ENERGY, 1, JUDGE, -1), pop[7])   // 펭귄
        );
    }

    private static Answer answer(boolean agree, Condition... conditions) {
        return new Answer(List.of(conditions), agree);
    }

    private static Condition c(ThemeCode theme, int direction) {
        return new Condition(theme, direction);
    }

    private static Map<ThemeCode, Double> scores(TestMode mode, Answer... answers) {
        return TestScorer.themeScores(List.of(answers), mode);
    }

    @Test
    void 조건_1개_문항은_그렇다면_해당_방향_3점_아니다면_반대_방향_3점() {
        assertThat(scores(TestMode.NORMAL, answer(true, c(SPEED, 1))).get(SPEED)).isEqualTo(3.0);
        assertThat(scores(TestMode.NORMAL, answer(false, c(SPEED, 1))).get(SPEED)).isEqualTo(-3.0);
    }

    @Test
    void 조건_2개_문항은_조건마다_2점이고_아니다면_각각_반대_방향() {
        Map<ThemeCode, Double> agree = scores(TestMode.NORMAL, answer(true, c(SPEED, 1), c(ENERGY, -1)));
        assertThat(agree.get(SPEED)).isEqualTo(2.0);
        assertThat(agree.get(ENERGY)).isEqualTo(-2.0);

        Map<ThemeCode, Double> disagree = scores(TestMode.NORMAL, answer(false, c(SPEED, 1), c(ENERGY, -1)));
        assertThat(disagree.get(SPEED)).isEqualTo(-2.0);
        assertThat(disagree.get(ENERGY)).isEqualTo(2.0);
    }

    @Test
    void 조건_3개_문항은_그렇다만_조건마다_3점이고_아니다는_0점() {
        Answer agree = answer(true, c(SPEED, 1), c(ENERGY, 1), c(JUDGE, -1));
        assertThat(scores(TestMode.NORMAL, agree)).containsEntry(SPEED, 3.0).containsEntry(ENERGY, 3.0).containsEntry(JUDGE, -3.0);

        Answer disagree = answer(false, c(SPEED, 1), c(ENERGY, 1), c(JUDGE, -1));
        assertThat(scores(TestMode.NORMAL, disagree)).containsEntry(SPEED, 0.0).containsEntry(ENERGY, 0.0).containsEntry(JUDGE, 0.0);
    }

    @Test
    void 모드_보너스는_합치기_전에_SPEED_한쪽에만_곱한다() {
        // 직진 3점, 신중 6점 → 보너스 없으면 -3
        Answer[] answers = {answer(true, c(SPEED, 1)), answer(false, c(SPEED, 1)), answer(false, c(SPEED, 1))};

        assertThat(scores(TestMode.NORMAL, answers).get(SPEED)).isEqualTo(-3.0);
        // FAST: 직진 3 × 1.5 − 신중 6 = -1.5  (합친 뒤 곱하면 -3 × 1.5 = -4.5 로 오히려 신중이 강해짐)
        assertThat(scores(TestMode.FAST, answers).get(SPEED)).isEqualTo(-1.5);
        // SLOW: 직진 3 − 신중 6 × 1.25 = -4.5
        assertThat(scores(TestMode.SLOW, answers).get(SPEED)).isEqualTo(-4.5);
    }

    @Test
    void 모드_보너스는_SPEED_외_테마에는_영향이_없다() {
        assertThat(scores(TestMode.FAST, answer(true, c(ENERGY, 1))).get(ENERGY)).isEqualTo(3.0);
        assertThat(scores(TestMode.SLOW, answer(false, c(JUDGE, 1))).get(JUDGE)).isEqualTo(-3.0);
    }

    @Test
    void 직진_혼자_마음으로_답하면_호랑이가_1등() {
        List<Answer> answers = List.of(
                answer(true, c(SPEED, 1)),
                answer(true, c(ENERGY, -1)),
                answer(true, c(JUDGE, 1)));

        List<TestScorer.RankedAnimal> ranked = TestScorer.rank(answers, TestMode.NORMAL, animals());

        assertThat(ranked.get(0).animalId()).isEqualTo(1L); // 호랑이: 3 + 3 + 3 = 9
        assertThat(ranked.get(0).score()).isEqualTo(9.0);
        assertThat(ranked.get(7).animalId()).isEqualTo(8L); // 펭귄: 정반대 -9
    }

    @Test
    void 동점이면_현재_인원이_적은_동물이_먼저() {
        // SPEED 직진만 3점 → 직진 4마리(1~4)가 모두 3점으로 동점
        List<Answer> answers = List.of(answer(true, c(SPEED, 1)));

        List<TestScorer.RankedAnimal> ranked = TestScorer.rank(answers, TestMode.NORMAL,
                animals(50, 40, 10, 30, 0, 0, 0, 0));

        assertThat(ranked.subList(0, 4)).extracting(TestScorer.RankedAnimal::animalId)
                .containsExactly(3L, 4L, 2L, 1L); // 인원 10 < 30 < 40 < 50
    }

    @Test
    void 점수도_인원도_같으면_id가_작은_동물이_먼저() {
        List<Answer> answers = List.of(answer(true, c(SPEED, 1)));

        List<TestScorer.RankedAnimal> ranked = TestScorer.rank(answers, TestMode.NORMAL, animals());

        assertThat(ranked.subList(0, 2)).extracting(TestScorer.RankedAnimal::animalId).containsExactly(1L, 2L);
    }
}
