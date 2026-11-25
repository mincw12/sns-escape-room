package com.single.snsanimal.stage;

/**
 * 관리자 통계용 집계 한 줄 (쿼리 결과를 받는 인터페이스 프로젝션).
 * id = 단계 id 또는 부 번호, total = 개수
 */
public interface StageStatRow {

    Long getId();

    Long getTotal();

    /** 개수 말고 값이 하나 더 있는 집계 (정답 수, 평균 초) */
    interface WithExtra extends StageStatRow {
        Number getExtra();
    }
}
