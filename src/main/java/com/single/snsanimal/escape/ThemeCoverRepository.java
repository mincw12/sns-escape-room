package com.single.snsanimal.escape;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public interface ThemeCoverRepository extends JpaRepository<ThemeCover, Long> {

    /** 표지가 있는 테마와 바꾼 때 (그림 바이트는 읽지 않는다 — 주소의 ?v= 로 캐시를 깬다) */
    @Query("select c.themeId as themeId, c.updatedAt as updatedAt from ThemeCover c")
    List<CoverStamp> findStamps();

    default Map<Long, String> coverUrls() {
        return findStamps().stream().collect(Collectors.toMap(CoverStamp::getThemeId,
                stamp -> "/api/escape/themes/" + stamp.getThemeId() + "/cover?v="
                        + stamp.getUpdatedAt().toEpochSecond(java.time.ZoneOffset.UTC)));
    }

    interface CoverStamp {
        Long getThemeId();

        LocalDateTime getUpdatedAt();
    }
}
