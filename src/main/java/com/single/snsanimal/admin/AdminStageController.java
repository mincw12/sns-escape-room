package com.single.snsanimal.admin;

import com.single.snsanimal.admin.dto.AnswerBlanksRequest;
import com.single.snsanimal.admin.dto.DialogueScriptRequest;
import com.single.snsanimal.admin.dto.InscriptionRequest;
import com.single.snsanimal.admin.dto.StageAnswerRequest;
import com.single.snsanimal.admin.dto.StageAnswerResponse;
import com.single.snsanimal.admin.dto.StageContentRequest;
import com.single.snsanimal.admin.dto.StageContentResultResponse;
import com.single.snsanimal.admin.dto.StageRewardRequest;
import com.single.snsanimal.admin.dto.StageWordsRequest;
import com.single.snsanimal.admin.dto.TurtleSoupContentRequest;
import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.global.security.AuthMember;
import com.single.snsanimal.stage.StageImage;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * /api/admin/** 는 ADMIN 만 (SecurityConfig). 바꾼 작업은 작업 기록에 남긴다 (정답·진상 값은 빼고).
 * 바꾸는 API 라서 먼저 POST /api/admin/reauth 로 관리자 비밀번호를 다시 확인해야 한다 (10분 유지, 아니면 ADMIN_014).
 * 원고(story/)는 공개 저장소에 없다. 단계 콘텐츠(문제 · 정답 · 힌트 · 스프 · 대본 · 보상 …)는 JSON 통째로
 * /api/admin/content/stage/{id} (AdminContentController), 여기에는 이미지만 남았다
 */
@Tag(name = "Admin - Stage", description = "관리자: 방 이미지")
@RestController
@RequestMapping("/api/admin/stages/{stageId}")
@RequiredArgsConstructor
public class AdminStageController {

    private final AdminStageService adminStageService;
    private final AdminAuditService audit;

    @GetMapping("/images")
    public List<AdminStageService.ImageInfo> images(@PathVariable Long stageId,
            @RequestParam(defaultValue = "false") boolean reward) {
        return adminStageService.images(stageId, reward);
    }

    @GetMapping("/images/{seq}")
    public ResponseEntity<byte[]> image(@PathVariable Long stageId, @PathVariable int seq) {
        var image = adminStageService.image(stageId, seq);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .contentType(MediaType.parseMediaType(image.getContentType())).body(image.getData());
    }

    @Operation(summary = "방 이미지", description = """
            문제 글 아래에 처음부터 보이는 이미지. 방마다 3장까지, 보낸 순서대로 통째로 바꾼다 (아무것도 안 보내면 모두 지움).
            files 와 alts(그림 설명, 200자 이하)는 같은 개수·같은 순서로 보낸다.
            reward=true 이면 별도 보상 그림 1장만 교체한다. PNG·JPEG·WebP를 디코딩해 검증한다. 한 장 2MB 이하. ADMIN_009 이미지 조건 어긋남""")
    @PostMapping(value = "/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public StageContentResultResponse replaceImages(@AuthenticationPrincipal AuthMember me, @PathVariable Long stageId,
                                                    @RequestPart(value = "files", required = false) List<MultipartFile> files,
                                                    // Swagger 화면에 입력칸을 보여 주려고 남겨 둔다. 값은 아래 httpRequest 에서 읽는다
                                                    @RequestParam(value = "alts", required = false) List<String> alts,
                                                    @RequestParam(defaultValue = "false") boolean reward,
                                                    HttpServletRequest httpRequest)
            throws IOException {
        List<MultipartFile> fileList = files == null ? List.of() : files;
        // @RequestParam List<String> 은 값 하나를 쉼표로 쪼갠다 ("길가, 지도 …" → 두 개) → 원래 값 그대로 읽는다
        String[] rawAlts = httpRequest.getParameterValues("alts");
        List<String> altList = rawAlts == null ? List.of() : List.of(rawAlts);
        if (fileList.size() != altList.size() || fileList.size() > StageImage.MAX_PER_STAGE) {
            throw new BusinessException(ErrorCode.INVALID_IMAGE);
        }
        List<AdminStageService.ImageUpload> uploads = new ArrayList<>();
        for (int i = 0; i < fileList.size(); i++) {
            MultipartFile file = fileList.get(i);
            if (file.isEmpty() || file.getSize() > StageImage.MAX_BYTES) { // 크기부터 보고 나서 읽는다
                throw new BusinessException(ErrorCode.INVALID_IMAGE);
            }
            uploads.add(new AdminStageService.ImageUpload(file.getBytes(), altList.get(i)));
        }
        StageContentResultResponse result = adminStageService.replaceImages(stageId, uploads, reward);
        audit.record(me.memberId(), AdminActionLog.Action.UPDATE_STAGE_IMAGES, AdminActionLog.TargetType.STAGE, stageId,
                (reward ? "보상 그림 " : "퍼즐 이미지 ") + result.getCount() + "장");
        return result;
    }
}
