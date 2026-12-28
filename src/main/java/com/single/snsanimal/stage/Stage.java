package com.single.snsanimal.stage;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 방(단계). 부(部)에 속하고, 부 안에서 stageNo 순서로 진행한다. 화면에는 'N단계'로만 보인다 (PLAN.md 5-1).
 * 방의 틀은 V4 시드로 만들고, 내용(문제·뮤즈의 말·진상)은 관리자 API 로 넣는다 — 원고는 공개 저장소에 두지 않는다.
 * 정답은 StageAnswer, 힌트는 StageHint, 예상 질문표는 ExpectedQuestion, 대화 대본은 StageDialogueLine 에 있다.
 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Stage {

    @Id
    private Long id;

    @Column(nullable = false)
    private int partNo;

    @Column(nullable = false)
    private int stageNo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StageType stageType;

    /** 플레이어에게 보이는 문제 글. 방에 들어온 사람에게만 내려준다 */
    @Column(nullable = false, columnDefinition = "TEXT")
    private String puzzle;

    /** 맞혀야 할 것 (예: "등대지기는 어디로 갔을까?") */
    @Column(length = 200)
    private String question;

    /**
     * 빈칸 정답 문장 (1부 작업 명세 1-4). 빈칸 자리는 {1}, {2} … — 정답 값은 없으므로 화면에 그대로 내려준다.
     * 있으면 빈칸마다 따로 내고 빈칸별 허용 표현(StageAnswer.blankNo)으로 판정한다. 없으면 정답 한 줄로 판정한다
     */
    @Column(length = AnswerTemplate.MAX_LENGTH)
    private String answerTemplate;

    /** 뮤즈의 말: 방에 들어왔을 때 */
    @Column(length = 1000)
    private String museIntro;

    /** 뮤즈의 말: 풀었을 때. 탈출 응답에만 담는다 */
    @Column(length = 1000)
    private String museSolved;

    /** 바다거북 스프의 진상. 판정관(AI 프롬프트)에 쓰고, 맞힌 정답 제출 응답에서만 공개한다 (방 조회·질문 응답에는 담지 않는다) */
    @Column(columnDefinition = "TEXT")
    private String truth;

    /**
     * 질문 자동완성 방인지 (PLAN.md 5-6, 1부 2단계 = 질문 연습 방). 켜져 있으면 예상 질문표의 열린 질문만
     * 자동완성으로 보여 주고 그 질문만 받는다. AI 를 쓰지 않고 하루 질문 제한도 없다
     */
    @Column(nullable = false)
    private boolean questionAutocomplete;

    /**
     * 석판에 새긴 해독할 글 (3·5단계 퍼즐, V14). 그림 토큰 형식은 {@link Inscription}. 없으면 null.
     * 맞혔을 때 보여 주는 해독문은 truth 칸을 같이 쓴다
     */
    @Column(columnDefinition = "TEXT")
    private String inscription;

    /**
     * 준비 중 (V16): 관리자가 콘텐츠를 바꾸면 저절로 켜지고, 방탈출 관리 화면에서 '공개'해야 꺼진다.
     * 켜져 있으면 일반 회원은 이 방을 풀 수 없다 ({@link RoomGate}). preparingSince = 준비 중이 된 시각
     */
    @Column(nullable = false)
    private boolean preparing;

    private java.time.LocalDateTime preparingSince;

    /**
     * 이 단계가 속한 방탈출 테마를 관리자가 숨겼는지 (V27, 읽기 전용 계산 칸). 숨긴 테마의 방은 준비 중처럼 일반 회원에게 막힌다 ({@link RoomGate})
     */
    @org.hibernate.annotations.Formula("(select coalesce(max(t.hidden), 0) from theme t join theme_part p on p.theme_id = t.id "
            + "where p.part_no = part_no and t.kind = 'ESCAPE')")
    private boolean themeHidden;

    /** 콘텐츠를 바꿨다: 준비 중으로 (이미 준비 중이면 시작 시각은 그대로) */
    public void markPreparing(java.time.LocalDateTime now) {
        if (!preparing) {
            this.preparing = true;
            this.preparingSince = now;
        }
    }

    /** 확인을 마쳤다: 공개 */
    public void publish() {
        this.preparing = false;
        this.preparingSince = null;
    }

    public boolean hasInscription() {
        return inscription != null;
    }

    /** 관리자: 해독할 글과 해독문 (퍼즐 방). 해독문은 맞힌 응답에서만 공개한다 */
    public void updateInscription(String inscription, String reading) {
        this.inscription = inscription;
        this.truth = reading;
    }

    public boolean isTurtleSoup() {
        return stageType == StageType.TURTLE_SOUP;
    }

    public boolean hasAnswerTemplate() {
        return answerTemplate != null;
    }

    /** 관리자: 빈칸 정답 문장 (null 이면 빈칸 정답을 쓰지 않는다) */
    public void updateAnswerTemplate(String answerTemplate) {
        this.answerTemplate = answerTemplate;
    }

    /** 관리자: 방 내용 바꾸기 */
    public void updateContent(String puzzle, String question, String museIntro, String museSolved) {
        this.puzzle = puzzle;
        this.question = question;
        this.museIntro = museIntro;
        this.museSolved = museSolved;
    }

    /** 관리자: 바다거북 스프 진상과 질문 자동완성 여부 */
    public void updateTurtleSoup(String truth, boolean questionAutocomplete) {
        this.truth = truth;
        this.questionAutocomplete = questionAutocomplete;
    }
}
