package com.single.snsanimal.member;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 형식 검사(DTO Bean Validation)로는 못 하는 회원가입 규칙 검사 (설계서 3.1).
 * 금칙어 목록은 1단계에서는 코드에 둔다. 운영 중 추가가 잦아지면 DB 테이블로 옮긴다.
 */
@Component
public class SignupPolicy {

    /** 아이디 예약어 (정확히 일치하면 금지) */
    private static final Set<String> RESERVED_LOGIN_IDS = Set.of(
            "admin", "administrator", "root", "system", "manager", "operator",
            "master", "support", "official", "snsanimal", "guest", "test"
    );

    /**
     * 닉네임·자기소개 금칙어 (포함되면 금지, 대소문자 무시).
     * "탈퇴회원" 은 탈퇴 시 바꾸는 닉네임(탈퇴회원{id})과 겹치지 않게 하려고 넣었다.
     * 너무 짧은 영문(예: gm)은 정상 닉네임까지 막으므로 넣지 않는다.
     */
    private static final List<String> BANNED_WORDS = List.of(
            // 운영자 사칭
            "운영자", "관리자", "운영진", "어드민", "admin", "공식",
            // 시스템 예약
            "탈퇴회원",
            // 욕설 (기본 목록, 필요 시 추가)
            "시발", "씨발", "병신", "개새끼", "좆", "존나", "미친놈", "fuck", "shit"
    );

    public boolean isReservedLoginId(String normalizedLoginId) {
        return RESERVED_LOGIN_IDS.contains(normalizedLoginId);
    }

    public boolean containsBannedWord(String text) {
        String lower = text.toLowerCase(Locale.ROOT);
        return BANNED_WORDS.stream().anyMatch(lower::contains);
    }

    /** 비밀번호에 아이디가 들어 있는지 (대소문자 무시) */
    public boolean passwordContainsLoginId(String rawPassword, String normalizedLoginId) {
        return rawPassword.toLowerCase(Locale.ROOT).contains(normalizedLoginId);
    }

    /** 아이디는 소문자로 통일해서 저장·비교한다 */
    public String normalizeLoginId(String loginId) {
        return loginId.trim().toLowerCase(Locale.ROOT);
    }

    /** 이메일도 소문자로 통일 (User@Test.com 과 user@test.com 중복 가입 방지) */
    public String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
