package com.single.snsanimal.board;

/** 집계 쿼리 결과 (글 id, 개수) — Spring Data 인터페이스 프로젝션 */
public interface PostCount {

    Long getPostId();

    long getTotal();
}
