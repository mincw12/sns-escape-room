package com.single.snsanimal.puzzle;

import com.single.snsanimal.puzzle.dto.PuzzleContent;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** 퍼즐 테마 판정 규칙 (가짜 예시 퍼즐, PuzzleFixtures) */
class PuzzleRulesTest {

    private final PuzzleContent content = PuzzleFixtures.content();

    private static List<String> split(String s) {
        return Arrays.stream(s.split("")).toList();
    }

    @Test
    void 스도쿠는_81칸이_정답과_똑같아야_통과() {
        List<String> answer = split(PuzzleFixtures.sudokuSolution());
        assertThat(PuzzleRules.sudoku(content, answer)).isTrue();

        List<String> wrong = new ArrayList<>(answer);
        wrong.set(80, wrong.get(79));
        assertThat(PuzzleRules.sudoku(content, wrong)).isFalse();

        List<String> blank = new ArrayList<>(answer);
        blank.set(0, "");
        assertThat(PuzzleRules.sudoku(content, blank)).isFalse();         // 빈칸이 남음
        assertThat(PuzzleRules.sudoku(content, answer.subList(0, 80))).isFalse(); // 칸 수
        assertThat(PuzzleRules.sudoku(content, null)).isFalse();
    }

    @Test
    void 문양_합은_작은_값부터_순서대로_내야_통과하고_0_문양은_없다() {
        assertThat(PuzzleRules.order(content, split("ABCDEFGHI"))).isTrue();
        assertThat(PuzzleRules.order(content, split("BACDEFGHI"))).isFalse();
        assertThat(PuzzleRules.order(content, split("ABCDEFGH"))).isFalse();
        assertThat(PuzzleRules.orderKeys(content)).doesNotContain("Z").hasSize(9);
    }

    @Test
    void 로직은_칠한_칸만_정답과_똑같아야_통과() {
        List<List<Boolean>> right = List.of(List.of(true, false, true), List.of(false, true, false), List.of(true, false, true));
        List<List<Boolean>> wrong = List.of(List.of(true, false, true), List.of(false, false, false), List.of(true, false, true));

        assertThat(PuzzleRules.nonogram(content, right)).isTrue();
        assertThat(PuzzleRules.nonogram(content, wrong)).isFalse();
        assertThat(PuzzleRules.nonogram(content, List.of(List.of(true, false)))).isFalse(); // 크기
    }

    @Test
    void 수식은_한_칸에_숫자나_기호_하나이고_빼기_곱하기_나누기_표기를_맞춘다() {
        assertThat(PuzzleRules.cells("11+22=40-7=33")).hasSize(13).contains("−");
        assertThat(PuzzleRules.cells("2*3 = 6")).containsExactly("2", "×", "3", "=", "6");
        assertThat(PuzzleRules.cells("8/2=4")).contains("÷");
    }

    @Test
    void 화면이_보낸_문양_키는_값으로_기호는_그대로_모르는_건_null() {
        Map<String, Integer> values = content.getValues();

        assertThat(PuzzleRules.toCells(values, List.of("A", "+", "A", "=", "B"))).containsExactly("1", "+", "1", "=", "2");
        assertThat(PuzzleRules.toCells(values, List.of("Z", "-", "I"))).containsExactly("0", "−", "9");
        assertThat(PuzzleRules.toCells(values, List.of("1", "+", "1"))).isNull(); // 숫자를 직접 보낼 수 없다
        assertThat(PuzzleRules.toCells(values, List.of("A", "%"))).isNull();
    }

    @Test
    void 신호는_초록_먼저_남은_개수만큼_왼쪽부터_노랑() {
        // 문서 예: 정답 1+1=2, 추측 1×1×1 → 초록 회색 초록 회색 회색
        assertThat(PuzzleRules.judge(split("1+1=2"), split("1×1×1"))).containsExactly("G", "X", "G", "X", "X");
        // 2 는 정답에 하나뿐 → 왼쪽 하나만 노랑
        assertThat(PuzzleRules.judge(split("1+1=2"), split("22=11"))).containsExactly("Y", "X", "Y", "Y", "Y");
        assertThat(PuzzleRules.judge(split("1+1=2"), split("1+1=2"))).containsOnly("G");
    }

    @Test
    void 영_문양은_값이_0인_키() {
        assertThat(PuzzleRules.zeroKey(content)).isEqualTo("Z");
    }
}
