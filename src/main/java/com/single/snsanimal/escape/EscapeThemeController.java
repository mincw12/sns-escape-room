package com.single.snsanimal.escape;

import com.single.snsanimal.escape.dto.EscapeThemesResponse;
import com.single.snsanimal.global.security.AuthMember;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;

/** 방탈출 목록 화면 (PLAN.md 6-4). ACTIVE 회원 누구나 (1단계 전에도) */
@Tag(name = "Escape", description = "방탈출 목록: 테마 · 부 · 내 단계 진행")
@RestController
@RequestMapping("/api/escape")
@RequiredArgsConstructor
public class EscapeThemeController {

    private final EscapeThemeService escapeThemeService;
    private final EscapeThemeRepository themeRepository;
    private final ThemeCoverRepository coverRepository;

    @Operation(summary = "테마 목록", description = """
            목록 화면을 한 번에 그린다: 테마(목록 순서) → 부(1부 · 2부 …, 계획된 부 수만큼) → 내 단계 진행.
            부 status: OPEN / COMING_SOON(공개 전이거나 방이 없음) / NEED_PREVIOUS(앞 부를 깨야 열림).
            OPEN 이 아닌 부는 이름표 · 소개 · 단계를 비운다. 아직 못 간 방(LOCKED)은 종류도 비운다.
            action: CONTINUE 지금 방(/room) / REVIEW 다 깸(후기 채팅방) / NONE""")
    @GetMapping("/themes")
    public EscapeThemesResponse themes(@AuthenticationPrincipal AuthMember me) {
        return escapeThemeService.themes(me.memberId());
    }

    @Operation(summary = "테마 표지 그림", description = "로그인 없이 (<img>). 표지가 없거나 숨긴 테마면 404. 주소의 ?v= 가 바뀌면 새 그림이라 오래 캐시한다")
    @GetMapping("/themes/{themeId}/cover")
    public ResponseEntity<byte[]> cover(@PathVariable Long themeId) {
        boolean visible = themeRepository.findById(themeId).map(t -> !t.isHidden()).orElse(false);
        ThemeCover cover = visible ? coverRepository.findById(themeId).orElse(null) : null;
        if (cover == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(cover.getContentType()))
                .cacheControl(CacheControl.maxAge(Duration.ofDays(30)).cachePublic())
                .body(cover.getData());
    }
}
