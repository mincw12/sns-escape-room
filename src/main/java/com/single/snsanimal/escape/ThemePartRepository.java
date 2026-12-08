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
}
