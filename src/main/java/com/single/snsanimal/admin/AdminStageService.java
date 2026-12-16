package com.single.snsanimal.admin;

import com.single.snsanimal.admin.dto.DialogueReplyRequest;
import com.single.snsanimal.admin.dto.DialogueStepRequest;
import com.single.snsanimal.stage.Keywords;
import com.single.snsanimal.admin.dto.ExpectedQuestionRequest;
import com.single.snsanimal.admin.dto.StageAnswerResponse;
import com.single.snsanimal.admin.dto.StageStatusResponse;
import java.time.LocalDateTime;
import com.single.snsanimal.admin.dto.StageContentResultResponse;
import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.stage.AnswerNormalizer;
import com.single.snsanimal.stage.AnswerTemplate;
import com.single.snsanimal.stage.Inscription;
import com.single.snsanimal.stage.StageType;
import com.single.snsanimal.stage.ExpectedQuestion;
import com.single.snsanimal.stage.ExpectedQuestionRepository;
import com.single.snsanimal.stage.ImageFormat;
import com.single.snsanimal.stage.Stage;
import com.single.snsanimal.stage.StageAnswer;
import com.single.snsanimal.stage.StageAnswerRepository;
import com.single.snsanimal.stage.StageDialogueLine;
import com.single.snsanimal.stage.StageDialogueLineRepository;
import com.single.snsanimal.stage.StageHint;
import com.single.snsanimal.stage.StageHintRepository;
import com.single.snsanimal.stage.StageImage;
import com.single.snsanimal.stage.StageImageStorage;
import com.single.snsanimal.stage.StageRepository;
import com.single.snsanimal.stage.StageReward;
import com.single.snsanimal.stage.StageRewardRepository;
import com.single.snsanimal.stage.StageWord;
import com.single.snsanimal.stage.StageWordRepository;
import com.single.snsanimal.stage.ClockHand;
import com.single.snsanimal.stage.Verdict;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/**
 * 관리자: 방 콘텐츠 등록 (PLAN.md 5-2). 이야기·퍼즐·정답 원고는 공개 저장소에 두지 않고,
 * 배포 서버에서 이 API 들로 넣는다 (Swagger). 응답에는 원고 내용을 다시 담지 않는다.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class AdminStageService {

    private final StageRepository stageRepository;
    private final StageAnswerRepository stageAnswerRepository;
    private final StageHintRepository stageHintRepository;
    private final ExpectedQuestionRepository expectedQuestionRepository;
    private final StageDialogueLineRepository stageDialogueLineRepository;
    private final StageImageStorage imageStorage;
    private final StageRewardRepository stageRewardRepository;
    private final StageWordRepository stageWordRepository;

    /**
     * 정답 표기를 정규화해서 저장한다.
     * @param filterOnly true 면 스포 필터 전용 단어 (정답 판정에 안 씀, PLAN.md 7-1).
     *                   바다거북 스프 정답은 문장 그대로 하나만 넣고, 핵심 단어는 필터 전용으로 넣는다
     */
    public StageAnswerResponse addAnswer(Long stageId, String rawAnswer, boolean filterOnly) {
        Stage stage = stage(stageId);

        String normalized = AnswerNormalizer.normalize(rawAnswer);
        // NFKC 는 글자를 늘릴 수 있다 (예: "㎒" → "mhz") → 컬럼 길이 100 을 다시 확인
        if (normalized.isEmpty() || normalized.length() > 100) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }
        if (stageAnswerRepository.existsAnswer(stageId, filterOnly, normalized)) {
            throw new BusinessException(ErrorCode.DUPLICATE_STAGE_ANSWER);
        }

        stageAnswerRepository.save(StageAnswer.of(stage, normalized, filterOnly));
        return new StageAnswerResponse(stageId,
                stageAnswerRepository.countAnswers(stageId, false),
                stageAnswerRepository.countAnswers(stageId, true));
    }

    /**
     * 빈칸 정답 (1부 작업 명세 1-4): 화면에 보여 줄 문장과 빈칸마다의 허용 표현을 통째로 바꾼다. count = 빈칸 수.
     * 문장의 빈칸은 {1}, {2} … 로 1 부터 한 번씩. 표현은 정규화해서 저장하고, 한 빈칸 안에서 겹치면 하나로 친다.
     * template 이 비어 있으면 빈칸 정답을 지운다 (그 방은 문장 전체 정답으로 판정).
     */
    public StageContentResultResponse updateAnswerBlanks(Long stageId, String template, List<List<String>> blanks) {
        Stage stage = stage(stageId);
        // 방 설정은 delete 쿼리보다 먼저 바꾼다: delete(clearAutomatically)가 영속성 컨텍스트를 비우면서 stage 가 분리되어,
        // 그 뒤에 바꾸면 저장되지 않는다 (flushAutomatically 로 delete 전에 반영된다)
        if (template == null || template.isBlank()) {
            stage.updateAnswerTemplate(null);
            stageAnswerRepository.deleteBlankAnswers(stageId);
            return new StageContentResultResponse(stageId, 0);
        }

        String sentence = template.strip();
        List<List<String>> lists = blanks == null ? List.of() : blanks;
        if (!AnswerTemplate.isValid(sentence, lists.size())) {
            throw new BusinessException(ErrorCode.INVALID_ANSWER_BLANKS);
        }
        List<StageAnswer> rows = new ArrayList<>();
        for (int i = 0; i < lists.size(); i++) {
            List<String> accepted = (lists.get(i) == null ? List.<String>of() : lists.get(i)).stream()
                    .map(AnswerNormalizer::normalize)
                    .filter(a -> !a.isEmpty())
                    .distinct()
                    .toList();
            if (accepted.isEmpty() || accepted.stream().anyMatch(a -> a.length() > 100)) {
                throw new BusinessException(ErrorCode.INVALID_ANSWER_BLANKS);
            }
            int blankNo = i + 1;
            accepted.forEach(a -> rows.add(StageAnswer.blank(stage, blankNo, a)));
        }
        stage.updateAnswerTemplate(sentence);
        stageAnswerRepository.deleteBlankAnswers(stageId);
        stageAnswerRepository.saveAll(rows);
        return new StageContentResultResponse(stageId, lists.size());
    }

    /** 문제 글·맞혀야 할 것·뮤즈의 말·힌트를 통째로 바꾼다. count = 힌트 수 */
    public StageContentResultResponse updateContent(Long stageId, String puzzle, String question,
                                                    String museIntro, String museSolved, List<String> hints) {
        Stage stage = stage(stageId);
        List<String> hintTexts = nonBlank(hints == null ? List.of() : hints);
        stage.updateContent(puzzle.strip(), blankToNull(question), blankToNull(museIntro), blankToNull(museSolved));

        stageHintRepository.deleteByStage(stageId);
        for (int i = 0; i < hintTexts.size(); i++) {
            stageHintRepository.save(StageHint.of(stage, i + 1, hintTexts.get(i)));
        }
        return new StageContentResultResponse(stageId, hintTexts.size());
    }

    /**
     * 바다거북 스프 진상, 예상 질문표, 질문 자동완성 여부를 통째로 바꾼다. count = 예상 질문 수.
     * 질문의 parentNo(먼저 물어야 열리는 질문)는 앞 번호이고 답이 YES 여야 한다 — 막다른 질문 아래에 붙이면 영영 열리지 않는다.
     */
    public StageContentResultResponse updateTurtleSoup(Long stageId, String truth, List<ExpectedQuestionRequest> questions,
                                                       boolean questionAutocomplete) {
        Stage stage = stage(stageId);
        if (!stage.isTurtleSoup()) {
            throw new BusinessException(ErrorCode.NOT_TURTLE_SOUP);
        }
        for (int i = 0; i < questions.size(); i++) {
            Integer parentNo = questions.get(i).getParentNo();
            if (parentNo != null && (parentNo < 1 || parentNo > i || questions.get(parentNo - 1).getVerdict() != Verdict.YES)) {
                throw new BusinessException(ErrorCode.INVALID_QUESTION_TREE);
            }
        }
        // 자동완성 방은 열쇠 낱말을 쳐야 질문이 뜬다 → 낱말이 없는 질문은 영영 물을 수 없다
        List<List<String>> keywords = questions.stream()
                .map(q -> keywords(q.getKeywords(), questionAutocomplete))
                .toList();
        stage.updateTurtleSoup(truth.strip(), questionAutocomplete);

        expectedQuestionRepository.deleteByStage(stageId);
        for (int i = 0; i < questions.size(); i++) {
            ExpectedQuestionRequest q = questions.get(i);
            expectedQuestionRepository.save(ExpectedQuestion.of(stage, i + 1, q.getQuestion().strip(), q.getVerdict(),
                    q.getParentNo(), keywords.get(i)));
        }
        return new StageContentResultResponse(stageId, questions.size());
    }

    public record ImageInfo(int seq, String alt) {}

    @Transactional(readOnly = true)
    public List<ImageInfo> images(Long stageId, boolean reward) {
        if (!stageRepository.existsById(stageId)) throw new BusinessException(ErrorCode.STAGE_NOT_FOUND);
        var infos = reward ? imageStorage.findReward(stageId).stream()
                : imageStorage.findInfos(stageId).stream();
        return infos.map(i -> new ImageInfo(i.getSeq(), i.getAltText())).toList();
    }

    @Transactional(readOnly = true)
    public StageImageStorage.Content image(Long stageId, int seq) {
        return imageStorage.findContent(stageId, seq)
                .orElseThrow(() -> new BusinessException(ErrorCode.IMAGE_NOT_FOUND));
    }

    /** 관리자가 올린 이미지 한 장 (파일 내용과 설명 글) */
    public record ImageUpload(byte[] data, String altText) {
    }

    /**
     * 방 이미지를 통째로 바꾼다 (빈 목록이면 모두 지운다). count = 장수.
     * 형식은 파일 앞부분(시그니처)으로 판별해서 PNG·JPEG·WebP 만 받는다. 파일 이름·Content-Type 은 믿지 않는다.
     */
    public StageContentResultResponse replaceImages(Long stageId, List<ImageUpload> images) {
        return replaceImages(stageId, images, false);
    }

    public StageContentResultResponse replaceImages(Long stageId, List<ImageUpload> images, boolean reward) {
        Stage stage = stage(stageId);
        if (images.size() > (reward ? 1 : StageImage.MAX_PER_STAGE)) {
            throw new BusinessException(ErrorCode.INVALID_IMAGE);
        }
        List<StageImage> rows = new ArrayList<>();
        for (int i = 0; i < images.size(); i++) {
            ImageUpload image = images.get(i);
            String alt = blankToNull(image.altText());
            byte[] data = image.data();
            if (alt == null || alt.length() > StageImage.MAX_ALT_LENGTH
                    || data == null || data.length == 0 || data.length > StageImage.MAX_BYTES) {
                throw new BusinessException(ErrorCode.INVALID_IMAGE);
            }
            ImageFormat format = ImageFormat.detect(data)
                    .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_IMAGE));
            rows.add(StageImage.of(stage, reward ? StageImage.REWARD : i + 1, alt, format, data));
        }
        if (reward) imageStorage.deleteReward(stageId);
        else imageStorage.deleteByStage(stageId);
        imageStorage.saveAll(rows);
        return new StageContentResultResponse(stageId, rows.size());
    }

    /**
     * 뮤즈와의 대화 대본을 통째로 바꾼다. count = 단계 수.
     * 모든 단계에 뮤즈 대사가 있어야 하고, 마지막 단계만 선택지가 없어야 한다 (중간에 끝나면 뒤 단계에 갈 수 없다).
     * 빈 대본은 거절한다: 대본이 없으면 튜토리얼을 "대화를 끝낸 것"으로 보므로, 대화 없이 정답을 낼 수 있게 된다.
     */
    public StageContentResultResponse updateDialogue(Long stageId, List<DialogueStepRequest> steps) {
        Stage stage = stage(stageId);
        if (steps == null || steps.isEmpty()) {
            throw new BusinessException(ErrorCode.INVALID_DIALOGUE);
        }
        List<StageDialogueLine> lines = new ArrayList<>();
        for (int stepNo = 0; stepNo < steps.size(); stepNo++) {
            DialogueStepRequest step = steps.get(stepNo);
            List<String> muse = nonBlank(step.getMuse() == null ? List.of() : step.getMuse());
            List<DialogueReplyRequest> replies = (step.getReplies() == null ? List.<DialogueReplyRequest>of() : step.getReplies())
                    .stream()
                    .filter(r -> r != null && r.getText() != null && !r.getText().isBlank())
                    .toList();
            boolean last = stepNo == steps.size() - 1;
            if (muse.isEmpty() || replies.isEmpty() != last) {
                throw new BusinessException(ErrorCode.INVALID_DIALOGUE);
            }
            for (int i = 0; i < muse.size(); i++) {
                lines.add(StageDialogueLine.of(stage, stepNo, StageDialogueLine.Kind.MUSE, i, muse.get(i)));
            }
            List<String> texts = nonBlank(replies.stream().map(DialogueReplyRequest::getText).toList());
            for (int i = 0; i < replies.size(); i++) {
                // 열쇠 낱말을 쳐야 문장이 뜬다 → 낱말이 없는 문장은 고를 수 없다
                lines.add(StageDialogueLine.reply(stage, stepNo, i, texts.get(i), keywords(replies.get(i).getKeywords(), true)));
            }
        }
        stageDialogueLineRepository.deleteByStage(stageId);
        stageDialogueLineRepository.saveAll(lines);
        return new StageContentResultResponse(stageId, steps.size());
    }

    /**
     * 방 보상을 정한다 (방마다 하나, 있으면 바꾼다). 1부 작업 명세 1-1.
     * 카드는 바늘이 꼭 있어야 하고, 그림은 바늘이 없다 (DB CHECK ck_stage_reward_hand 와 같은 규칙).
     */
    public void updateReward(Long stageId, StageReward.Kind kind, String name, ClockHand hand) {
        Stage stage = stage(stageId);
        String rewardName = blankToNull(name);
        boolean valid = rewardName != null && rewardName.length() <= StageReward.MAX_NAME_LENGTH && switch (kind) {
            case CARD -> hand != null;
            case PICTURE -> hand == null;
        };
        if (!valid) {
            throw new BusinessException(ErrorCode.INVALID_REWARD);
        }

        StageReward reward = stageRewardRepository.findById(stageId).orElse(null);
        if (reward == null) {
            reward = kind == StageReward.Kind.CARD
                    ? StageReward.card(stage, rewardName, hand)
                    : StageReward.picture(stage, rewardName);
            stageRewardRepository.save(reward);
        } else if (kind == StageReward.Kind.CARD) {
            reward.changeToCard(rewardName, hand);
        } else {
            reward.changeToPicture(rewardName);
        }
    }

    /** 7단계 단어 하나 (관리자 입력) */
    public record WordInput(String word, Double angle) {
    }

    /**
     * 7단계 메타 퍼즐 단어를 통째로 바꾼다 (명세 8-3). count = 단어 수.
     * 각도는 0 이상 360 미만 (12시 = 0°, 시계방향, DB CHECK ck_stage_word_angle). 화면은 시계판 바깥 고리 하나에 놓는다.
     */
    public StageContentResultResponse updateWords(Long stageId, List<WordInput> words) {
        Stage stage = stage(stageId);
        List<WordInput> list = words == null ? List.of() : words;
        if (list.size() > StageWord.MAX_PER_STAGE) {
            throw new BusinessException(ErrorCode.INVALID_WORDS);
        }
        List<StageWord> rows = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) {
            WordInput w = list.get(i);
            String word = w == null ? null : blankToNull(w.word());
            if (word == null || word.length() > StageWord.MAX_LENGTH
                    || w.angle() == null || w.angle() < 0 || w.angle() >= 360) {
                throw new BusinessException(ErrorCode.INVALID_WORDS);
            }
            rows.add(StageWord.of(stage, i + 1, word, w.angle()));
        }
        stageWordRepository.deleteByStage(stageId);
        stageWordRepository.saveAll(rows);
        return new StageContentResultResponse(stageId, rows.size());
    }

    /** 열쇠 낱말 정리. 형식이 틀리거나, 꼭 있어야 하는데 없으면 거절 (ADMIN_012) */
    private static List<String> keywords(List<String> raw, boolean required) {
        List<String> cleaned = Keywords.clean(raw);
        if (cleaned == null || (required && cleaned.isEmpty())) {
            throw new BusinessException(ErrorCode.INVALID_KEYWORDS);
        }
        return cleaned;
    }

    /**
     * 퍼즐 방(3·5단계)의 해독할 글과 해독문을 통째로 바꾼다. count = 문장(줄) 수.
     * 글 형식 · 쓸 수 있는 그림은 {@link Inscription} (1부에는 고양이 · 쥐 · 구멍 그림이 없다)
     */
    public StageContentResultResponse updateInscription(Long stageId, String inscription, String reading) {
        Stage stage = stage(stageId);
        if (stage.getStageType() != StageType.PUZZLE) {
            throw new BusinessException(ErrorCode.NOT_PUZZLE_STAGE);
        }
        Inscription parsed;
        try {
            parsed = Inscription.parse(inscription);
        } catch (IllegalArgumentException e) {
            throw new BusinessException(ErrorCode.INVALID_INSCRIPTION, e.getMessage());
        }
        stage.updateInscription(inscription.strip(), blankToNull(reading));
        int sentences = parsed.blocks().stream().mapToInt(List::size).sum();
        return new StageContentResultResponse(stageId, sentences);
    }

    // ---------- 준비 중 · 공개 (V16) ----------

    /** 방탈출 관리 화면: 1부 단계마다 준비 중인지 (단계 순) */
    @Transactional(readOnly = true)
    public List<StageStatusResponse> statuses() {
        return stageRepository.findAll().stream()
                .sorted(java.util.Comparator.comparing(Stage::getPartNo).thenComparing(Stage::getStageNo))
                .map(s -> new StageStatusResponse(s.getId(), s.getPartNo(), s.getStageNo(), s.getStageType(),
                        s.isPreparing(), s.getPreparingSince()))
                .toList();
    }

    /** 공개 (true) 또는 다시 준비 중으로 (false) */
    public StageStatusResponse setPublished(Long stageId, boolean published) {
        Stage stage = stageRepository.findById(stageId)
                .orElseThrow(() -> new BusinessException(ErrorCode.STAGE_NOT_FOUND));
        if (published) {
            stage.publish();
        } else {
            stage.markPreparing(LocalDateTime.now());
        }
        return new StageStatusResponse(stage.getId(), stage.getPartNo(), stage.getStageNo(), stage.getStageType(),
                stage.isPreparing(), stage.getPreparingSince());
    }

    /**
     * 콘텐츠를 바꾸는 메서드가 방을 꺼낼 때 쓴다: 바꾸는 순간 그 방은 준비 중이 된다 (V16).
     * 방탈출 관리 화면에서 확인한 뒤 '공개'해야 일반 회원에게 다시 열린다
     */
    private Stage stage(Long stageId) {
        Stage stage = stageRepository.findById(stageId)
                .orElseThrow(() -> new BusinessException(ErrorCode.STAGE_NOT_FOUND));
        stage.markPreparing(LocalDateTime.now());
        return stage;
    }

    /** 빈 줄은 버리고 앞뒤 공백을 지운다. 500자를 넘으면 거절 */
    private static List<String> nonBlank(List<String> texts) {
        List<String> result = texts.stream().filter(t -> t != null && !t.isBlank()).map(String::strip).toList();
        if (result.stream().anyMatch(t -> t.length() > 500)) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }
        return result;
    }

    private static String blankToNull(String text) {
        return text == null || text.isBlank() ? null : text.strip();
    }
}
