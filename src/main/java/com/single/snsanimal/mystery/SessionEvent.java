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
 * 한 판에서 한 행동 (V18). 한 번 쓰고 고치지 않는다. 가진 단서 · 대화 · 수첩 · 추리 결과는 모두 이 기록으로 되살린다.
 * - REPORT    : location 을 살핌. gainedClueId = 찾은 단서 (없으면 볼 게 없었다)
 * - QUESTION  : npcId 에게 questionId 를 물음. dialogueId = 인물의 말 (없으면 기본 말)
 * - EVIDENCE  : npcId 에게 clueId 또는 수첩 메모(refEventId = NOTE 행동)를 보여 줌. dialogueId 는 위와 같다
 * - NOTE      : 대화(refEventId = QUESTION · EVIDENCE 행동)를 수첩에 적음. gainedClueId = 그 말로 생긴 단서 (화면에는 알리지 않는다)
 * - DEDUCTION : stageNo 단계에 추리를 냄. answer = 고른 것과 증거, correct = 맞혔는지
 */
@Getter
@Entity
@Table(name = "session_event")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SessionEvent extends BaseCreatedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long sessionId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EventKind kind;

    @Column(nullable = false)
    private int stageNo;

    private Long npcId;

    private Long questionId;

    @Column(length = 50)
    private String location;

    private Long clueId;

    private Long refEventId;

    private Long dialogueId;

    private Long gainedClueId;

    @Column(length = 500)
    private String answer;

    private Boolean correct;

    private static SessionEvent of(Long sessionId, EventKind kind, int stageNo) {
        SessionEvent e = new SessionEvent();
        e.sessionId = sessionId;
        e.kind = kind;
        e.stageNo = stageNo;
        return e;
    }

    static SessionEvent report(Long sessionId, int stageNo, String location, Long foundClueId) {
        SessionEvent e = of(sessionId, EventKind.REPORT, stageNo);
        e.location = location;
        e.gainedClueId = foundClueId;
        return e;
    }

    static SessionEvent question(Long sessionId, int stageNo, Long npcId, Long questionId, Long dialogueId) {
        SessionEvent e = of(sessionId, EventKind.QUESTION, stageNo);
        e.npcId = npcId;
        e.questionId = questionId;
        e.dialogueId = dialogueId;
        return e;
    }

    static SessionEvent evidence(Long sessionId, int stageNo, Long npcId, Long clueId, Long noteEventId, Long dialogueId) {
        SessionEvent e = of(sessionId, EventKind.EVIDENCE, stageNo);
        e.npcId = npcId;
        e.clueId = clueId;
        e.refEventId = noteEventId;
        e.dialogueId = dialogueId;
        return e;
    }

    static SessionEvent note(Long sessionId, int stageNo, Long talkEventId, Long gainedClueId) {
        SessionEvent e = of(sessionId, EventKind.NOTE, stageNo);
        e.refEventId = talkEventId;
        e.gainedClueId = gainedClueId;
        return e;
    }

    static SessionEvent deduction(Long sessionId, int stageNo, String answer, boolean correct) {
        SessionEvent e = of(sessionId, EventKind.DEDUCTION, stageNo);
        e.answer = answer;
        e.correct = correct;
        return e;
    }

    /**
     * 다른 판으로 옮긴 같은 행동 ('마지막 단계부터 다시'). refEventId 는 옮긴 판의 행동 id 로 바꿔 넣는다.
     * 단계 · 대사 · 얻은 단서 · 추리 결과는 그대로
     */
    SessionEvent copyTo(Long newSessionId, Long newRefEventId) {
        SessionEvent e = of(newSessionId, kind, stageNo);
        e.npcId = npcId;
        e.questionId = questionId;
        e.location = location;
        e.clueId = clueId;
        e.refEventId = newRefEventId;
        e.dialogueId = dialogueId;
        e.gainedClueId = gainedClueId;
        e.answer = answer;
        e.correct = correct;
        return e;
    }

    /** 인물과 나눈 대화인지 (수첩에 적을 수 있는 행동) */
    boolean isTalk() {
        return kind == EventKind.QUESTION || kind == EventKind.EVIDENCE;
    }
}
