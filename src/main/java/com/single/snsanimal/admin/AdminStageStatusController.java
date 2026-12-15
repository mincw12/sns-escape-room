package com.single.snsanimal.admin;

import com.single.snsanimal.admin.dto.StageStatusResponse;
import com.single.snsanimal.global.security.AuthMember;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 방 준비 중 · 공개 (V16). 운영에도 있다 (방탈출 관리 화면 /admin/rooms 의 '공개 상태').
 * 콘텐츠 API 로 방을 고치면 저절로 준비 중이 되고, 여기서 '공개'해야 일반 회원에게 다시 열린다.
 * 바꾸는 요청은 관리자 비밀번호 재확인(10분)이 필요하다 (AdminReauthInterceptor)
 */
@Tag(name = "Admin - Stage", description = "관리자: 방 콘텐츠 등록")
@RestController
@RequestMapping("/api/admin/stages")
@RequiredArgsConstructor
public class AdminStageStatusController {

    private final AdminStageService adminStageService;
    private final AdminAuditService audit;

    @Operation(summary = "단계별 공개 상태", description = "부 · 단계 순. preparing = 준비 중 (일반 회원은 그 방을 풀 수 없다)")
    @GetMapping("/status")
    public List<StageStatusResponse> statuses() {
        return adminStageService.statuses();
    }

    @Operation(summary = "공개", description = "준비 중을 끈다. 일반 회원에게 다시 열린다. ADMIN_002 방 없음")
    @PostMapping("/{stageId}/publish")
    public StageStatusResponse publish(@AuthenticationPrincipal AuthMember me, @PathVariable Long stageId) {
        StageStatusResponse result = adminStageService.setPublished(stageId, true);
        audit.record(me.memberId(), AdminActionLog.Action.PUBLISH_STAGE, AdminActionLog.TargetType.STAGE, stageId,
                result.getStageNo() + "단계 공개");
        return result;
    }

    @Operation(summary = "준비 중으로", description = "고치기 전에 미리 막을 때. 콘텐츠를 바꾸면 저절로도 준비 중이 된다. ADMIN_002 방 없음")
    @PostMapping("/{stageId}/prepare")
    public StageStatusResponse prepare(@AuthenticationPrincipal AuthMember me, @PathVariable Long stageId) {
        StageStatusResponse result = adminStageService.setPublished(stageId, false);
        audit.record(me.memberId(), AdminActionLog.Action.PREPARE_STAGE, AdminActionLog.TargetType.STAGE, stageId,
                result.getStageNo() + "단계 준비 중");
        return result;
    }
}
