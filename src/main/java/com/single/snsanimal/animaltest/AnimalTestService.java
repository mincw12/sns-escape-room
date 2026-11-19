package com.single.snsanimal.animaltest;

import com.single.snsanimal.animal.Animal;
import com.single.snsanimal.animal.AnimalRepository;
import com.single.snsanimal.animal.AnimalTheme;
import com.single.snsanimal.animal.AnimalThemeRepository;
import com.single.snsanimal.animal.ThemeCode;
import com.single.snsanimal.animaltest.dto.AnimalResponse;
import com.single.snsanimal.animaltest.dto.AnswerItem;
import com.single.snsanimal.animaltest.dto.CandidatesResponse;
import com.single.snsanimal.animaltest.dto.ChoiceResponse;
import com.single.snsanimal.animaltest.dto.QuestionResponse;
import com.single.snsanimal.animaltest.dto.StartTestResponse;
import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.global.security.JwtProvider;
import com.single.snsanimal.member.Member;
import com.single.snsanimal.member.MemberAnimal;
import com.single.snsanimal.member.MemberAnimalRepository;
import com.single.snsanimal.member.MemberProfile;
import com.single.snsanimal.member.MemberProfileRepository;
import com.single.snsanimal.member.MemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 성향 테스트 (설계서 5.5): 출제 → 답변 제출(후보 2마리) → 동물 선택
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AnimalTestService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final MemberRepository memberRepository;
    private final MemberAnimalRepository memberAnimalRepository;
    private final MemberProfileRepository memberProfileRepository;
    private final AnimalRepository animalRepository;
    private final AnimalThemeRepository animalThemeRepository;
    private final TestQuestionRepository testQuestionRepository;
    private final TestQuestionThemeRepository testQuestionThemeRepository;
    private final TestAttemptRepository testAttemptRepository;
    private final TestAnswerRepository testAnswerRepository;
    private final JwtProvider jwtProvider;
    private final Clock clock;

    /**
     * 1. 출제. 조건 1·2·3개 문항을 모드별 개수만큼 무작위로 뽑아 섞는다.
     * 뽑은 문항은 test_answer 에 agree = null 로 미리 저장 → 답변 제출 때 이 목록과 정확히 맞는지 검사한다.
     * ONBOARDING 회원의 응시만 가입 응시(is_signup)이고, ACTIVE 회원은 "재미로 다시 해보기" 다.
     */
    @Transactional
    public StartTestResponse start(Long memberId, TestMode mode) {
        Member member = memberRepository.findById(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.LOGIN_REQUIRED));
        TestAttempt attempt = testAttemptRepository.save(TestAttempt.start(member, mode, member.isOnboarding()));

        List<Long> questionIds = new ArrayList<>();
        for (int conditionCount = 1; conditionCount <= 3; conditionCount++) {
            int needed = mode.countFor(conditionCount);
            List<Long> picked = testQuestionRepository.findRandomIdsByConditionCount(conditionCount, needed);
            if (picked.size() < needed) {
                throw new IllegalStateException("조건 " + conditionCount + "개 문항이 부족합니다: " + picked.size() + "/" + needed);
            }
            questionIds.addAll(picked);
        }
        Collections.shuffle(questionIds, RANDOM); // 조건 개수 순서가 드러나지 않게 섞는다

        Map<Long, TestQuestion> questions = testQuestionRepository.findAllById(questionIds).stream()
                .collect(Collectors.toMap(TestQuestion::getId, Function.identity()));
        List<TestQuestion> ordered = questionIds.stream().map(questions::get).toList();

        testAnswerRepository.saveAll(ordered.stream().map(q -> TestAnswer.served(attempt, q)).toList());

        return new StartTestResponse(attempt.getId(), mode,
                ordered.stream().map(q -> new QuestionResponse(q.getId(), q.getContent())).toList());
    }

    /**
     * 2. 답변 제출 → 점수 계산 → 후보 2마리.
     * 출제된 문항 전부에 정확히 한 번씩 답해야 한다 (빠짐·중복·출제 안 된 문항 모두 ANIMAL_004).
     */
    @Transactional
    public CandidatesResponse submitAnswers(Long memberId, Long attemptId, List<AnswerItem> items) {
        TestAttempt attempt = findMyAttemptForUpdate(memberId, attemptId);
        if (attempt.isSubmitted()) {
            throw new BusinessException(ErrorCode.TEST_ALREADY_SUBMITTED);
        }

        Map<Long, TestAnswer> served = testAnswerRepository.findAllByAttemptId(attemptId).stream()
                .collect(Collectors.toMap(TestAnswer::getQuestionId, Function.identity()));
        validateAnswers(items, served.keySet());
        items.forEach(item -> served.get(item.getQuestionId()).answer(item.getAgree()));

        // 문항별 조건
        Map<Long, List<TestScorer.Condition>> conditions = testQuestionThemeRepository
                .findAllWithThemeByQuestionIds(served.keySet()).stream()
                .collect(Collectors.groupingBy(t -> t.getQuestion().getId(),
                        Collectors.mapping(t -> new TestScorer.Condition(t.getTheme().getCode(), t.getDirection()),
                                Collectors.toList())));
        List<TestScorer.Answer> answers = items.stream()
                .map(item -> new TestScorer.Answer(conditions.get(item.getQuestionId()), item.getAgree()))
                .toList();

        // 동물별 테마 방향 + 현재 인원
        Map<Long, Long> populations = memberProfileRepository.countByMainAnimal().stream()
                .collect(Collectors.toMap(MemberProfileRepository.AnimalPopulation::getAnimalId,
                        MemberProfileRepository.AnimalPopulation::getMemberCount));
        Map<Long, Animal> animals = new LinkedHashMap<>();
        Map<Long, Map<ThemeCode, Integer>> sides = new LinkedHashMap<>();
        for (AnimalTheme at : animalThemeRepository.findAllWithAnimalAndTheme()) {
            animals.putIfAbsent(at.getAnimal().getId(), at.getAnimal());
            sides.computeIfAbsent(at.getAnimal().getId(), id -> new EnumMap<>(ThemeCode.class))
                    .put(at.getTheme().getCode(), at.getSide());
        }
        List<TestScorer.AnimalProfile> profiles = sides.entrySet().stream()
                .map(e -> new TestScorer.AnimalProfile(e.getKey(), e.getValue(), populations.getOrDefault(e.getKey(), 0L)))
                .toList();

        List<TestScorer.RankedAnimal> ranked = TestScorer.rank(answers, attempt.getMode(), profiles);
        Animal first = animals.get(ranked.get(0).animalId());
        Animal second = animals.get(ranked.get(1).animalId());
        attempt.recordCandidates(first, second);

        return new CandidatesResponse(List.of(toResponse(first), toResponse(second)));
    }

    /**
     * 3. 후보 2마리 중 하나 선택.
     * 가입 응시이고 회원이 아직 ONBOARDING 이면 한 트랜잭션으로:
     * 메인 동물(member_animal step 0) → 프로필(member_profile) → ACTIVE → 새 Access 토큰.
     * 그 외(재미로 다시 해보기)는 선택 기록만 남는다.
     */
    @Transactional
    public ChoiceResponse choose(Long memberId, Long attemptId, Long animalId) {
        TestAttempt attempt = findMyAttemptForUpdate(memberId, attemptId);
        if (!attempt.isSubmitted()) {
            throw new BusinessException(ErrorCode.TEST_NOT_SUBMITTED);
        }
        if (attempt.isChosen()) {
            throw new BusinessException(ErrorCode.CHOICE_ALREADY_MADE);
        }
        if (!attempt.isCandidate(animalId)) {
            throw new BusinessException(ErrorCode.NOT_A_CANDIDATE);
        }
        Animal animal = animalRepository.findById(animalId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_A_CANDIDATE));
        attempt.choose(animal);

        Member member = attempt.getMember();
        if (!(attempt.isSignup() && member.isOnboarding())) {
            return new ChoiceResponse(toResponse(animal), false, member.getStatus(), null, null);
        }

        // 저장 순서 중요: member_profile 의 복합 FK 가 member_animal 을 참조한다
        try {
            memberAnimalRepository.saveAndFlush(MemberAnimal.main(member, animal, LocalDateTime.now(clock)));
        } catch (DataIntegrityViolationException e) {
            // 다른 가입 응시에서 동시에 메인 동물을 정한 경우 (UNIQUE member_id + unlock_step)
            throw new BusinessException(ErrorCode.CHOICE_ALREADY_MADE);
        }
        memberProfileRepository.save(MemberProfile.create(member, animal));
        member.activate();

        // 기존 토큰에는 status = ONBOARDING 이 들어 있으므로 ACTIVE 토큰을 새로 준다
        return new ChoiceResponse(toResponse(animal), true, member.getStatus(),
                jwtProvider.createAccessToken(member), jwtProvider.accessTokenTtlSeconds());
    }

    /** 남의 응시는 존재 여부도 알려주지 않는다 (404) */
    private TestAttempt findMyAttemptForUpdate(Long memberId, Long attemptId) {
        return testAttemptRepository.findByIdForUpdate(attemptId)
                .filter(attempt -> attempt.isOwnedBy(memberId))
                .orElseThrow(() -> new BusinessException(ErrorCode.TEST_ATTEMPT_NOT_FOUND));
    }

    private void validateAnswers(List<AnswerItem> items, Set<Long> servedQuestionIds) {
        if (items == null || items.size() != servedQuestionIds.size()) {
            throw new BusinessException(ErrorCode.INVALID_TEST_ANSWERS);
        }
        Set<Long> answered = new HashSet<>();
        for (AnswerItem item : items) {
            if (item == null || item.getQuestionId() == null || item.getAgree() == null
                    || !servedQuestionIds.contains(item.getQuestionId())
                    || !answered.add(item.getQuestionId())) {
                throw new BusinessException(ErrorCode.INVALID_TEST_ANSWERS);
            }
        }
    }

    static AnimalResponse toResponse(Animal animal) {
        return new AnimalResponse(animal.getId(), animal.getCode(), animal.getName(), animal.getDescription());
    }
}
