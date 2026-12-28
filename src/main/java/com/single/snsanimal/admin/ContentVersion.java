package com.single.snsanimal.admin;

import com.single.snsanimal.global.entity.BaseCreatedEntity;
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

/**
 * 콘텐츠 버전 (V27): 관리자가 넣은 JSON 을 넣을 때마다 남긴다 (목록 · 되돌리기). 정답이 들어 있어 관리자 API 로만 읽는다.
 * 고치지 않는 기록이다
 */
@Getter
@Entity
@Table(name = "content_version")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ContentVersion extends BaseCreatedEntity {

    public static final int NOTE_MAX_LENGTH = 30;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, updatable = false)
    private Long themeId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10, updatable = false)
    private ContentTarget target;

    @Column(nullable = false, updatable = false)
    private Long targetId;

    @Column(nullable = false, updatable = false, columnDefinition = "LONGTEXT")
    private String content;

    @Column(nullable = false, updatable = false)
    private Long adminId;

    @Column(nullable = false, length = NOTE_MAX_LENGTH, updatable = false)
    private String note;

    public static ContentVersion of(Long themeId, ContentTarget target, Long targetId, String content, Long adminId,
                                    String note) {
        ContentVersion v = new ContentVersion();
        v.themeId = themeId;
        v.target = target;
        v.targetId = targetId;
        v.content = content;
        v.adminId = adminId;
        v.note = note;
        return v;
    }
}
