package com.single.snsanimal.mystery;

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
 * 사건 그림 (V30, PLAN.md 6-8 ③). 그림 데이터는 그림을 내려줄 때만 읽는다 — 목록 · 판 화면은 MysteryImageMeta 로.
 * 다시 올리면 새 행 (id 가 바뀌어 주소의 ?v= 가 바뀐다)
 */
@Getter
@Entity
@Table(name = "mystery_image")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MysteryImage extends BaseCreatedEntity {

    public static final int MAX_BYTES = 2 * 1024 * 1024;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long caseId;

    @Column(name = "image_key", nullable = false, length = 30)
    private String imageKey;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private ImageReveal reveal;

    /** reveal = CLUE 일 때 단서의 content_key */
    @Column(length = 30)
    private String clueKey;

    @Column(nullable = false, length = 200)
    private String alt;

    /** 그림 위에 겹치는 글자 · 누르는 자리 (JSON, MysteryImageOverlay 목록) */
    @Column(columnDefinition = "TEXT")
    private String overlays;

    @Column(nullable = false, length = 20)
    private String contentType;

    @Column(nullable = false, columnDefinition = "MEDIUMBLOB")
    private byte[] data;

    public static MysteryImage of(Long caseId, String imageKey, ImageReveal reveal, String clueKey, String alt,
                                  String overlays, String contentType, byte[] data) {
        MysteryImage i = new MysteryImage();
        i.caseId = caseId;
        i.imageKey = imageKey;
        i.reveal = reveal;
        i.clueKey = clueKey;
        i.alt = alt;
        i.overlays = overlays;
        i.contentType = contentType;
        i.data = data;
        return i;
    }
}
