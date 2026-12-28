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
    BOARD_ACCESS_DENIED(HttpStatus.FORBIDDEN, "BOARD_001", "지금 있는 방의 게시판에만 들어갈 수 있어요."),
    POST_NOT_FOUND(HttpStatus.NOT_FOUND, "BOARD_002", "글을 찾을 수 없습니다."),
    COMMENT_NOT_FOUND(HttpStatus.NOT_FOUND, "BOARD_003", "댓글을 찾을 수 없습니다."),
    NOT_AUTHOR(HttpStatus.FORBIDDEN, "BOARD_004", "본인이 작성한 글·댓글만 수정하거나 삭제할 수 있습니다."),
    SNS_LOCKED(HttpStatus.FORBIDDEN, "BOARD_005", "1단계(튜토리얼)를 깨면 게시판이 열려요."),
    // 어떤 단어에 걸렸는지는 알리지 않는다 (전체 게시판에서 다른 방 정답이 드러나므로)
    SPOILER_BLOCKED(HttpStatus.BAD_REQUEST, "BOARD_006", "정답이 들어 있는 것 같아요. 다른 사람의 재미를 위해 다른 말로 써 주세요."),
    WRITE_BANNED(HttpStatus.FORBIDDEN, "BOARD_007", "관리자 제재로 지금은 글과 댓글을 쓸 수 없어요."),
    TITLE_REQUIRED(HttpStatus.BAD_REQUEST, "BOARD_008", "제목을 입력해주세요."),

    // 방탈출
    NO_ROOM_IN_PROGRESS(HttpStatus.NOT_FOUND, "ROOM_001", "지금 진행 중인 방이 없어요."),
    ANSWER_NOT_READY(HttpStatus.CONFLICT, "ROOM_002", "아직 이 방의 정답이 준비되지 않았어요. 나중에 다시 시도해주세요."),
    ATTEMPTS_EXCEEDED(HttpStatus.TOO_MANY_REQUESTS, "ROOM_003", "시도 횟수를 모두 썼어요. 초기화 시각 이후에 다시 제출해주세요."),
    NOT_TURTLE_SOUP(HttpStatus.BAD_REQUEST, "ROOM_004", "이 방에서는 질문할 수 없어요."),
    JUDGE_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "ROOM_005", "예 또는 아니요로 답할 수 있게 다시 물어 주세요."),
    QUESTION_LIMIT_EXCEEDED(HttpStatus.TOO_MANY_REQUESTS, "ROOM_010", "오늘은 이 방에서 질문을 모두 썼어요. 내일 다시 물어봐 주세요."),
    QUESTION_NOT_AVAILABLE(HttpStatus.BAD_REQUEST, "ROOM_011", "이 방에서는 자동완성으로 뜨는 질문만 할 수 있어요. 질문칸에 글자를 쳐서 골라 주세요."),
    IMAGE_NOT_FOUND(HttpStatus.NOT_FOUND, "ROOM_012", "이 방에 그 이미지가 없어요."),
    ITEM_IMAGE_NOT_FOUND(HttpStatus.NOT_FOUND, "ROOM_013", "보관함에 그 그림이 없어요."),
    ROOM_PREPARING(HttpStatus.SERVICE_UNAVAILABLE, "ROOM_014", "지금 이 방을 고치고 있어요. 준비가 끝나면 다시 열려요."),
    ACHIEVEMENT_NOT_EARNED(HttpStatus.BAD_REQUEST, "ACHIEVEMENT_001", "얻은 업적만 칭호로 쓸 수 있어요."),
    NO_MORE_HINTS(HttpStatus.CONFLICT, "ROOM_006", "더 열 수 있는 힌트가 없어요."),
    NO_DIALOGUE(HttpStatus.NOT_FOUND, "ROOM_007", "이 방에는 뮤즈와의 대화가 없어요."),
    DIALOGUE_FINISHED(HttpStatus.CONFLICT, "ROOM_008", "대화가 이미 끝났어요."),
    TUTORIAL_NOT_FINISHED(HttpStatus.CONFLICT, "ROOM_009", "뮤즈와의 대화를 먼저 끝까지 나눠 주세요."),

    // 머더 미스터리 (PLAN.md 6-5)
    MYSTERY_CASE_NOT_FOUND(HttpStatus.NOT_FOUND, "MYSTERY_001", "사건을 찾을 수 없어요."),
    MYSTERY_NOT_READY(HttpStatus.CONFLICT, "MYSTERY_002", "아직 이 사건이 준비되지 않았어요."),
    MYSTERY_SESSION_NOT_FOUND(HttpStatus.NOT_FOUND, "MYSTERY_003", "진행 기록을 찾을 수 없어요."),
    MYSTERY_SESSION_FINISHED(HttpStatus.CONFLICT, "MYSTERY_004", "이미 끝난 사건이에요. 처음부터 다시 시작할 수 있어요."),
    MYSTERY_TARGET_NOT_AVAILABLE(HttpStatus.BAD_REQUEST, "MYSTERY_005", "지금은 할 수 없는 행동이에요."),
    MYSTERY_INVALID_DEDUCTION(HttpStatus.BAD_REQUEST, "MYSTERY_006", "추리 형식이 올바르지 않아요. 고를 것과 증거 수를 확인해 주세요."),
    MYSTERY_ALREADY_NOTED(HttpStatus.CONFLICT, "MYSTERY_007", "이미 수첩에 적은 말이에요."),
    MYSTERY_RETRY_NOT_AVAILABLE(HttpStatus.CONFLICT, "MYSTERY_008", "마지막 추리는 증거 부족일 때 한 번만 다시 할 수 있어요."),
    MYSTERY_FINAL_START_LOCKED(HttpStatus.CONFLICT, "MYSTERY_009", "진실 엔딩을 본 뒤에 마지막 단계부터 다시 할 수 있어요."),
    MYSTERY_ACCUSATION_LOCKED(HttpStatus.CONFLICT, "MYSTERY_010", "아직 지목할 때가 아니에요. 이야기를 더 들어 보세요."),
    MYSTERY_ACCUSATION_LIMIT(HttpStatus.CONFLICT, "MYSTERY_011", "오늘은 더 지목할 수 없어요. 내일 다시 할 수 있어요."),
    MYSTERY_HIDDEN_LOCKED(HttpStatus.CONFLICT, "MYSTERY_012", "지금은 할 수 없어요."),

    // 퍼즐 테마 (PLAN.md 6-6)
    PUZZLE_SET_NOT_FOUND(HttpStatus.NOT_FOUND, "PUZZLE_001", "퍼즐을 찾을 수 없어요."),
    PUZZLE_STAGE_LOCKED(HttpStatus.CONFLICT, "PUZZLE_002", "지금 풀고 있는 단계가 아니에요."),
    PUZZLE_INVALID_ANSWER(HttpStatus.BAD_REQUEST, "PUZZLE_003", "답의 형식이 올바르지 않아요."),
    PUZZLE_ROUND_OVER(HttpStatus.CONFLICT, "PUZZLE_004", "이 문제의 기회를 다 썼어요. 새 문제로 다시 도전해 주세요."),
    PUZZLE_ROUND_ACTIVE(HttpStatus.CONFLICT, "PUZZLE_005", "아직 풀고 있는 문제가 있어요."),
    PUZZLE_NOT_READY(HttpStatus.CONFLICT, "PUZZLE_006", "아직 이 퍼즐이 준비되지 않았어요."),

    // 관리자
    RETENTION_NOT_PASSED(HttpStatus.BAD_REQUEST, "ADMIN_001", "보관 기간(30일)이 지나지 않은 항목은 삭제할 수 없습니다."),
    STAGE_NOT_FOUND(HttpStatus.NOT_FOUND, "ADMIN_002", "방을 찾을 수 없습니다."),
    DUPLICATE_STAGE_ANSWER(HttpStatus.CONFLICT, "ADMIN_003", "이미 등록된 정답입니다."),
    INVALID_DIALOGUE(HttpStatus.BAD_REQUEST, "ADMIN_004", "대본 형식이 올바르지 않습니다. 마지막 단계만 선택지가 없어야 하고, 모든 단계에 뮤즈 대사가 있어야 합니다."),
    INVALID_QUESTION_TREE(HttpStatus.BAD_REQUEST, "ADMIN_005", "질문 연결이 올바르지 않습니다. parentNo 는 앞 번호이고 답이 YES 인 질문이어야 합니다."),
    MEMBER_NOT_FOUND(HttpStatus.NOT_FOUND, "ADMIN_006", "회원을 찾을 수 없습니다."),
    CANNOT_MANAGE_ADMIN(HttpStatus.FORBIDDEN, "ADMIN_007", "관리자(자기 자신 포함)는 제재하거나 탈퇴시킬 수 없습니다."),
    SANCTION_NOT_FOUND(HttpStatus.NOT_FOUND, "ADMIN_008", "걸려 있는 제재를 찾을 수 없습니다."),
    INVALID_REWARD(HttpStatus.BAD_REQUEST, "ADMIN_010", "보상 형식이 올바르지 않습니다. 카드(CARD)에는 바늘(hand)이 꼭 필요하고, 그림(PICTURE)에는 바늘을 넣지 않습니다."),
    ADMIN_REAUTH_REQUIRED(HttpStatus.FORBIDDEN, "ADMIN_014", "관리자 비밀번호를 다시 확인해 주세요. 확인하면 10분 동안 유지돼요."),
    INVALID_WORDS(HttpStatus.BAD_REQUEST, "ADMIN_013", "단어 형식이 올바르지 않습니다. 단어는 30자까지, 각도는 0 이상 360 미만이고, 방마다 40개까지입니다."),
    INVALID_KEYWORDS(HttpStatus.BAD_REQUEST, "ADMIN_012", "열쇠 낱말 형식이 올바르지 않습니다. 하나에 20자, 다섯 개까지 적고, 대화의 고를 문장과 질문 자동완성 방의 질문에는 하나 이상 있어야 합니다."),
    INVALID_ANSWER_BLANKS(HttpStatus.BAD_REQUEST, "ADMIN_011", "빈칸 정답 형식이 올바르지 않습니다. 문장의 빈칸은 {1}, {2} … 로 1 부터 한 번씩(10개까지) 적고, blanks 는 빈칸 수만큼 각각 허용 표현을 하나 이상 넣어야 합니다."),
    INVALID_IMAGE(HttpStatus.BAD_REQUEST, "ADMIN_009", "이미지는 PNG·JPEG·WebP 만, 한 장 2MB·1,600만 화소 이하, 가로·세로 최대 8192px, 퍼즐 3장과 보상 1장까지 올릴 수 있고 장마다 설명 글(200자 이하)이 필요합니다."),
    NOT_PUZZLE_STAGE(HttpStatus.BAD_REQUEST, "ADMIN_015", "해독할 글은 퍼즐 방(3·5단계)에만 넣을 수 있습니다."),
    INVALID_INSCRIPTION(HttpStatus.BAD_REQUEST, "ADMIN_016", "해독할 글 형식이 올바르지 않습니다."),
    THEME_NOT_FOUND(HttpStatus.NOT_FOUND, "ADMIN_017", "테마를 찾을 수 없습니다."),
    PREVIEW_NOT_STARTED(HttpStatus.CONFLICT, "ADMIN_018", "체험을 아직 시작하지 않았어요. 테마 관리에서 체험할 단계를 고르세요."),
    INVALID_THEME(HttpStatus.BAD_REQUEST, "ADMIN_019", "테마 형식이 올바르지 않습니다."),
    INVALID_MYSTERY(HttpStatus.BAD_REQUEST, "ADMIN_020", "사건 내용 형식이 올바르지 않습니다."),
    MYSTERY_RELEASED(HttpStatus.CONFLICT, "ADMIN_021", "공개 중인 사건은 내용을 바꿀 수 없습니다. 먼저 비공개로 돌리세요."),
    INVALID_PUZZLE(HttpStatus.BAD_REQUEST, "ADMIN_022", "퍼즐 내용 형식이 올바르지 않습니다."),
    PUZZLE_RELEASED(HttpStatus.CONFLICT, "ADMIN_023", "공개 중인 퍼즐은 내용을 바꿀 수 없습니다. 먼저 비공개로 돌리세요."),
    CHAT_ROOM_NOT_FOUND(HttpStatus.NOT_FOUND, "ADMIN_024", "채팅방을 찾을 수 없습니다."),
    CHAT_ROOM_NOT_CUSTOM(HttpStatus.BAD_REQUEST, "ADMIN_025", "관리자가 만든 방만 이름 · 입장 조건을 바꾸거나 지울 수 있습니다."),
    CHAT_ROOM_HAS_POSTS(HttpStatus.CONFLICT, "ADMIN_026", "글이 있는 방은 지울 수 없습니다. 숨기기를 쓰세요."),
    INVALID_CONTENT(HttpStatus.BAD_REQUEST, "ADMIN_027", "콘텐츠 형식이 올바르지 않습니다."),
    CONTENT_VERSION_NOT_FOUND(HttpStatus.NOT_FOUND, "ADMIN_028", "콘텐츠 버전을 찾을 수 없습니다."),
    CONTENT_NOT_FOUND(HttpStatus.NOT_FOUND, "ADMIN_029", "아직 넣은 콘텐츠가 없습니다."),

    // 이메일 인증 (가입 전용)
    VERIFICATION_NOT_FOUND(HttpStatus.BAD_REQUEST, "EMAIL_001", "인증번호를 먼저 요청해주세요."),
    VERIFICATION_EXPIRED(HttpStatus.BAD_REQUEST, "EMAIL_002", "인증번호가 만료되었습니다. 다시 요청해주세요."),
    VERIFICATION_CODE_MISMATCH(HttpStatus.BAD_REQUEST, "EMAIL_003", "인증번호가 일치하지 않습니다."),
    VERIFICATION_ATTEMPTS_EXCEEDED(HttpStatus.BAD_REQUEST, "EMAIL_004", "인증 시도 횟수를 초과했습니다. 인증번호를 다시 요청해주세요."),
    EMAIL_NOT_VERIFIED(HttpStatus.BAD_REQUEST, "EMAIL_005", "이메일 인증이 필요합니다."),
    VERIFICATION_SEND_FAILED(HttpStatus.SERVICE_UNAVAILABLE, "EMAIL_006", "인증 메일을 보내지 못했어요. 잠시 후 다시 시도해주세요."),

    // 아이디·비밀번호 찾기 (비밀 질문)
    RECOVERY_MEMBER_NOT_FOUND(HttpStatus.NOT_FOUND, "RECOVERY_001", "입력한 정보와 일치하는 회원이 없어요."),
    RECOVERY_ANSWER_MISMATCH(HttpStatus.BAD_REQUEST, "RECOVERY_002", "비밀 질문의 답이 일치하지 않아요. 5번 틀리면 30분 동안 찾기가 막혀요."),
    RECOVERY_LOCKED(HttpStatus.TOO_MANY_REQUESTS, "RECOVERY_003", "비밀 질문의 답을 5번 틀렸어요. 30분 뒤에 다시 시도해주세요."),

    // 로그인 · 토큰
    LOGIN_FAILED(HttpStatus.UNAUTHORIZED, "AUTH_001", "아이디 또는 비밀번호가 일치하지 않습니다."),
    EXPIRED_TOKEN(HttpStatus.UNAUTHORIZED, "AUTH_002", "로그인이 만료되었습니다."),
    INVALID_TOKEN(HttpStatus.UNAUTHORIZED, "AUTH_003", "유효하지 않은 토큰입니다."),
    LOGIN_REQUIRED(HttpStatus.UNAUTHORIZED, "AUTH_004", "로그인이 필요합니다."),
    INVALID_REFRESH_TOKEN(HttpStatus.UNAUTHORIZED, "AUTH_005", "로그인 정보가 만료되었습니다. 다시 로그인해주세요."),
    ACCESS_DENIED(HttpStatus.FORBIDDEN, "AUTH_006", "접근 권한이 없습니다."),
    // 비밀번호가 맞은 뒤에만 알린다 (아이디 존재 여부가 드러나지 않게)
    ACCOUNT_SUSPENDED(HttpStatus.FORBIDDEN, "AUTH_007", "관리자 제재로 계정이 정지되었습니다."),
    // 아이디가 있든 없든 똑같이 막는다 (막힘 여부로 아이디 존재가 드러나지 않게)
    LOGIN_TOO_MANY_ATTEMPTS(HttpStatus.TOO_MANY_REQUESTS, "AUTH_008", "비밀번호를 여러 번 틀렸어요. 15분 뒤에 다시 시도해주세요.");

    private final HttpStatus status;
    private final String code;
    private final String message;
}
