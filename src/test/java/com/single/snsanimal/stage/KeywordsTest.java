package com.single.snsanimal.stage;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class KeywordsTest {

    @Test
    void 쉼표로_이어_저장하고_다시_나눈다() {
        assertThat(Keywords.join(List.of("숫자", "주소"))).isEqualTo("숫자,주소");
        assertThat(Keywords.split("숫자,주소")).containsExactly("숫자", "주소");
        assertThat(Keywords.join(List.of())).isNull();
        assertThat(Keywords.split(null)).isEmpty();
    }

    @Test
    void 정리는_공백_빈칸_중복을_없애고_형식이_틀리면_null() {
        assertThat(Keywords.clean(List.of(" 숫자 ", "", "숫자", "주소"))).containsExactly("숫자", "주소");
        assertThat(Keywords.clean(null)).isEmpty();
        assertThat(Keywords.clean(List.of("숫자,주소"))).isNull();
        assertThat(Keywords.clean(List.of("가".repeat(21)))).isNull();
        assertThat(Keywords.clean(List.of("1", "2", "3", "4", "5", "6"))).isNull();
    }
}
