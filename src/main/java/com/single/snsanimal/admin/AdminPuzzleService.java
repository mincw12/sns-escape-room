package com.single.snsanimal.admin;

import com.single.snsanimal.admin.dto.AdminPuzzleContentResponse;
import com.single.snsanimal.admin.dto.AdminPuzzleSetResponse;
import com.single.snsanimal.board.ChatRoomService;
import com.single.snsanimal.escape.EscapeTheme;
import com.single.snsanimal.escape.EscapeThemeRepository;
import com.single.snsanimal.escape.ThemeKind;
import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.puzzle.PuzzleContentReader;
import com.single.snsanimal.puzzle.PuzzleContentValidator;
import com.single.snsanimal.puzzle.PuzzleSet;
import com.single.snsanimal.puzzle.PuzzleSetRepository;
import com.single.snsanimal.puzzle.dto.PuzzleContent;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 퍼즐 테마 내용 · 공개 (PLAN.md 6-6 ③). 내용은 JSON 한 덩어리 — 검사(PuzzleContentValidator)를 통과해야 넣는다.
 * 바꾸면 그 묶음의 진행(4단계 기록 포함)을 지운다 (판 · 정답이 바뀌므로). 공개 중에는 바꿀 수 없다
 */
@Service
@RequiredArgsConstructor
public class AdminPuzzleService {

    private final EscapeThemeRepository themeRepository;
    private final PuzzleSetRepository setRepository;
    private final PuzzleContentReader contentReader;
    private final JdbcTemplate jdbc;
    private final ChatRoomService chatRoomService;

    @Transactional
    public AdminPuzzleContentResponse replace(Long themeId, PuzzleContent content) {
        EscapeTheme theme = themeRepository.findById(themeId)
                .orElseThrow(() -> new BusinessException(ErrorCode.THEME_NOT_FOUND));
        if (theme.getKind() != ThemeKind.PUZZLE) {
            throw new BusinessException(ErrorCode.INVALID_THEME, "퍼즐 테마가 아닙니다.");
        }
        PuzzleContentValidator.validate(content);
        String json = contentReader.write(content);
        String title = content.getTitle().strip();

        PuzzleSet set = setRepository.findByThemeId(themeId).orElse(null);
        int deletedPlays = 0;
        if (set == null) {
            set = setRepository.save(PuzzleSet.of(themeId, title, json, false));
            chatRoomService.ensureThemeReviewRoom(themeId); // 퍼즐 후기 방 (V24)
        } else {
            if (set.isReleased()) {
                throw new BusinessException(ErrorCode.PUZZLE_RELEASED);
            }
            deletedPlays = clearPlays(set.getId());
            set.replaceContent(title, json);
        }
        setRepository.flush();
        return new AdminPuzzleContentResponse(readiness(List.of(themeId)).get(themeId), deletedPlays);
    }

    @Transactional
    public AdminPuzzleSetResponse release(Long setId, boolean released) {
        PuzzleSet set = setRepository.findById(setId)
                .orElseThrow(() -> new BusinessException(ErrorCode.PUZZLE_SET_NOT_FOUND));
        set.setReleased(released);
        setRepository.flush();
        return readiness(List.of(set.getThemeId())).get(set.getThemeId());
    }

    /** 진행 · 4단계 기록을 지운다 (외래 키 순서대로). 지운 진행 수 */
    private int clearPlays(Long setId) {
        jdbc.update("""
                DELETE g FROM puzzle_equation_guess g JOIN puzzle_equation_round r ON r.id = g.round_id
                JOIN puzzle_play p ON p.id = r.play_id WHERE p.set_id = ?""", setId);
        jdbc.update("DELETE r FROM puzzle_equation_round r JOIN puzzle_play p ON p.id = r.play_id WHERE p.set_id = ?", setId);
        return jdbc.update("DELETE FROM puzzle_play WHERE set_id = ?", setId);
    }

    /** 테마 id → 묶음 상태 (개수만). 묶음이 없는 테마는 빠진다 */
    @Transactional(readOnly = true)
    public Map<Long, AdminPuzzleSetResponse> readiness(Collection<Long> themeIds) {
        Map<Long, AdminPuzzleSetResponse> result = new HashMap<>();
        if (themeIds.isEmpty()) {
            return result;
        }
        for (PuzzleSet set : setRepository.findByThemeIdIn(themeIds)) {
            Long plays = jdbc.queryForObject("SELECT COUNT(*) FROM puzzle_play WHERE set_id = ?", Long.class, set.getId());
            int problems = contentReader.read(set).getEquation().getProblems().size();
            result.put(set.getThemeId(), new AdminPuzzleSetResponse(set.getId(), set.getTitle(), set.isReleased(),
                    plays == null ? 0 : plays, problems));
        }
        return result;
    }
}
