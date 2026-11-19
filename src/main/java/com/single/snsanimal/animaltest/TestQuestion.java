package com.single.snsanimal.animaltest;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 성향 테스트 문항 (풀 500개). 수정할 때는 삭제하지 말고 active = false 후 새로 추가한다.
 * 조건(테마·방향)은 test_question_theme 에 있고, 사용자에게는 content 만 내려준다.
 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TestQuestion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 200)
    private String content;

    @Column(nullable = false)
    private boolean active;
}
