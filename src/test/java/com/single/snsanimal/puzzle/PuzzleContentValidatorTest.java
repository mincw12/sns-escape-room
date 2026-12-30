package com.single.snsanimal.puzzle;

import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.puzzle.dto.EquationContent;
import com.single.snsanimal.puzzle.dto.NonogramContent;
import com.single.snsanimal.puzzle.dto.PuzzleContent;
import com.single.snsanimal.puzzle.dto.PuzzleGlyph;
import com.single.snsanimal.puzzle.dto.SudokuContent;
import com.single.snsanimal.puzzle.dto.SumsContent;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 퍼즐 내용 검사 (가짜 예시 퍼즐을 한 곳씩 망가뜨린다) */
class PuzzleContentValidatorTest {

    private final PuzzleContent ok = PuzzleFixtures.content();

    private static void assertInvalid(PuzzleContent content, String messagePart) {
        assertThatThrownBy(() -> PuzzleContentValidator.validate(content))
                .isInstanceOf(BusinessException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.INVALID_PUZZLE)
                .hasMessageContaining(messagePart);
    }

    @Test
    void 가짜_예시는_통과한다() {
        assertThatCode(() -> PuzzleContentValidator.validate(ok)).doesNotThrowAnyException();
    }

    @Test
    void 문양은_키_한_글자_값_0에서_9_한_번씩_SVG_는_허용한_도형만() {
        List<PuzzleGlyph> scripted = new ArrayList<>(ok.getGlyphs());
        scripted.set(0, new PuzzleGlyph("A", "<path d=\"M1 1L2 2\"/><script>alert(1)</script>"));
        assertInvalid(ok.copy(ok.getTitle(), scripted, ok.getValues(), ok.getSudoku(), ok.getSums(), ok.getNonogram(), ok.getEquation(), ok.getSpoilerWords()), "SVG");

        List<PuzzleGlyph> onclick = new ArrayList<>(ok.getGlyphs());
        onclick.set(0, new PuzzleGlyph("A", "<path d=\"M1 1\" onclick=\"x()\"/>"));
        assertInvalid(ok.copy(ok.getTitle(), onclick, ok.getValues(), ok.getSudoku(), ok.getSums(), ok.getNonogram(), ok.getEquation(), ok.getSpoilerWords()), "SVG");

        Map<String, Integer> twice = new LinkedHashMap<>(ok.getValues());
        twice.put("B", 1);
        assertInvalid(ok.copy(ok.getTitle(), ok.getGlyphs(), twice, ok.getSudoku(), ok.getSums(), ok.getNonogram(), ok.getEquation(), ok.getSpoilerWords()), "0~9");
    }

    @Test
    void 스도쿠는_규칙을_지키고_문제가_정답과_같아야() {
        String sol = PuzzleFixtures.sudokuSolution();
        String broken = "B" + sol.substring(1); // 첫 줄에 B 가 두 번 (첫 칸은 문제에서 빈칸이라 정답만 틀림)
        assertInvalid(withSudoku(new SudokuContent(PuzzleFixtures.sudokuPuzzle(), broken)), "스도쿠 규칙");
        String wrongGiven = PuzzleFixtures.sudokuPuzzle().substring(0, 1) + (sol.charAt(1) == 'A' ? 'B' : 'A') + PuzzleFixtures.sudokuPuzzle().substring(2);
        assertInvalid(withSudoku(new SudokuContent(wrongGiven, sol)), "2번째 칸이 정답과 다릅니다");
        assertInvalid(withSudoku(new SudokuContent(sol.substring(1), sol)), "81칸");
    }

    private PuzzleContent withSudoku(SudokuContent s) {
        return ok.copy(ok.getTitle(), ok.getGlyphs(), ok.getValues(), s, ok.getSums(), ok.getNonogram(), ok.getEquation(), ok.getSpoilerWords());
    }

    @Test
    void 합은_문양이_한_번씩이고_줄_열_합이_맞아야() {
        assertInvalid(ok.copy(ok.getTitle(), ok.getGlyphs(), ok.getValues(), ok.getSudoku(),
                new SumsContent(List.of("ABC", "DEF", "GHI"), List.of("F", "AE", "BE"), List.of("AB", "AE", "AH")),
                ok.getNonogram(), ok.getEquation(), ok.getSpoilerWords()), "rowSums 3번째");
        assertInvalid(ok.copy(ok.getTitle(), ok.getGlyphs(), ok.getValues(), ok.getSudoku(),
                new SumsContent(List.of("ABC", "DEF", "GHA"), List.of("F", "AE", "BD"), List.of("AB", "AE", "AH")),
                ok.getNonogram(), ok.getEquation(), ok.getSpoilerWords()), "한 번씩");
    }

    @Test
    void 로직_단서는_정답에서_센_것과_같아야() {
        assertInvalid(ok.copy(ok.getTitle(), ok.getGlyphs(), ok.getValues(), ok.getSudoku(), ok.getSums(),
                new NonogramContent(List.of(List.of("A", "A"), List.of("A"), List.of("B")),
                        List.of(List.of("A", "A"), List.of("A"), List.of("A", "A")), "101010101"),
                ok.getEquation(), ok.getSpoilerWords()), "rows 3번째");
        assertInvalid(ok.copy(ok.getTitle(), ok.getGlyphs(), ok.getValues(), ok.getSudoku(), ok.getSums(),
                new NonogramContent(List.of(List.of("A", "A"), List.of("A"), List.of("A", "A")),
                        List.of(List.of("A", "A"), List.of("A"), List.of("A", "A")), "10101010"),
                ok.getEquation(), ok.getSpoilerWords()), "줄 × 열");
    }

    @Test
    void 빈_줄은_0_문양_하나로_적는다() {
        PuzzleContent blank = ok.copy(ok.getTitle(), ok.getGlyphs(), ok.getValues(), ok.getSudoku(), ok.getSums(),
                new NonogramContent(List.of(List.of("A"), List.of("Z"), List.of("A")),
                        List.of(List.of("A", "A"), List.of("Z"), List.of("Z")), "100000100"),
                ok.getEquation(), ok.getSpoilerWords());
        assertThatCode(() -> PuzzleContentValidator.validate(blank)).doesNotThrowAnyException();
    }

    @Test
    void 수식은_참이고_금지_규칙에_걸리지_않아야() {
        assertThat(PuzzleContentValidator.checkEquation(PuzzleRules.normalize("2^2^3-6=250"))).isNull(); // ^ 오른쪽부터 (2^8)
        assertThat(PuzzleContentValidator.checkEquation(PuzzleRules.normalize("11+22=40-7=33"))).isNull();
        assertThat(PuzzleContentValidator.checkEquation(PuzzleRules.normalize("12÷4×2=6"))).isNull();
        assertThat(PuzzleContentValidator.checkEquation("1+1=3")).contains("같지 않습니다");
        assertThat(PuzzleContentValidator.checkEquation("1+1")).contains("등호");
        assertThat(PuzzleContentValidator.checkEquation("07+1=8")).contains("0 으로 시작");
        assertThat(PuzzleContentValidator.checkEquation("1+×2=3")).contains("기호");
        assertThat(PuzzleContentValidator.checkEquation("=2")).contains("기호");
        assertThat(PuzzleContentValidator.checkEquation("7÷2=3")).contains("떨어지지");
        assertThat(PuzzleContentValidator.checkEquation("0^0=1")).contains("0^0");
        assertThat(PuzzleContentValidator.checkEquation(PuzzleRules.normalize("1-2=0-1"))).contains("음수");
        assertThat(PuzzleContentValidator.checkEquation("1a=1")).contains("쓸 수 있습니다");
    }

    @Test
    void 자판은_문양_10개를_한_번씩() {
        assertInvalid(ok.copy(ok.getTitle(), ok.getGlyphs(), ok.getValues(), ok.getSudoku(), ok.getSums(), ok.getNonogram(),
                new EquationContent(List.of("1+1=2"), 10, List.of("A", "B")), null), "keyboard");
        assertInvalid(ok.copy(ok.getTitle(), ok.getGlyphs(), ok.getValues(), ok.getSudoku(), ok.getSums(), ok.getNonogram(),
                new EquationContent(List.of("1+1=3"), 10, ok.getEquation().getKeyboard()), null), "problems 1번째");
    }
}
