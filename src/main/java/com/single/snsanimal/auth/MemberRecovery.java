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

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Locale;

/**
 * 아이디·비밀번호 찾기용 비밀 질문과 답 (가입 시 등록, member 와 1:1, PK = member_id).
 * 답은 정규화(공백 제거 + 소문자)한 뒤 BCrypt 로 해시해서 저장한다.
 * 찾기(AccountRecoveryService)에서 답을 연속 5번 틀리면 30분 잠금. 아이디 찾기·비밀번호 찾기가 같은 횟수를 쓴다.
 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MemberRecovery extends BaseTimeEntity {

    public static final int MAX_FAILED_COUNT = 5;
    public static final Duration LOCK_DURATION = Duration.ofMinutes(30);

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

    /** 30분 잠금 중인지. 잠금이 끝나면 다시 5번 기회가 생긴다 (잠글 때 횟수를 0으로 돌려 둔다) */
    public boolean isLocked(LocalDateTime now) {
        return lockedUntil != null && now.isBefore(lockedUntil);
    }

    /** 답이 틀렸을 때. 5번째면 30분 잠그고 true */
    public boolean recordFailure(LocalDateTime now) {
        failedCount++;
        if (failedCount >= MAX_FAILED_COUNT) {
            failedCount = 0;
            lockedUntil = now.plus(LOCK_DURATION);
            return true;
        }
        return false;
    }

    /** 답이 맞았을 때: 연속 실패 횟수를 지운다 */
    public void recordSuccess() {
        failedCount = 0;
        lockedUntil = null;
    }
}
