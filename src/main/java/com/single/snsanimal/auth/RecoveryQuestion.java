package com.single.snsanimal.auth;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 아이디·비밀번호 찾기용 비밀 질문 목록. 사용자는 이 중 하나를 고른다 (직접 질문 작성 불가).
 * DB(member_recovery.question)에는 enum 이름이 저장되므로 이름은 바꾸지 말고, 문구(text)만 수정할 것.
 */
@Getter
@RequiredArgsConstructor
public enum RecoveryQuestion {

    FIRST_PET("처음 키운 반려동물의 이름은?"),
    CHILDHOOD_FRIEND("초등학교 때 가장 친했던 친구의 이름은?"),
    CHILDHOOD_TOWN("어릴 때 살던 동네 이름은?"),
    FAVORITE_FOOD("가장 좋아하는 음식은?"),
    FIRST_TRIP_CITY("처음 가 본 여행지 도시 이름은?"),
    FAVORITE_TEACHER("기억에 남는 선생님의 성함은?");

    private final String text;
}
