package com.single.snsanimal.mystery;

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

import java.util.Arrays;
import java.util.List;

/** 머더 미스터리 사건 하나 (V18). 테마 하나에 사건 하나 */
@Getter
@Entity
@Table(name = "mystery_case")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MysteryCase extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long themeId;

    @Column(nullable = false, length = 100)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String intro;

    /** 현장 보고를 하는 사람 이름 */
    @Column(nullable = false, length = 30)
    private String reporterName;

    /** 그곳에 더 볼 게 없을 때의 보고 */
    @Column(nullable = false, length = 500)
    private String nothingLine;

    /** 공개 전에는 관리자 · 테스트 계정만 플레이 */
    @Column(nullable = false)
    private boolean released;

    public static MysteryCase of(Long themeId, String title, String intro, String reporterName, String nothingLine,
                                 boolean released) {
        MysteryCase c = new MysteryCase();
        c.themeId = themeId;
        c.title = title;
        c.intro = intro;
        c.reporterName = reporterName;
        c.nothingLine = nothingLine;
        c.released = released;
        return c;
    }

    /** 관리자가 사건 내용을 통째로 넣을 때 (단계 · 인물 · 단서 …는 AdminMysteryService 가 따로 넣는다) */
    public void updateInfo(String title, String intro, String reporterName, String nothingLine) {
        this.title = title;
        this.intro = intro;
        this.reporterName = reporterName;
        this.nothingLine = nothingLine;
    }

    /** 공개 · 비공개 (공개 전에는 관리자 · 테스트 계정만 플레이) */
    public void setReleased(boolean released) {
        this.released = released;
    }

    /** 시작 글을 문단(줄)으로 */
    public List<String> introLines() {
        return Arrays.stream(intro.split("\\R")).map(String::strip).filter(s -> !s.isEmpty()).toList();
    }
}
