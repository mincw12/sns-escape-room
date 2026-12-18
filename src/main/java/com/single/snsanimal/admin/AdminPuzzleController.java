package com.single.snsanimal.admin;

import com.single.snsanimal.admin.dto.AdminMysteryReleaseRequest;
import com.single.snsanimal.admin.dto.AdminPuzzleContentResponse;
import com.single.snsanimal.admin.dto.AdminPuzzleSetResponse;
import com.single.snsanimal.global.security.AuthMember;
import com.single.snsanimal.puzzle.dto.PuzzleContent;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 퍼즐 테마 내용 · 공개 (PLAN.md 6-6 ③). 바꾸는 요청이라 관리자 비밀번호 재확인(10분)이 필요하다.
 * 작업 기록에는 내용 값 없이 개수만 남긴다 (정답이 드러나지 않게)
 */
@Tag(name = "Admin - Puzzle", description = "관리자: 퍼즐 테마 내용 · 공개")
@RestController
@RequestMapping("/api/admin/puzzle")
@RequiredArgsConstructor
public class AdminPuzzleController {

    private final AdminPuzzleService puzzleService;
    private final AdminAuditService audit;

    @Operation(summary = "퍼즐 내용 통째로 넣기", description = """
            퍼즐 테마의 묶음을 보낸 내용(PuzzleContent JSON)으로 만들거나 바꾼다. 새 묶음은 비공개로 만든다.
            바꾸면 그 묶음의 진행 · 4단계 기록이 지워진다.
            ADMIN_017 테마 없음 · ADMIN_019 퍼즐 테마가 아님 · ADMIN_022 형식 오류(무엇이 틀렸는지 메시지로) · ADMIN_023 공개 중""")
    @PutMapping("/themes/{themeId}/content")
    public AdminPuzzleContentResponse replace(@AuthenticationPrincipal AuthMember me, @PathVariable Long themeId,
                                              @RequestBody PuzzleContent content) {
        AdminPuzzleContentResponse result = puzzleService.replace(themeId, content);
        AdminPuzzleSetResponse p = result.getPuzzle();
        audit.record(me.memberId(), AdminActionLog.Action.UPDATE_PUZZLE_CONTENT, AdminActionLog.TargetType.PUZZLE_SET,
                p.getSetId(), "수식 문제 %d (지운 진행 %d)".formatted(p.getProblems(), result.getDeletedPlays()));
        return result;
    }

    @Operation(summary = "퍼즐 공개 · 비공개", description = "공개 전에는 관리자 · 테스트 계정만 플레이한다. 공개 중에는 내용을 바꿀 수 없다. PUZZLE_001 묶음 없음")
    @PutMapping("/sets/{setId}/release")
    public AdminPuzzleSetResponse release(@AuthenticationPrincipal AuthMember me, @PathVariable Long setId,
                                          @Valid @RequestBody AdminMysteryReleaseRequest request) {
        AdminPuzzleSetResponse result = puzzleService.release(setId, request.getReleased());
        audit.record(me.memberId(), AdminActionLog.Action.RELEASE_PUZZLE, AdminActionLog.TargetType.PUZZLE_SET, setId,
                Boolean.TRUE.equals(request.getReleased()) ? "공개" : "비공개");
        return result;
    }
}
