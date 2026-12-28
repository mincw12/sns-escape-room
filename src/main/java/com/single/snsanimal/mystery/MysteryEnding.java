package com.single.snsanimal.mystery;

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

/** 엔딩. optionId 가 있으면 그 사람을 지목했을 때만, 없으면 그 종류의 기본 엔딩 */
@Getter
@Entity
@Table(name = "mystery_ending")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MysteryEnding {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long caseId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EndingKind kind;

    private Long optionId;

    @Column(nullable = false, length = 50)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String body;

    public static MysteryEnding of(Long caseId, EndingKind kind, Long optionId, String title, String body) {
        MysteryEnding e = new MysteryEnding();
        e.caseId = caseId;
        e.kind = kind;
        e.optionId = optionId;
        e.title = title;
        e.body = body;
        return e;
    }

    /** 관리자가 내용을 다시 넣을 때 (같은 종류 · 지목한 사람) */
    public void update(String title, String body) {
        this.title = title;
        this.body = body;
    }
}
