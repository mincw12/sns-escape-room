package com.single.snsanimal.admin;

import com.single.snsanimal.admin.dto.AdminThemeCreateRequest;
import com.single.snsanimal.admin.dto.AdminThemePartRequest;
import com.single.snsanimal.admin.dto.AdminThemeRequest;
import com.single.snsanimal.admin.dto.AdminThemeResponse;
import com.single.snsanimal.global.security.AuthMember;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 테마 관리 (/admin/themes). 바꾸는 요청은 관리자 비밀번호 재확인(10분)이 필요하다 (AdminReauthInterceptor) */
@Tag(name = "Admin - Theme", description = "관리자: 테마 · 부 정보")
@RestController
@RequestMapping("/api/admin/themes")
@RequiredArgsConstructor
public class AdminThemeController {

    private final AdminThemeService themeService;
    private final AdminAuditService audit;

    @Operation(summary = "테마 목록", description = "테마 → 부(1 ~ 몇 부작, 공개 전 이름표 · 소개 포함) → 단계별 콘텐츠 준비 정도 (값 없이 개수만)")
    @GetMapping
    public List<AdminThemeResponse> themes() {
        return themeService.themes();
    }

    @Operation(summary = "새 테마", description = """
            목록 맨 뒤에 만든다 (대표 아님, 몇 부작 1). 머더 미스터리(MYSTERY)는 그다음 사건 내용 넣기로 채운다.
            방탈출(ESCAPE) 테마의 방은 지금은 1부 7단계 하나뿐이라 새 방탈출 테마에는 방이 없다. ADMIN_019 주소 이름이 겹침""")
    @PostMapping
    public AdminThemeResponse create(@AuthenticationPrincipal AuthMember me, @Valid @RequestBody AdminThemeCreateRequest request) {
        AdminThemeResponse result = themeService.create(request);
        audit.record(me.memberId(), AdminActionLog.Action.CREATE_THEME, AdminActionLog.TargetType.THEME, result.getId(),
                request.getKind() + " " + request.getSlug());
        return result;
    }

    @Operation(summary = "테마 정보 바꾸기", description = """
            보낸 값으로 통째로 바꾼다. featured = true 면 다른 테마의 대표는 꺼진다.
            몇 부작은 방이 있는 마지막 부보다 작게 할 수 없다 (ADMIN_019). ADMIN_017 테마 없음""")
    @PutMapping("/{themeId}")
    public AdminThemeResponse update(@AuthenticationPrincipal AuthMember me, @PathVariable Long themeId,
                                     @Valid @RequestBody AdminThemeRequest request) {
        AdminThemeResponse result = themeService.update(themeId, request);
        audit.record(me.memberId(), AdminActionLog.Action.UPDATE_THEME, AdminActionLog.TargetType.THEME, themeId,
                "테마 정보");
        return result;
    }

    @Operation(summary = "부 정보 바꾸기", description = """
            이름표(30자) · 소개(300자) · 공개. 비우면 지운다. 공개 전에는 이름표 · 소개가 플레이어에게 내려가지 않는다.
            부 번호는 1 ~ 몇 부작 (ADMIN_019). ADMIN_017 테마 없음""")
    @PutMapping("/{themeId}/parts/{partNo}")
    public AdminThemeResponse updatePart(@AuthenticationPrincipal AuthMember me, @PathVariable Long themeId,
                                         @PathVariable int partNo, @Valid @RequestBody AdminThemePartRequest request) {
        AdminThemeResponse result = themeService.updatePart(themeId, partNo, request);
        audit.record(me.memberId(), AdminActionLog.Action.UPDATE_THEME_PART, AdminActionLog.TargetType.THEME, themeId,
                partNo + "부" + (Boolean.TRUE.equals(request.getReleased()) ? " (공개)" : " (비공개)"));
        return result;
    }

    @Operation(summary = "테마 숨기기 · 보이기", description = """
            숨기면 방탈출 목록 · 채팅방에서 빠지고 플레이 · 채팅방 입장이 막힌다 (관리자 · 테스트 계정은 보인다). 기록 · 글은 남는다""")
    @PutMapping("/{themeId}/hidden")
    public AdminThemeResponse setHidden(@AuthenticationPrincipal AuthMember me, @PathVariable Long themeId,
                                        @Valid @RequestBody com.single.snsanimal.admin.dto.AdminThemeHiddenRequest request) {
        AdminThemeResponse result = themeService.setHidden(themeId, request.getHidden());
        audit.record(me.memberId(), AdminActionLog.Action.UPDATE_THEME, AdminActionLog.TargetType.THEME, themeId,
                Boolean.TRUE.equals(request.getHidden()) ? "숨기기" : "보이기");
        return result;
    }

    @Operation(summary = "표지 그림 올리기", description = "multipart file 하나. PNG · JPEG · WebP (파일 앞부분으로 판별), 2MB 까지 (ADMIN_009)")
    @PostMapping(value = "/{themeId}/cover", consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    public AdminThemeResponse uploadCover(@AuthenticationPrincipal AuthMember me, @PathVariable Long themeId,
                                          @org.springframework.web.bind.annotation.RequestParam("file")
                                          org.springframework.web.multipart.MultipartFile file) throws java.io.IOException {
        AdminThemeResponse result = themeService.replaceCover(themeId, file.getBytes());
        audit.record(me.memberId(), AdminActionLog.Action.UPDATE_THEME_COVER, AdminActionLog.TargetType.THEME, themeId,
                "표지 " + file.getSize() + "B");
        return result;
    }

    @Operation(summary = "표지 그림 지우기", description = "지우면 방탈출 목록은 기본 그림")
    @org.springframework.web.bind.annotation.DeleteMapping("/{themeId}/cover")
    public AdminThemeResponse deleteCover(@AuthenticationPrincipal AuthMember me, @PathVariable Long themeId) {
        AdminThemeResponse result = themeService.replaceCover(themeId, null);
        audit.record(me.memberId(), AdminActionLog.Action.UPDATE_THEME_COVER, AdminActionLog.TargetType.THEME, themeId, "표지 지움");
        return result;
    }
}
