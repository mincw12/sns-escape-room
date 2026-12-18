package com.single.snsanimal.puzzle;

import com.single.snsanimal.escape.EscapeTheme;
import com.single.snsanimal.escape.EscapeThemeRepository;
import com.single.snsanimal.escape.ThemeKind;
import com.single.snsanimal.member.Member;
import com.single.snsanimal.member.MemberRepository;
import com.single.snsanimal.puzzle.dto.EquationGuessResponse;
import com.single.snsanimal.puzzle.dto.PuzzleView;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** 퍼즐 테마를 실제 MySQL 로 (가짜 예시 퍼즐). 내용 JSON 저장 · 읽기, 네 단계 진행, 4단계 기록. 끝나면 되돌린다 */
@SpringBootTest(properties = "spring.docker.compose.skip.in-tests=false")
@EnabledIf(value = "com.single.snsanimal.SnsanimalApplicationTests#dockerRunning",
        disabledReason = "Docker 가 꺼져 있어 DB 를 띄울 수 없음")
@Transactional
class PuzzleDbTest {

    @Autowired EscapeThemeRepository themeRepository;
    @Autowired PuzzleSetRepository setRepository;
    @Autowired PuzzleContentReader contentReader;
    @Autowired PuzzleService puzzleService;
    @Autowired MemberRepository memberRepository;

    private static List<String> split(String s) {
        return Arrays.stream(s.split("")).toList();
    }

    @Test
    void 내용을_저장해_네_단계를_풀고_4단계_추측이_남는다() {
        EscapeTheme theme = themeRepository.save(EscapeTheme.create("sample-puzzle", ThemeKind.PUZZLE, "예시 퍼즐",
                "퍼즐", 3, "예시 소개", 1, 99));
        Long setId = setRepository.save(PuzzleSet.of(theme.getId(), "예시 퍼즐",
                contentReader.write(PuzzleFixtures.content()), true)).getId();
        Long memberId = memberRepository.saveAndFlush(Member.signup("pzlply", "pzlply@example.com", "x", "pzlply")).getId();

        PuzzleView start = puzzleService.start(memberId, setId);
        assertThat(start.getSudoku().getPuzzle()).isEqualTo(PuzzleFixtures.sudokuPuzzle()); // JSON 을 다시 읽었다
        assertThat(puzzleService.answerSudoku(memberId, setId, split(PuzzleFixtures.sudokuSolution())).getCorrect()).isTrue();
        assertThat(puzzleService.answerOrder(memberId, setId, split("ABCDEFGHI")).getCorrect()).isTrue();
        assertThat(puzzleService.answerNonogram(memberId, setId, List.of(List.of(true, false, true),
                List.of(false, true, false), List.of(true, false, true))).getCorrect()).isTrue();

        PuzzleView stage4 = puzzleService.start(memberId, setId);
        assertThat(stage4.getEquation().getAttemptsLeft()).isEqualTo(3);
        int length = stage4.getEquation().getLength();
        EquationGuessResponse guess = puzzleService.guess(memberId, setId, java.util.Collections.nCopies(length, "A"));
        assertThat(guess.getResult()).hasSize(length);
        assertThat(puzzleService.start(memberId, setId).getEquation().getGuesses()).hasSize(1); // DB 에 남았다
    }
}
