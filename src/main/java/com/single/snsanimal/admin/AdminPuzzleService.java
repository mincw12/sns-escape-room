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
 * 바꾸면 묶음은 저절로 '준비 중'(비공개)이 되고, 진행은 그대로 두되 4단계의 지금 문제만 지운다 (문제 목록이 바뀔 수 있으므로, PLAN.md 6-7)
 */
@Service
@RequiredArgsConstructor
public class AdminPuzzleService implements ContentHandler {

    private final EscapeThemeRepository themeRepository;
    private final PuzzleSetRepository setRepository;
    private final PuzzleContentReader contentReader;
    private final JdbcTemplate jdbc;
    private final ChatRoomService chatRoomService;
    private final ContentJson contentJson;
    private final com.single.snsanimal.board.SpoilerWords spoilerWords;

    @Transactional
    public AdminPuzzleContentResponse replace(Long themeId, PuzzleContent content) {
        themeId(themeId);
        PuzzleContentValidator.validate(content);
        com.single.snsanimal.board.SpoilerWords.clean(content.getSpoilerWords()); // 스포 필터 낱말 (V35)
        String json = contentReader.write(content);
        String title = content.getTitle().strip();

        PuzzleSet set = setRepository.findByThemeId(themeId).orElse(null);
        int deletedPlays = 0;
        if (set == null) {
            set = setRepository.save(PuzzleSet.of(themeId, title, json, false));
            chatRoomService.ensureThemeRooms(themeId); // 함께 푸는 방 · 후기 방 (V24 · V26)
        } else {
            set.setReleased(false);
            deletedPlays = clearCurrentRounds(set.getId());
            set.replaceContent(title, json);
        }
        spoilerWords.replace(themeId, 1, content.getSpoilerWords()); // 퍼즐 테마의 방은 부 1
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

    /**
     * 4단계에서 풀고 있던 문제(PLAYING)만 지운다 (추측 → 문제 순서). 진행 · 깬 단계 · 끝난 문제 기록은 그대로.
     * 다음에 4단계를 열면 새 목록에서 문제를 다시 고른다. 지운 문제 수
     */
    private int clearCurrentRounds(Long setId) {
        jdbc.update("""
                DELETE g FROM puzzle_equation_guess g JOIN puzzle_equation_round r ON r.id = g.round_id
                JOIN puzzle_play p ON p.id = r.play_id WHERE p.set_id = ? AND r.status = 'PLAYING'""", setId);
        return jdbc.update("""
                DELETE r FROM puzzle_equation_round r JOIN puzzle_play p ON p.id = r.play_id
                WHERE p.set_id = ? AND r.status = 'PLAYING'""", setId);
    }

    // ---------- 콘텐츠 처리기 (PLAN.md 6-7) ----------

    @Override
    public ContentTarget target() {
        return ContentTarget.PUZZLE;
    }

    /** 퍼즐 테마인지 확인하고 그 id (콘텐츠의 대상 = 테마) */
    @Override
    @Transactional(readOnly = true)
    public Long themeId(Long themeId) {
        EscapeTheme theme = themeRepository.findById(themeId)
                .orElseThrow(() -> new BusinessException(ErrorCode.THEME_NOT_FOUND));
        if (theme.getKind() != ThemeKind.PUZZLE) {
            throw new BusinessException(ErrorCode.INVALID_THEME, "퍼즐 테마가 아닙니다.");
        }
        return themeId;
    }

    @Override
    @Transactional(readOnly = true)
    public String export(Long themeId) {
        return setRepository.findByThemeId(themeId).map(set -> contentJson.write(contentReader.read(set))).orElse(null);
    }

    @Override
    public Result apply(Long themeId, String json) {
        AdminPuzzleContentResponse result = replace(themeId, contentJson.read(json, PuzzleContent.class));
        return new Result("수식 문제 " + result.getPuzzle().getProblems(), result.getDeletedPlays());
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
