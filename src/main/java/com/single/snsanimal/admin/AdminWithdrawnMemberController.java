package com.single.snsanimal.admin;

import com.single.snsanimal.admin.dto.DeleteResultResponse;
import com.single.snsanimal.admin.dto.DeleteWithdrawnMembersRequest;
import com.single.snsanimal.admin.dto.PageResponse;
import com.single.snsanimal.admin.dto.WithdrawnMemberResponse;
import com.single.snsanimal.global.security.AuthMember;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** /api/admin/** 는 ADMIN 만 (SecurityConfig) */
@Tag(name = "Admin", description = "관리자: 탈퇴 회원 보관 관리")
@RestController
@RequestMapping("/api/admin/withdrawn-members")
@RequiredArgsConstructor
public class AdminWithdrawnMemberController {

    private final AdminWithdrawnMemberService adminWithdrawnMemberService;
    private final AdminAuditService audit;

    @Operation(summary = "탈퇴 보관 목록", description = "eligible=true 면 30일이 지나 삭제 가능한 항목만. 오래된 순")
    @GetMapping
    public PageResponse<WithdrawnMemberResponse> list(
            @RequestParam(defaultValue = "true") boolean eligible,
            @PageableDefault(size = 20, sort = "withdrawnAt", direction = Sort.Direction.ASC) Pageable pageable) {
        return adminWithdrawnMemberService.list(eligible, pageable);
    }

    @Operation(summary = "탈퇴 보관 일괄 삭제", description = "30일이 안 된 항목이 섞여 있으면 전체 거절(ADMIN_001). 삭제 후 해당 아이디·이메일·닉네임 재가입 가능. 작업 기록에 남는다")
    @DeleteMapping
    public DeleteResultResponse delete(@AuthenticationPrincipal AuthMember me,
                                       @Valid @RequestBody DeleteWithdrawnMembersRequest request) {
        DeleteResultResponse result = adminWithdrawnMemberService.delete(request.getIds());
        if (result.getDeletedCount() > 0) {
            audit.record(me.memberId(), AdminActionLog.Action.DELETE_WITHDRAWN, AdminActionLog.TargetType.WITHDRAWN_MEMBER,
                    request.getIds().get(0), result.getDeletedCount() + "개 삭제 (보관 id " + request.getIds() + ")");
        }
        return result;
    }
}
