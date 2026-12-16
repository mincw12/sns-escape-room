package com.single.snsanimal.escape;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.Objects;

/**
 * 테마의 부 하나: 이름표 · 소개 · 공개 여부. 방(단계)은 stage 표에 있다 (같은 part_no).
 * 공개 전(released = false)에는 이름표와 소개를 화면에 내려보내지 않는다 (스포일러 방지)
 */
@Getter
@Entity
@Table(name = "theme_part")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ThemePart {

    @EmbeddedId
    private Key id;

    @Column(length = 30)
    private String subtitle;

    @Column(length = 300)
    private String description;

    @Column(nullable = false)
    private boolean released;

    private ThemePart(Long themeId, int partNo, String subtitle, String description, boolean released) {
        this.id = new Key(themeId, partNo);
        this.subtitle = subtitle;
        this.description = description;
        this.released = released;
    }

    /** 테스트 · 관리자 기능용 */
    public static ThemePart of(Long themeId, int partNo, String subtitle, String description, boolean released) {
        return new ThemePart(themeId, partNo, subtitle, description, released);
    }

    /** 관리자 테마 관리: 이름표 · 소개 · 공개 */
    public void update(String subtitle, String description, boolean released) {
        this.subtitle = subtitle;
        this.description = description;
        this.released = released;
    }

    /** (테마, 부 번호) 키 */
    public static Key key(Long themeId, int partNo) {
        return new Key(themeId, partNo);
    }

    public Long getThemeId() {
        return id.themeId;
    }

    public int getPartNo() {
        return id.partNo;
    }

    /** (테마, 부 번호) */
    @Embeddable
    @NoArgsConstructor(access = AccessLevel.PROTECTED)
    public static class Key implements Serializable {

        @Column(name = "theme_id")
        private Long themeId;

        @Column(name = "part_no")
        private int partNo;

        Key(Long themeId, int partNo) {
            this.themeId = themeId;
            this.partNo = partNo;
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Key k && Objects.equals(themeId, k.themeId) && partNo == k.partNo;
        }

        @Override
        public int hashCode() {
            return Objects.hash(themeId, partNo);
        }
    }
}
