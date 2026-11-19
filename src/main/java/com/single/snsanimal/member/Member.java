package com.single.snsanimal.member;

import com.single.snsanimal.global.entity.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 계정 (로그인·권한·상태).
 * 게임 정보(메인 동물, 경험치, 자기소개)는 MemberProfile, 비밀 질문은 MemberRecovery 에 있다.
 * 여기에는 그 필드들을 두지 않는다 — 양방향 1:1은 지연 로딩이 안 되는 문제가 있어서 저쪽 → Member 단방향만 둔다.
 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED) // JPA 용 기본 생성자. 외부에서는 signup() 으로만 생성
public class Member extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 소문자로 저장. 탈퇴 시 deleted_{id} */
    @Column(nullable = false, unique = true, length = 20)
    private String loginId;

    /** 가입 시 인증 완료한 이메일 (소문자). 탈퇴 시 deleted_{id}@withdrawn.local */
    @Column(nullable = false, unique = true, length = 100)
    private String email;

    /** BCrypt 해시. 탈퇴 시 null */
    private String password;

    /** 탈퇴 시 탈퇴회원{id} */
    @Column(nullable = false, unique = true, length = 10)
    private String nickname;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MemberRole role;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MemberStatus status;

    /** 닉네임 30일 1회 변경 체크. 가입 시 null */
    private LocalDateTime nicknameChangedAt;

    private Member(String loginId, String email, String encodedPassword, String nickname) {
        this.loginId = loginId;
        this.email = email;
        this.password = encodedPassword;
        this.nickname = nickname;
        this.role = MemberRole.USER;
        this.status = MemberStatus.ONBOARDING;
    }

    /** 신규 가입: 권한 USER, 상태 ONBOARDING(성향 테스트 전)으로 시작 */
    public static Member signup(String loginId, String email, String encodedPassword, String nickname) {
        return new Member(loginId, email, encodedPassword, nickname);
    }

    /** 성향 테스트에서 메인 동물을 고른 순간 ONBOARDING → ACTIVE */
    public void activate() {
        if (status != MemberStatus.ONBOARDING) {
            throw new IllegalStateException("ONBOARDING 회원만 활성화할 수 있습니다: " + status);
        }
        this.status = MemberStatus.ACTIVE;
    }

    public boolean isOnboarding() {
        return status == MemberStatus.ONBOARDING;
    }
}
