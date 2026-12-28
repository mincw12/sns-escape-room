package com.single.snsanimal.admin;

/**
 * 테마 종류마다 콘텐츠를 넣고 꺼내는 쪽 (AdminContentService 가 부른다, PLAN.md 6-7).
 * 넣으면 그 대상은 저절로 '준비 중'(비공개)이 된다. 같은 트랜잭션에서 불리고, 검사만 하기는 넣은 뒤 되돌린다
 */
public interface ContentHandler {

    ContentTarget target();

    /** 대상이 속한 테마 id (대상이 없으면 THEME_NOT_FOUND · STAGE_NOT_FOUND) */
    Long themeId(Long targetId);

    /** 지금 들어 있는 내용 (JSON). 아직 없으면 null */
    String export(Long targetId);

    /**
     * JSON 을 읽어 검사하고 넣는다. 형식이 틀리면 BusinessException (무엇이 틀렸는지 메시지).
     * @return 넣은 내용 한 줄 요약과 처음부터가 된 판 수
     */
    Result apply(Long targetId, String json);

    record Result(String summary, int resetPlays) {
    }
}
