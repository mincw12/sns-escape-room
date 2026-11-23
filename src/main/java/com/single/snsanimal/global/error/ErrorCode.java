package com.single.snsanimal.global.error;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum ErrorCode {

    // 공통
    INVALID_INPUT(HttpStatus.BAD_REQUEST, "COMMON_001", "입력값이 올바르지 않습니다."),

    // 회원
    DUPLICATE_LOGIN_ID(HttpStatus.CONFLICT, "MEMBER_001", "이미 사용 중인 아이디입니다."),
    DUPLICATE_NICKNAME(HttpStatus.CONFLICT, "MEMBER_002", "이미 사용 중인 닉네임입니다."),
    PASSWORD_CONFIRM_MISMATCH(HttpStatus.BAD_REQUEST, "MEMBER_003", "비밀번호 확인이 일치하지 않습니다."),
    RESERVED_LOGIN_ID(HttpStatus.BAD_REQUEST, "MEMBER_004", "사용할 수 없는 아이디입니다."),
    PASSWORD_CONTAINS_LOGIN_ID(HttpStatus.BAD_REQUEST, "MEMBER_005", "비밀번호에 아이디를 포함할 수 없습니다."),
    BANNED_NICKNAME(HttpStatus.BAD_REQUEST, "MEMBER_006", "사용할 수 없는 단어가 포함된 닉네임입니다."),
    DUPLICATE_EMAIL(HttpStatus.CONFLICT, "MEMBER_007", "이미 사용 중인 이메일입니다."),
    PASSWORD_MISMATCH(HttpStatus.BAD_REQUEST, "MEMBER_008", "비밀번호가 일치하지 않습니다."),

    // 게시판
    BOARD_ACCESS_DENIED(HttpStatus.FORBIDDEN, "BOARD_001", "내 동물의 게시판에만 들어갈 수 있어요."),
    POST_NOT_FOUND(HttpStatus.NOT_FOUND, "BOARD_002", "글을 찾을 수 없습니다."),
    COMMENT_NOT_FOUND(HttpStatus.NOT_FOUND, "BOARD_003", "댓글을 찾을 수 없습니다."),
    NOT_AUTHOR(HttpStatus.FORBIDDEN, "BOARD_004", "본인이 작성한 글·댓글만 수정하거나 삭제할 수 있습니다."),

    // 관리자
    RETENTION_NOT_PASSED(HttpStatus.BAD_REQUEST, "ADMIN_001", "보관 기간(30일)이 지나지 않은 항목은 삭제할 수 없습니다."),

    // 이메일 인증 (가입 전용)
    VERIFICATION_NOT_FOUND(HttpStatus.BAD_REQUEST, "EMAIL_001", "인증번호를 먼저 요청해주세요."),
    VERIFICATION_EXPIRED(HttpStatus.BAD_REQUEST, "EMAIL_002", "인증번호가 만료되었습니다. 다시 요청해주세요."),
    VERIFICATION_CODE_MISMATCH(HttpStatus.BAD_REQUEST, "EMAIL_003", "인증번호가 일치하지 않습니다."),
    VERIFICATION_ATTEMPTS_EXCEEDED(HttpStatus.BAD_REQUEST, "EMAIL_004", "인증 시도 횟수를 초과했습니다. 인증번호를 다시 요청해주세요."),
    EMAIL_NOT_VERIFIED(HttpStatus.BAD_REQUEST, "EMAIL_005", "이메일 인증이 필요합니다."),

    // 로그인 · 토큰
    LOGIN_FAILED(HttpStatus.UNAUTHORIZED, "AUTH_001", "아이디 또는 비밀번호가 일치하지 않습니다."),
    EXPIRED_TOKEN(HttpStatus.UNAUTHORIZED, "AUTH_002", "로그인이 만료되었습니다."),
    INVALID_TOKEN(HttpStatus.UNAUTHORIZED, "AUTH_003", "유효하지 않은 토큰입니다."),
    LOGIN_REQUIRED(HttpStatus.UNAUTHORIZED, "AUTH_004", "로그인이 필요합니다."),
    INVALID_REFRESH_TOKEN(HttpStatus.UNAUTHORIZED, "AUTH_005", "로그인 정보가 만료되었습니다. 다시 로그인해주세요."),
    ACCESS_DENIED(HttpStatus.FORBIDDEN, "AUTH_006", "접근 권한이 없습니다."),

    // 성향 테스트
    ANIMAL_TEST_REQUIRED(HttpStatus.FORBIDDEN, "ANIMAL_001", "성향 테스트를 먼저 완료해주세요."),
    TEST_ALREADY_SUBMITTED(HttpStatus.CONFLICT, "ANIMAL_002", "이미 답변을 제출한 테스트입니다."),
    CHOICE_ALREADY_MADE(HttpStatus.CONFLICT, "ANIMAL_003", "이미 동물을 선택한 테스트입니다."),
    INVALID_TEST_ANSWERS(HttpStatus.BAD_REQUEST, "ANIMAL_004", "출제된 모든 문항에 한 번씩 답해주세요."),
    TEST_ATTEMPT_NOT_FOUND(HttpStatus.NOT_FOUND, "ANIMAL_005", "테스트를 찾을 수 없습니다."),
    TEST_NOT_SUBMITTED(HttpStatus.BAD_REQUEST, "ANIMAL_006", "답변을 먼저 제출해주세요."),
    NOT_A_CANDIDATE(HttpStatus.BAD_REQUEST, "ANIMAL_007", "결과로 나온 두 동물 중에서 선택해주세요.");

    private final HttpStatus status;
    private final String code;
    private final String message;
}
