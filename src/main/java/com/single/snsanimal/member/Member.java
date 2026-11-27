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
 * 방 진행 정보는 StageProgress, 비밀 질문은 MemberRecovery 에 있다.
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

    /** 마지막 로그인 (관리자 통계). 로그인한 적 없으면 null */
    private LocalDateTime lastLoginAt;

    private Member(String loginId, String email, String encodedPassword, String nickname) {
        this.loginId = loginId;
        this.email = email;
        this.password = encodedPassword;
        this.nickname = nickname;
        this.role = MemberRole.USER;
        this.status = MemberStatus.ACTIVE;
    }

    /** 신규 가입: 권한 USER, 상태 ACTIVE 로 바로 시작 (1단계 방 시작은 단계 진행 기능에서 처리) */
    public static Member signup(String loginId, String email, String encodedPassword, String nickname) {
        return new Member(loginId, email, encodedPassword, nickname);
    }

    public boolean isWithdrawn() {
        return status == MemberStatus.WITHDRAWN;
    }

    public boolean isAdmin() {
        return role == MemberRole.ADMIN;
    }

    public void recordLogin(LocalDateTime now) {
        this.lastLoginAt = now;
    }

    /** 비밀번호 재설정 (비밀 질문으로 본인 확인한 뒤). encodedPassword 는 BCrypt 값 */
    public void changePassword(String encodedPassword) {
        if (isWithdrawn()) {
            throw new IllegalStateException("탈퇴한 회원입니다: " + id);
        }
        this.password = encodedPassword;
    }

    /**
     * 탈퇴: 행은 지우지 않고(게시글·경험치 기록 FK 보존) 식별 정보만 바꾼다 (설계서 3.4).
     * 원래 아이디·이메일·닉네임은 호출 전에 WithdrawnMember 로 옮겨 둬야 한다.
     * 바뀐 값은 UNIQUE 제약을 지키도록 id 를 붙이고, 가입 규칙상 일반 회원이 만들 수 없는 형태다
     * (아이디에 _ 불가, "탈퇴회원" 은 금칙어, 이메일 도메인 withdrawn.local).
     */
    public void withdraw() {
        if (isWithdrawn()) {
            throw new IllegalStateException("이미 탈퇴한 회원입니다: " + id);
        }
        String withdrawnNickname = "탈퇴회원" + id;
        if (withdrawnNickname.length() > 10) {
            // nickname 컬럼이 VARCHAR(10) 이라 id 가 7자리(1,000,000)를 넘으면 들어가지 않는다
            throw new IllegalStateException("탈퇴 닉네임이 10자를 넘습니다: " + withdrawnNickname);
        }
        this.loginId = "deleted_" + id;
        this.email = "deleted_" + id + "@withdrawn.local";
        this.nickname = withdrawnNickname;
        this.password = null;
        this.status = MemberStatus.WITHDRAWN;
    }
}
