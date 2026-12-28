package com.single.snsanimal.escape;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface ThemePartRepository extends JpaRepository<ThemePart, ThemePart.Key> {

    /** 여러 테마의 부를 한 번에 (테마, 부 번호 순) — 테마마다 따로 읽지 않는다 */
    @Query("select p from ThemePart p where p.id.themeId in :themeIds order by p.id.themeId, p.id.partNo")
    List<ThemePart> findByThemeIds(@Param("themeIds") Collection<Long> themeIds);

    /** 방탈출 테마 중 그 부가 있는 테마 id (단계 → 테마 잇기: 방은 부 번호로 테마에 붙는다) */
    @Query("""
            select p.id.themeId from ThemePart p, EscapeTheme t
            where t.id = p.id.themeId and t.kind = com.single.snsanimal.escape.ThemeKind.ESCAPE and p.id.partNo = :partNo
            order by p.id.themeId
            """)
    List<Long> findEscapeThemeIds(@Param("partNo") int partNo);
}
