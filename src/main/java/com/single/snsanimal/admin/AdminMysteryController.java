package com.single.snsanimal.admin;

import com.single.snsanimal.admin.dto.AdminMysteryCaseResponse;
import com.single.snsanimal.admin.dto.AdminMysteryContentRequest;
import com.single.snsanimal.admin.dto.AdminMysteryContentResponse;
import com.single.snsanimal.admin.dto.AdminMysteryReleaseRequest;
import com.single.snsanimal.global.security.AuthMember;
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
 * 머더 미스터리 사건 내용 · 공개 (PLAN.md 6-5 ③). 바꾸는 요청이라 관리자 비밀번호 재확인(10분)이 필요하다.
 * 작업 기록에는 내용 값 없이 개수만 남긴다 (기록을 보는 사람에게 정답이 드러나지 않게)
 */
@Tag(name = "Admin - Mystery", description = "관리자: 머더 미스터리 사건 내용 · 공개")
@RestController
@RequestMapping("/api/admin/mystery")
@RequiredArgsConstructor
public class AdminMysteryController {

    private final AdminMysteryService mysteryService;
    private final AdminAuditService audit;

    @Operation(summary = "사건 공개 · 비공개", description = """
            공개 전(준비 중)에는 관리자 · 테스트 계정만 플레이한다. 내용을 넣으면 저절로 준비 중이 된다.
            MYSTERY_001 사건 없음 · ADMIN_020 단계가 없는 사건은 공개할 수 없음""")
    @PutMapping("/cases/{caseId}/release")
    public AdminMysteryCaseResponse release(@AuthenticationPrincipal AuthMember me, @PathVariable Long caseId,
                                            @Valid @RequestBody AdminMysteryReleaseRequest request) {
        AdminMysteryCaseResponse result = mysteryService.release(caseId, request.getReleased());
        audit.record(me.memberId(), AdminActionLog.Action.RELEASE_MYSTERY, AdminActionLog.TargetType.MYSTERY_CASE, caseId,
                Boolean.TRUE.equals(request.getReleased()) ? "공개" : "비공개");
        return result;
    }
}
