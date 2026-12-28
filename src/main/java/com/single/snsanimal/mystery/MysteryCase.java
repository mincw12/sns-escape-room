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

    /** 방탈출 테마의 몇 부인지 (V29, 열세 시 2부). 머더 미스터리 테마의 사건이면 null */
    private Integer partNo;

    /** 방탈출 테마의 부에 붙는 사건 (V29). 내용은 관리자가 넣고, 처음엔 비공개 · 1대1 대화 방식 */
    public static MysteryCase ofPart(Long themeId, int partNo, String title, String intro) {
        MysteryCase c = of(themeId, title, intro, "뮤즈", "별다른 게 없어요.", false);
        c.partNo = partNo;
        c.chatMode = true;
        return c;
    }

    public boolean isPartCase() {
        return partNo != null;
    }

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

    /** 1대1 대화 방식 (V28, PLAN.md 6-8): 인물마다 지금 물을 수 있는 질문 목록, 단계 진행 없음 */
    @Column(nullable = false)
    private boolean chatMode;

    /** 이 단서를 얻으면 의심 메모를 한 번 적는다 (V28). 없으면 의심 메모 없음 */
    private Long memoClueId;

    /** 엔딩 뒤 히든 문제 (V28). 없으면 히든 문제 없음 */
    @Column(length = 500)
    private String hiddenQuestion;

    /** 이 사건에서 더 쓰는 뮤즈어 그림 JSON [{id, svg}] (V31). 없으면 저장소 그림만 */
    @Column(columnDefinition = "TEXT")
    private String icons;

    public void updateIcons(String iconsJson) {
        this.icons = iconsJson;
    }

    /** 히든 문제의 허용 답 (비교는 AnswerNormalizer 로 정규화해서) */
    @jakarta.persistence.ElementCollection(fetch = jakarta.persistence.FetchType.EAGER)
    @jakarta.persistence.CollectionTable(name = "mystery_hidden_answer",
            joinColumns = @jakarta.persistence.JoinColumn(name = "case_id"))
    @Column(name = "answer", length = 100, nullable = false)
    private java.util.Set<String> hiddenAnswers = new java.util.LinkedHashSet<>();

    /** 관리자가 넣는 2부 방식 설정 (V28). memoClueId 는 단서를 넣은 뒤에 정한다 */
    public void updateChat(boolean chatMode, Long memoClueId, String hiddenQuestion, List<String> hiddenAnswers) {
        this.chatMode = chatMode;
        this.memoClueId = memoClueId;
        this.hiddenQuestion = hiddenQuestion;
        this.hiddenAnswers.clear();
        this.hiddenAnswers.addAll(hiddenAnswers);
    }

    public boolean hasHidden() {
        return hiddenQuestion != null && !hiddenAnswers.isEmpty();
    }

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
