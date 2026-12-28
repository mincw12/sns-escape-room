package com.single.snsanimal.achievement;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 업적 목록 (내 정보 화면의 업적 창). 종류·이름·조건은 코드에 두고, 누가 언제 얻었는지만 DB 에 둔다 (member_achievement).
 * 얻는 조건은 AchievementEventListener 가 판단한다. 화면에 보이는 순서 = 이 enum 순서.
 * - hidden = 숨은 업적: 얻기 전에는 이름·조건을 보여 주지 않는다 ("???")
 * - 스포가 되는 조건(방 풀이 내용)은 업적으로 만들지 않는다. 방은 'N단계'로만 부른다
 */
@Getter
@RequiredArgsConstructor
public enum Achievement {

    // ---------- 진행 ----------
    FIRST_STEP(Category.PROGRESS, "첫 걸음", "1단계를 탈출했어요", false),
    HALFWAY(Category.PROGRESS, "반환점", "4단계를 탈출했어요", false),
    PART1_CLEAR(Category.PROGRESS, "1부 클리어", "1부의 모든 방을 탈출했어요", false),

    // ---------- 소통 ----------
    FIRST_POST(Category.SOCIAL, "첫 글", "게시판이나 채팅방에 처음 글을 썼어요", false),
    FIRST_COMMENT(Category.SOCIAL, "첫 댓글", "처음 댓글을 달았어요", false),
    COMMENTS_10(Category.SOCIAL, "수다쟁이", "댓글을 10개 달았어요", false),
    LIKES_RECEIVED_10(Category.SOCIAL, "인기 글쓴이", "다른 사람에게 좋아요를 10개 받았어요", false),

    // ---------- 숨은 업적 ----------
    MIDNIGHT_ESCAPE(Category.HIDDEN, "한밤의 탈출", "자정부터 새벽 4시 사이에 방을 탈출했어요", true),
    QUESTIONS_100(Category.HIDDEN, "질문왕", "바다거북 스프에서 질문을 100번 했어요", true),
    /** 머더 미스터리 사건 하나의 엔딩을 모두 모음 (엔딩 모음 = EndingCollection, 재도전 · 마지막 단계부터 다시도 셈) */
    ALL_ENDINGS(Category.HIDDEN, "모든 결말", "머더 미스터리 사건 하나의 엔딩을 모두 모았어요", true),
    NAMELESS_HIDDEN(Category.HIDDEN, "영구일사", "이름 없는 숫자의 숨은 문을 열었어요", true);

    public enum Category {
        PROGRESS("진행"), SOCIAL("소통"), HIDDEN("숨은 업적");

        private final String label;

        Category(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }
    }

    /** 반환점: 1부에서 이 단계까지 탈출 */
    public static final int HALFWAY_STAGE = 4;
    public static final int COMMENTS_GOAL = 10;
    public static final int LIKES_GOAL = 10;
    public static final int QUESTIONS_GOAL = 100;
    /** 한밤의 탈출: 0시 이상 이 시각 미만 */
    public static final int MIDNIGHT_END_HOUR = 4;

    private final Category category;
    private final String title;
    private final String description;
    private final boolean hidden;
}
