package com.single.snsanimal.member;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 탈퇴한 회원의 원래 아이디·이메일·닉네임 보관. 보관 중에는 같은 값으로 가입할 수 없다.
 * 30일이 지나면 관리자가 목록을 보고 직접 삭제한다 (자동 삭제 배치 없음).
 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class WithdrawnMember {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", nullable = false, unique = true, updatable = false)
    private Member member;

    @Column(nullable = false, unique = true, length = 20, updatable = false)
    private String loginId;

    @Column(nullable = false, unique = true, length = 100, updatable = false)
    private String email;

    @Column(nullable = false, unique = true, length = 10, updatable = false)
    private String nickname;

    @Column(nullable = false, updatable = false)
    private LocalDateTime withdrawnAt;
}
