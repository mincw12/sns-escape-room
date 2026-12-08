package com.single.snsanimal.escape;

import com.single.snsanimal.global.entity.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * 방탈출 목록에 보이는 테마 (PLAN.md 6-4). 지금은 '열세 시' 하나 (V13 시드).
 * 부(1부 · 2부 …)의 방은 stage 표에 있고 부 번호로 잇는다 — 테마의 부 이름표 · 공개 여부는 ThemePart
 */
@Getter
@Entity
@Table(name = "theme")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class EscapeTheme extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 50)
    private String slug;

    @Column(nullable = false, length = 100)
    private String title;

    @Column(nullable = false, length = 50)
    private String genre;

    /** 1~4 (★ 개수). DB 칸은 TINYINT (V13) — ddl-auto=validate 가 INTEGER 를 기대하지 않게 형을 알려 준다 */
    @JdbcTypeCode(SqlTypes.TINYINT)
    @Column(nullable = false)
    private int difficulty;

    @Column(nullable = false, length = 300)
    private String description;

    /** 몇 부작으로 계획했는지 */
    @Column(nullable = false)
    private int plannedParts;

    /** 목록 맨 위 큰 자리 */
    @Column(nullable = false)
    private boolean featured;

    @Column(nullable = false)
    private int displayOrder;
}
