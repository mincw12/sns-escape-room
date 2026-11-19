package com.single.snsanimal.auth;

import com.single.snsanimal.global.entity.BaseTimeEntity;
import com.single.snsanimal.member.Member;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Locale;

/**
 * 아이디·비밀번호 찾기용 비밀 질문과 답 (가입 시 등록, member 와 1:1, PK = member_id).
 * 답은 정규화(공백 제거 + 소문자)한 뒤 BCrypt 로 해시해서 저장한다.
 * 찾기 API(이후 작업)에서 연속 5회 실패하면 30분 잠금.
 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MemberRecovery extends BaseTimeEntity {

    public static final int MAX_FAILED_COUNT = 5;

    @Id
    private Long memberId;

    @MapsId
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_id")
    private Member member;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private RecoveryQuestion question;

    @Column(nullable = false)
    private String answerHash;

    @Column(nullable = false)
    private int failedCount;

    private LocalDateTime lockedUntil;

    private MemberRecovery(Member member, RecoveryQuestion question, String answerHash) {
        this.member = member;
        this.question = question;
        this.answerHash = answerHash;
        this.failedCount = 0;
    }

    /** answerHash 는 normalizeAnswer() 결과를 BCrypt 로 해시한 값이어야 한다 */
    public static MemberRecovery create(Member member, RecoveryQuestion question, String answerHash) {
        return new MemberRecovery(member, question, answerHash);
    }

    /**
     * 답 정규화: 모든 공백 제거 + 소문자.
     * "서울 ", "서 울", "SEOUL" 같은 입력 차이로 본인이 틀리는 것을 막는다. 해시 전·비교 전 모두 이걸 거친다.
     */
    public static String normalizeAnswer(String rawAnswer) {
        return rawAnswer.replaceAll("\\s+", "").toLowerCase(Locale.ROOT);
    }
}
