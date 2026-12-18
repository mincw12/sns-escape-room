package com.single.snsanimal.puzzle;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/** 4단계 문제 고르기 (테스트에서 바꿔 끼울 수 있게 따로) */
@Component
public class ProblemPicker {

    public int pick(List<Integer> candidates) {
        return candidates.get(ThreadLocalRandom.current().nextInt(candidates.size()));
    }
}
