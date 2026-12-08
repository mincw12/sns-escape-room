package com.single.snsanimal.escape;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface EscapeThemeRepository extends JpaRepository<EscapeTheme, Long> {

    /** 목록 순서 */
    List<EscapeTheme> findAllByOrderByDisplayOrderAscIdAsc();
}
