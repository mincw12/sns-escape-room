package com.single.snsanimal.mystery;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface MysteryCaseRepository extends JpaRepository<MysteryCase, Long> {

    /** 머더 미스터리 테마의 사건 (테마에 하나). 방탈출 테마의 부에 붙은 사건(V29)은 빼고 */
    Optional<MysteryCase> findByThemeIdAndPartNoIsNull(Long themeId);

    /** 머더 미스터리 테마들의 사건 (부에 붙은 사건은 빼고) */
    List<MysteryCase> findByThemeIdInAndPartNoIsNull(List<Long> themeIds);

    /** 방탈출 테마의 그 부에 붙은 사건 (V29) */
    Optional<MysteryCase> findByThemeIdAndPartNo(Long themeId, Integer partNo);

    /** 방탈출 테마들의 부에 붙은 사건 전부 (V29) */
    List<MysteryCase> findByThemeIdInAndPartNoIsNotNull(List<Long> themeIds);

    /** 사건이 속한 테마의 주소용 이름 (플레이 화면 표지 · 엔딩 장면 이미지 /img/{slug}.webp). escape 패키지에 기대지 않으려고 이름만 읽는다 */
    @Query("select t.slug from EscapeTheme t where t.id = :themeId")
    Optional<String> findThemeSlug(@Param("themeId") Long themeId);
}
