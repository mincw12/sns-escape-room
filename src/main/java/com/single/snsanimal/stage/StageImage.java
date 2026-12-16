package com.single.snsanimal.stage;

import jakarta.persistence.Basic;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 방 이미지 (방마다 3장까지, seq 순서로 문제 글 아래에 보여 준다). 이미지도 단서라서 공개 저장소에 두지 않고
 * 관리자 API 로 올려 DB 에 둔다. 목록은 {@link StageImageRepository#findInfos} 로 데이터 없이 읽는다.
 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StageImage {

    public static final int REWARD = 0;

    /** 한 방에 올릴 수 있는 장수 */
    public static final int MAX_PER_STAGE = 3;
    /** 한 장 크기 (MEDIUMBLOB 은 16MB 까지지만, 화면에서 빨리 뜨도록 작게 둔다) */
    public static final int MAX_BYTES = 2 * 1024 * 1024;
    public static final int MAX_ALT_LENGTH = 200;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "stage_id", nullable = false, updatable = false)
    private Stage stage;

    @Column(nullable = false)
    private int seq;

    @Column(name = "alt_text", nullable = false, length = MAX_ALT_LENGTH)
    private String altText;

    @Column(name = "content_type", nullable = false, length = 20)
    private String contentType;

    @Basic(fetch = FetchType.LAZY)
    @Column(nullable = false, columnDefinition = "MEDIUMBLOB")
    private byte[] data;

    @Column(columnDefinition = "MEDIUMBLOB")
    private byte[] thumbnail;

    private StageImage(Stage stage, int seq, String altText, ImageFormat format, byte[] data) {
        this.stage = stage;
        this.seq = seq;
        this.altText = altText;
        this.contentType = format.contentType();
        this.data = data;
        this.thumbnail = ImageProcessor.validateAndThumbnail(data, format, seq == REWARD);
    }

    public static StageImage of(Stage stage, int seq, String altText, ImageFormat format, byte[] data) {
        return new StageImage(stage, seq, altText, format, data);
    }
}
