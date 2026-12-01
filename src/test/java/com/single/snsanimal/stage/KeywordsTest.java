package com.single.snsanimal.stage;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class KeywordsTest {

    @Test
    void 정리는_공백_빈칸_중복을_없애고_형식이_틀리면_null() {
        assertThat(Keywords.clean(List.of(" 숫자 ", "", "숫자", "주소"))).containsExactly("숫자", "주소");
        assertThat(Keywords.clean(null)).isEmpty();
        assertThat(Keywords.clean(List.of("가".repeat(21)))).isNull();
        assertThat(Keywords.clean(List.of("1", "2", "3", "4", "5", "6"))).isNull();
    }

    @Test
    void 낱말_하나씩_따로_저장하므로_쉼표가_들어가도_된다() {
        assertThat(Keywords.clean(List.of("숫자,주소"))).containsExactly("숫자,주소");
    }

    @Test
    void 엔티티는_낱말을_순서대로_돌려준다() {
        ExpectedQuestion q = ExpectedQuestion.of(null, 1, "질문", Verdict.YES, null, List.of("숫자", "주소"));
        StageDialogueLine reply = StageDialogueLine.reply(null, 0, 0, "문장", List.of("반가", "응"));

        assertThat(q.keywordList()).containsExactly("숫자", "주소");
        assertThat(reply.keywordList()).containsExactly("반가", "응");
    }
}
