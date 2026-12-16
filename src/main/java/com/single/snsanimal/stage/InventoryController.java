package com.single.snsanimal.stage;

import com.single.snsanimal.global.security.AuthMember;
import com.single.snsanimal.stage.dto.InventoryResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;

/** 보관함: 탈출한 방의 보상 (1부 작업 명세 1-1) */
@Tag(name = "Inventory", description = "보관함")
@RestController
@RequestMapping("/api/inventory")
@RequiredArgsConstructor
public class InventoryController {

    private final InventoryService inventoryService;

    @Operation(summary = "내 보관함", description = "탈출한 방의 보상 (부, 단계 순). 그림은 items[].image.url 로 따로 받는다")
    @GetMapping
    public InventoryResponse inventory(@AuthenticationPrincipal AuthMember me) {
        return inventoryService.inventory(me.memberId());
    }

    @Operation(summary = "보관함 그림 한 장", description = "탈출한 방의 그림 보상만. ROOM_013 없음 (안 깬 방이어도 같은 응답)")
    @GetMapping("/{stageId}/image")
    public ResponseEntity<byte[]> image(@AuthenticationPrincipal AuthMember me, @PathVariable Long stageId,
            @RequestParam(defaultValue = "false") boolean thumbnail) {
        StageImageStorage.Content image = inventoryService.image(me.memberId(), stageId, thumbnail);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(image.getContentType()))
                // 로그인한 사람만 받는 이미지 → 공유 캐시(프록시)에는 남기지 않고 이 브라우저에만 1시간.
                // 주소에 이미지 버전(v = 행 id)이 붙어서, 관리자가 그림을 바꾸면 주소가 바뀌어 새로 받는다
                .cacheControl(CacheControl.maxAge(Duration.ofHours(1)).cachePrivate())
                .body(image.getData());
    }
}
