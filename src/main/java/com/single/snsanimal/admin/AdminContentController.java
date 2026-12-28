package com.single.snsanimal.admin;

import com.single.snsanimal.admin.dto.ContentCheckResponse;
import com.single.snsanimal.admin.dto.ContentExportRequest;
import com.single.snsanimal.admin.dto.ContentSaveResponse;
import com.single.snsanimal.admin.dto.ContentVersionResponse;
import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.global.security.AuthMember;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 콘텐츠 관리 (PLAN.md 6-7): 방탈출 단계 · 머더 미스터리 · 퍼즐을 같은 API 로.
 * {target} = stage(단계 id) · mystery(테마 id) · puzzle(테마 id) · case(부에 붙은 사건 id, V29). 넣기 · 되돌리기는 비밀번호 재확인(10분),
 * 내려받기는 정답이 들어 있어서 요청마다 비밀번호를 본문으로 다시 받는다. 작업 기록에는 내용 값 없이 요약만 남긴다
 */
@Tag(name = "Admin - Content", description = "관리자: 콘텐츠 넣기 · 검사 · 내려받기 · 버전")
@RestController
@RequestMapping("/api/admin/content/{target}/{id}")
@RequiredArgsConstructor
public class AdminContentController {

    private final AdminContentService contentService;
    private final AdminAuditService audit;

    @Operation(summary = "콘텐츠 넣기", description = """
            JSON 통째로. 보낸 내용이 그 대상의 전부가 되고, 대상은 저절로 준비 중(비공개)이 된다. 넣은 JSON 은 버전으로 남는다.
            단계 형식은 StageContent, 머더 미스터리는 AdminMysteryContentRequest, 퍼즐은 PuzzleContent.
            머더 미스터리는 같은 key 의 행을 고쳐서 판 기록을 살리고, 사라진 것을 가리키는 판만 지운다 (resetPlays).
            퍼즐은 진행을 두고 4단계의 지금 문제만 지운다. ADMIN_027 형식 오류(무엇이 틀렸는지 메시지로)""")
    @PutMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ContentSaveResponse save(@AuthenticationPrincipal AuthMember me, @PathVariable String target, @PathVariable Long id,
                                    @RequestBody String json) {
        ContentTarget t = target(target);
        ContentSaveResponse result = contentService.save(t, id, json, me.memberId());
        audit.record(me.memberId(), AdminActionLog.Action.UPDATE_CONTENT, logType(t), id,
                t + " · " + result.getSummary() + (result.getResetPlays() > 0 ? " · 처음부터 " + result.getResetPlays() : ""));
        return result;
    }

    @Operation(summary = "검사만 하기", description = "넣기와 똑같이 검사하고 아무것도 바꾸지 않는다. ok = false 면 message 에 무엇이 틀렸는지")
    @PostMapping(path = "/check", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ContentCheckResponse check(@PathVariable String target, @PathVariable Long id, @RequestBody String json) {
        return contentService.check(target(target), id, json);
    }

    @Operation(summary = "내려받기", description = """
            지금 들어 있는 내용(JSON, 정답 포함). 요청마다 관리자 비밀번호를 다시 확인하고 작업 기록에 남긴다.
            ADMIN_015 비밀번호 틀림 · ADMIN_029 아직 내용 없음""")
    @PostMapping(path = "/export", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<String> export(@AuthenticationPrincipal AuthMember me, @PathVariable String target,
                                         @PathVariable Long id, @Valid @RequestBody ContentExportRequest request) {
        ContentTarget t = target(target);
        String json = contentService.export(t, id, me.memberId(), request.getPassword());
        audit.record(me.memberId(), AdminActionLog.Action.EXPORT_CONTENT, logType(t), id, t + " 내려받기");
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON).body(json);
    }

    @Operation(summary = "버전 목록", description = "새것부터. 내용 값 없이 언제 · 누가 · 무엇(넣기 · 되돌리기 · 처음 기록) · 크기")
    @GetMapping("/versions")
    public List<ContentVersionResponse> versions(@PathVariable String target, @PathVariable Long id) {
        return contentService.versions(target(target), id);
    }

    @Operation(summary = "버전으로 되돌리기", description = "그 버전의 JSON 을 다시 넣는다 (넣기와 같고, 새 버전으로 남는다). ADMIN_028 버전 없음")
    @PostMapping("/versions/{versionId}/restore")
    public ContentSaveResponse restore(@AuthenticationPrincipal AuthMember me, @PathVariable String target,
                                       @PathVariable Long id, @PathVariable Long versionId) {
        ContentTarget t = target(target);
        ContentSaveResponse result = contentService.restore(t, id, versionId, me.memberId());
        audit.record(me.memberId(), AdminActionLog.Action.RESTORE_CONTENT, logType(t), id,
                t + " #" + versionId + " · " + result.getSummary());
        return result;
    }

    private static ContentTarget target(String path) {
        return switch (path) {
            case "stage" -> ContentTarget.STAGE;
            case "mystery" -> ContentTarget.MYSTERY;
            case "puzzle" -> ContentTarget.PUZZLE;
            case "case" -> ContentTarget.CASE; // 방탈출 테마의 부에 붙은 사건 (V29, id = 사건 id)
            default -> throw new BusinessException(ErrorCode.INVALID_INPUT, "대상은 stage · mystery · puzzle · case 중 하나입니다.");
        };
    }

    private static AdminActionLog.TargetType logType(ContentTarget target) {
        return switch (target) {
            case STAGE -> AdminActionLog.TargetType.STAGE;
            case CASE -> AdminActionLog.TargetType.MYSTERY_CASE;
            default -> AdminActionLog.TargetType.THEME;
        };
    }
}
