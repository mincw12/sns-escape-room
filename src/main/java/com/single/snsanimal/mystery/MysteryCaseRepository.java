package com.single.snsanimal.mystery;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface MysteryCaseRepository extends JpaRepository<MysteryCase, Long> {

    Optional<MysteryCase> findByThemeId(Long themeId);

    List<MysteryCase> findByThemeIdIn(List<Long> themeIds);

    /** 사건이 속한 테마의 주소용 이름 (플레이 화면 표지 · 엔딩 장면 이미지 /img/{slug}.webp). escape 패키지에 기대지 않으려고 이름만 읽는다 */
    @Query("select t.slug from EscapeTheme t where t.id = :themeId")
    Optional<String> findThemeSlug(@Param("themeId") Long themeId);
}
