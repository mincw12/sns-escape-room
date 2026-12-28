package com.single.snsanimal.escape;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 테마 표지 그림 (V27, 테마에 하나). 관리자가 올리고 방탈출 목록이 보여 준다 (없으면 기본 그림).
 * 형식은 파일 앞부분으로 판별한 PNG · JPEG · WebP 만, 2MB 까지
 */
@Getter
@Entity
@Table(name = "theme_cover")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ThemeCover {

    public static final int MAX_BYTES = 2 * 1024 * 1024;

    @Id
    private Long themeId;

    @Column(nullable = false, length = 20)
    private String contentType;

    @Column(nullable = false, columnDefinition = "MEDIUMBLOB")
    private byte[] data;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    public static ThemeCover of(Long themeId, String contentType, byte[] data, LocalDateTime now) {
        ThemeCover c = new ThemeCover();
        c.themeId = themeId;
        c.replace(contentType, data, now);
        return c;
    }

    public void replace(String contentType, byte[] data, LocalDateTime now) {
        this.contentType = contentType;
        this.data = data;
        this.updatedAt = now;
    }
}
