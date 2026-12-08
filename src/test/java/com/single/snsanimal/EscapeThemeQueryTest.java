package com.single.snsanimal;

import com.single.snsanimal.escape.EscapeTheme;
import com.single.snsanimal.escape.EscapeThemeRepository;
import com.single.snsanimal.escape.EscapeThemeService;
import com.single.snsanimal.escape.ThemePart;
import com.single.snsanimal.escape.ThemePartRepository;
import com.single.snsanimal.escape.dto.EscapePartResponse;
import com.single.snsanimal.escape.dto.EscapeThemesResponse;
import com.single.snsanimal.escape.dto.PartStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 방탈출 목록 (V13) 을 실제 MySQL 로 읽는다: 시드 · 엔티티 매핑(TINYINT 등) · 부 조회 JPQL · 서비스 조립.
 * 단위 테스트의 가짜 저장소로는 알 수 없는 것만 본다. 읽기만 하고, 끝나면 되돌린다
 */
@SpringBootTest(properties = "spring.docker.compose.skip.in-tests=false")
@EnabledIf(value = "com.single.snsanimal.SnsanimalApplicationTests#dockerRunning",
        disabledReason = "Docker 가 꺼져 있어 DB 를 띄울 수 없음")
@Transactional
class EscapeThemeQueryTest {

    @Autowired EscapeThemeRepository themeRepository;
    @Autowired ThemePartRepository themePartRepository;
    @Autowired EscapeThemeService escapeThemeService;

    @Test
    void V13_시드_테마와_부를_읽는다() {
        List<EscapeTheme> themes = themeRepository.findAllByOrderByDisplayOrderAscIdAsc();

        assertThat(themes).isNotEmpty();
        EscapeTheme first = themes.get(0);
        assertThat(first.getDifficulty()).isBetween(1, 4);   // TINYINT ↔ int
        assertThat(first.getPlannedParts()).isPositive();

        List<ThemePart> parts = themePartRepository.findByThemeIds(List.of(first.getId()));
        assertThat(parts).extracting(ThemePart::getPartNo).isSorted().contains(1);
    }

    @Test
    void 서비스가_실제_DB_로_목록을_조립한다_공개_전_부는_내용을_비운다() {
        // 진행 기록이 없는 회원 id 로 (읽기만 한다)
        EscapeThemesResponse res = escapeThemeService.themes(-1L);

        assertThat(res.getFeaturedThemeId()).isNotNull();
        List<EscapePartResponse> parts = res.getThemes().get(0).getParts();
        assertThat(parts).isNotEmpty();
        parts.stream().filter(p -> p.getStatus() != PartStatus.OPEN).forEach(p -> {
            assertThat(p.getSubtitle()).isNull();
            assertThat(p.getDescription()).isNull();
            assertThat(p.getStages()).isEmpty();
        });
    }
}
