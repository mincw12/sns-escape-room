package com.single.snsanimal.stage;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * 예상 질문표로만 판정하는 판정관 (AI 없이 동작). 공백·대소문자·문장부호를 무시하고 같은 질문을 찾는다.
 * AI 판정관(MVP 5-1)이 생기면 그 구현체가 이 판정관을 먼저 써 보고, 없을 때만 AI 를 부르게 할 수 있다.
 */
@Component
public class ExpectedQuestionJudge implements TurtleSoupJudge {

    private static final Pattern PUNCTUATION = Pattern.compile("[?？!！.。,，~…]+");

    static String normalizeQuestion(String question) {
        return PUNCTUATION.matcher(AnswerNormalizer.normalize(question)).replaceAll("");
    }

    @Override
    public Optional<Verdict> judge(String truth, List<ExpectedQuestion> expected, String question) {
        String normalized = normalizeQuestion(question);
        return expected.stream()
                .filter(q -> normalizeQuestion(q.getQuestion()).equals(normalized))
                .map(ExpectedQuestion::getVerdict)
                .findFirst();
    }
}
