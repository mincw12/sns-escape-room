package com.single.snsanimal.stage;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AnswerTemplateTest {

    @Test
    void 빈칸은_1부터_한_번씩_빠짐없이() {
        assertThat(AnswerTemplate.isValid("{1}은 {2} 중이었고, {3}는 {4}를 챙겼다", 4)).isTrue();
        assertThat(AnswerTemplate.isValid("{2}를 {1}가 챙겼다", 2)).isTrue(); // 순서는 상관없다
        assertThat(AnswerTemplate.isValid("{1}은 {2} 중", 3)).isFalse();     // 빈칸 수가 다름
        assertThat(AnswerTemplate.isValid("{1}은 {1} 중", 2)).isFalse();     // 겹침
        assertThat(AnswerTemplate.isValid("{0}은 {1} 중", 2)).isFalse();     // 0 부터
        assertThat(AnswerTemplate.isValid("빈칸 없음", 0)).isFalse();
        assertThat(AnswerTemplate.blankCount("{1}은 {2} 중")).isEqualTo(2);
    }
}
