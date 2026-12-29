package com.single.snsanimal.admin;

import com.single.snsanimal.admin.dto.AdminMysteryImageRequest;
import com.single.snsanimal.admin.dto.AdminMysteryImageResponse;
import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.mystery.ImageReveal;
import com.single.snsanimal.mystery.MysteryCaseRepository;
import com.single.snsanimal.mystery.MysteryClue;
import com.single.snsanimal.mystery.MysteryClueRepository;
import com.single.snsanimal.mystery.MysteryImage;
import com.single.snsanimal.mystery.MysteryImageRepository;
import com.single.snsanimal.mystery.MysteryNpc;
import com.single.snsanimal.mystery.MysteryPlay;
import com.single.snsanimal.mystery.dto.MysteryImageOverlay;
import com.single.snsanimal.stage.ImageFormat;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

/**
 * 사건 그림 (V30, PLAN.md 6-8 ③): 관리자가 올리고 · 바꾸고 · 지운다. 그림은 정답 단서라 내용 JSON 과 따로 DB 에.
 * 같은 key 로 올리면 옛 행을 지우고 새 행 (id 가 바뀌어 플레이어 쪽 캐시가 갱신된다)
 */
@Service
@RequiredArgsConstructor
@Transactional
public class AdminMysteryImageService {

    private final MysteryCaseRepository caseRepository;
    private final MysteryClueRepository clueRepository;
    private final com.single.snsanimal.mystery.MysteryNpcRepository npcRepository;
    private final MysteryImageRepository imageRepository;
    private final JsonMapper jsonMapper;

    @Transactional(readOnly = true)
    public List<AdminMysteryImageResponse> images(Long caseId) {
        assertCase(caseId);
        return imageRepository.findMetaByCaseId(caseId).stream()
                .map(m -> new AdminMysteryImageResponse(m.id(), m.imageKey(), m.reveal(), m.clueKey(), m.alt(),
                        read(m.overlays()), m.size()))
                .toList();
    }

    /**
     * 올리기 (같은 key 면 바꾸기). PNG · JPEG · WebP 2MB 까지 (파일 앞부분으로 판별, ADMIN_009).
     * CLUE 는 사건에 있는 단서 key, 누르는 자리(HOTSPOT)는 진실 엔딩 뒤 그림(ENDING)에만 (ADMIN_020)
     */
    public AdminMysteryImageResponse upload(Long caseId, AdminMysteryImageRequest request, byte[] data) {
        assertCase(caseId);
        if (data == null || data.length == 0 || data.length > MysteryImage.MAX_BYTES) {
            throw new BusinessException(ErrorCode.INVALID_IMAGE);
        }
        ImageFormat format = ImageFormat.detect(data).orElseThrow(() -> new BusinessException(ErrorCode.INVALID_IMAGE));
        ImageReveal reveal = request.getReveal();
        String clue = request.getClue() == null || request.getClue().isBlank() ? null : request.getClue().strip();
        if (reveal.keyed() != (clue != null)) {
            throw invalid("clue 는 단서 그림(CLUE)에 단서 key, 인물 그림(AVATAR)에 인물 key (뮤즈는 muse) 로만 적습니다.");
        }
        if (reveal == ImageReveal.AVATAR && !MysteryPlay.MUSE_AVATAR.equals(clue)
                && npcRepository.findByCaseId(caseId).stream().map(MysteryNpc::getContentKey).noneMatch(clue::equals)) {
            throw invalid("인물 '" + clue + "' 가 사건에 없습니다. 내용을 먼저 넣으세요.");
        }
        if (reveal == ImageReveal.CLUE && clueRepository.findByCaseId(caseId).stream().map(MysteryClue::getContentKey).noneMatch(clue::equals)) {
            throw invalid("단서 '" + clue + "' 가 사건에 없습니다. 내용을 먼저 넣으세요.");
        }
        List<MysteryImageOverlay> overlays = request.getOverlays() == null ? List.of() : request.getOverlays();
        for (MysteryImageOverlay o : overlays) {
            if ("TEXT".equals(o.getKind()) && (o.getText() == null || o.getText().isBlank())) {
                throw invalid("글자 겹치기(TEXT)에는 text 가 필요합니다.");
            }
            if ("TEXT".equals(o.getKind()) && (o.getW() != null || o.getH() != null) && !box(o)) {
                throw invalid("글자 상자(TEXT 에 w · h)는 그림 안의 w × h 영역이어야 합니다.");
            }
            if ("CLOCK".equals(o.getKind()) && (o.getText() == null || !CLOCK.matcher(o.getText().strip()).matches() || o.getSize() == null)) {
                throw invalid("시계(CLOCK)는 text = '3:00' 처럼 시:분 (뒤에 ' 15' 처럼 흐리게 겹칠 숫자 하나까지)과 size(반지름)가 필요합니다.");
            }
            if ("MUSE".equals(o.getKind()) && !com.single.snsanimal.mystery.MuseTokens.isTokens(o.getText())) {
                throw invalid("뮤즈어 겹치기(MUSE)의 text 는 'cat sleep:past' 처럼 그림 id(영문 소문자 · _) 또는 id:past|future|ban 을 공백으로 이은 한 줄입니다 (12개까지).");
            }
            if ("HOTSPOT".equals(o.getKind())) {
                if (reveal != ImageReveal.ENDING) {
                    throw invalid("누르는 자리(HOTSPOT)는 진실 엔딩 뒤 그림(ENDING)에만 둘 수 있습니다.");
                }
                if (o.getW() == null || o.getH() == null || o.getW() <= 0 || o.getH() <= 0
                        || o.getX() + o.getW() > 1 || o.getY() + o.getH() > 1) {
                    throw invalid("누르는 자리(HOTSPOT)는 그림 안의 w × h 영역이어야 합니다.");
                }
            }
        }
        String key = request.getKey().strip();
        imageRepository.deleteByCaseIdAndImageKey(caseId, key);
        MysteryImage saved = imageRepository.saveAndFlush(MysteryImage.of(caseId, key, reveal, clue, request.getAlt().strip(),
                overlays.isEmpty() ? null : jsonMapper.writeValueAsString(overlays), format.contentType(), data));
        return new AdminMysteryImageResponse(saved.getId(), key, reveal, clue, saved.getAlt(), overlays, data.length);
    }

    /** 관리자 미리보기 (데이터) */
    @Transactional(readOnly = true)
    public MysteryImage image(Long caseId, Long imageId) {
        return imageRepository.findByIdAndCaseId(imageId, caseId)
                .orElseThrow(() -> new BusinessException(ErrorCode.MYSTERY_TARGET_NOT_AVAILABLE));
    }

    /** 지우기 (없으면 그대로). 지운 수 */
    public int delete(Long caseId, String key) {
        assertCase(caseId);
        return imageRepository.deleteByCaseIdAndImageKey(caseId, key);
    }

    private static final java.util.regex.Pattern CLOCK = java.util.regex.Pattern.compile("^([1-9]|1[0-2]):[0-5][0-9]( [0-9]{1,2})?$");

    /** 그림 안의 w × h 영역 */
    private static boolean box(MysteryImageOverlay o) {
        return o.getW() != null && o.getH() != null && o.getW() > 0 && o.getH() > 0
                && o.getX() + o.getW() <= 1 && o.getY() + o.getH() <= 1;
    }

    private void assertCase(Long caseId) {
        if (!caseRepository.existsById(caseId)) {
            throw new BusinessException(ErrorCode.MYSTERY_CASE_NOT_FOUND);
        }
    }

    private List<MysteryImageOverlay> read(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return List.of(jsonMapper.readValue(json, MysteryImageOverlay[].class));
        } catch (JacksonException e) {
            return List.of();
        }
    }

    private static BusinessException invalid(String message) {
        return new BusinessException(ErrorCode.INVALID_MYSTERY, message);
    }
}
