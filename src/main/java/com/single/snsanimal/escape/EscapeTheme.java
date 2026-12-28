package com.single.snsanimal.escape;

import com.single.snsanimal.global.entity.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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

    /** 방탈출 / 머더 미스터리 (V18). 머더 미스터리 테마는 부 대신 사건(mystery_case) 하나 */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ThemeKind kind = ThemeKind.ESCAPE;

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

    /** 관리자가 숨긴 테마 (V27): 방탈출 목록 · 채팅방에서 빠지고 플레이 · 입장이 막힌다. 관리자 · 테스트 계정은 보인다 */
    @Column(nullable = false)
    private boolean hidden;

    /** 새 테마 (관리자). 대표는 아니고, 머더 미스터리는 부 대신 사건 하나라 몇 부작 = 1 */
    public static EscapeTheme create(String slug, ThemeKind kind, String title, String genre, int difficulty,
                                     String description, int plannedParts, int displayOrder) {
        EscapeTheme t = new EscapeTheme();
        t.slug = slug;
        t.kind = kind;
        t.title = title;
        t.genre = genre;
        t.difficulty = difficulty;
        t.description = description;
        t.plannedParts = plannedParts;
        t.displayOrder = displayOrder;
        return t;
    }

    /** 관리자 테마 관리 (/admin/themes). 값 검사는 요청 DTO 와 AdminThemeService 가 한다 */
    public void update(String title, String genre, int difficulty, String description, int plannedParts,
                       boolean featured, int displayOrder) {
        this.title = title;
        this.genre = genre;
        this.difficulty = difficulty;
        this.description = description;
        this.plannedParts = plannedParts;
        this.featured = featured;
        this.displayOrder = displayOrder;
    }

    /** 다른 테마를 대표로 정할 때 */
    public void setHidden(boolean hidden) {
        this.hidden = hidden;
    }

    public void unfeature() {
        this.featured = false;
    }
}
