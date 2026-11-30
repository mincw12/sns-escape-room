package com.single.snsanimal.stage;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * 뮤즈와의 대화 대본 (PLAN.md 5-7). stage_dialogue 행을 단계별로 묶은 것.
 * 한 단계 = 뮤즈 대사(muse) + 플레이어가 고를 수 있는 문장(replies). replies 가 비어 있는 단계가 대화의 끝이다.
 */
public record DialogueScript(List<Step> steps) {

    public record Step(List<String> muse, List<Reply> replies) {
        public boolean isEnd() {
            return replies.isEmpty();
        }
    }

    /** 고를 수 있는 문장 + 열쇠 낱말 (이 낱말을 쳐야 자동완성에 뜬다) */
    public record Reply(String text, List<String> keywords) {
    }

    public static DialogueScript from(List<StageDialogueLine> lines) {
        Map<Integer, Step> byStep = new TreeMap<>();
        for (StageDialogueLine line : lines) {
            Step step = byStep.computeIfAbsent(line.getStepNo(), n -> new Step(new ArrayList<>(), new ArrayList<>()));
            if (line.getKind() == StageDialogueLine.Kind.MUSE) {
                step.muse().add(line.getText());
            } else {
                step.replies().add(new Reply(line.getText(), line.keywordList()));
            }
        }
        return new DialogueScript(List.copyOf(byStep.values()));
    }

    public boolean isEmpty() {
        return steps.isEmpty();
    }

    /** 진행 위치가 대본보다 뒤면(대본이 바뀐 경우) 마지막 단계로 본다 */
    public int clamp(int step) {
        return Math.min(Math.max(step, 0), steps.size() - 1);
    }
}
