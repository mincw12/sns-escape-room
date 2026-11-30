package com.single.snsanimal.stage;

import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.stage.dto.InventoryItemResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.BeanUtils;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class InventoryServiceTest {

    @Mock StageRewardRepository stageRewardRepository;
    @Mock StageImageRepository stageImageRepository;
    @Mock StageProgressRepository stageProgressRepository;
    @InjectMocks InventoryService inventoryService;

    private static Stage stage(long id, int no) {
        Stage stage = BeanUtils.instantiateClass(Stage.class);
        ReflectionTestUtils.setField(stage, "id", id);
        ReflectionTestUtils.setField(stage, "partNo", 1);
        ReflectionTestUtils.setField(stage, "stageNo", no);
        return stage;
    }

    private static StageImageRepository.Info info(int seq, String alt) {
        return new StageImageRepository.Info() {
            public int getSeq() { return seq; }
            public String getAltText() { return alt; }
        };
    }

    @Test
    void 탈출한_방의_보상을_보여_준다_카드는_바늘_그림은_시각과_그림_주소() {
        Stage first = stage(1L, 1);
        Stage second = stage(2L, 2);
        given(stageRewardRepository.findEarned(7L)).willReturn(List.of(
                StageReward.card(first, "시침", ClockHand.HOUR),
                StageReward.picture(second, "2단계 그림", LocalTime.of(12, 10, 30))));
        given(stageImageRepository.findInfos(2L)).willReturn(List.of(info(1, "주문 화면"), info(2, "다른 그림")));

        List<InventoryItemResponse> items = inventoryService.inventory(7L).getItems();

        assertThat(items).extracting(InventoryItemResponse::getName).containsExactly("시침", "2단계 그림");
        InventoryItemResponse card = items.get(0);
        assertThat(card.getHand()).isEqualTo(ClockHand.HOUR);
        assertThat(card.getImage()).isNull();
        InventoryItemResponse picture = items.get(1);
        assertThat(picture.getClockTime()).isEqualTo("12:10:30");
        assertThat(picture.getImage().getUrl()).isEqualTo("/api/inventory/2/image");
        assertThat(picture.getImage().getAlt()).isEqualTo("주문 화면"); // 1번 이미지
        verify(stageImageRepository, never()).findInfos(1L); // 카드는 이미지를 찾지 않는다
    }

    @Test
    void 그림_속_시계_위치가_있으면_함께_준다() {
        Stage second = stage(2L, 2);
        StageReward picture = StageReward.picture(second, "2단계 그림", null);
        picture.changeClockPosition(0.5, 0.204, 0.072);
        given(stageRewardRepository.findEarned(7L)).willReturn(List.of(picture));
        given(stageImageRepository.findInfos(2L)).willReturn(List.of());

        InventoryItemResponse item = inventoryService.inventory(7L).getItems().get(0);

        assertThat(item.getClock().getX()).isEqualTo(0.5);
        assertThat(item.getClock().getY()).isEqualTo(0.204);
        assertThat(item.getClock().getRadius()).isEqualTo(0.072);
    }

    @Test
    void 그림이_아직_없으면_그림_주소는_비워_둔다() {
        Stage second = stage(2L, 2);
        given(stageRewardRepository.findEarned(7L)).willReturn(List.of(StageReward.picture(second, "2단계 그림", null)));
        given(stageImageRepository.findInfos(2L)).willReturn(List.of());

        InventoryItemResponse picture = inventoryService.inventory(7L).getItems().get(0);

        assertThat(picture.getImage()).isNull();
        assertThat(picture.getClockTime()).isNull();
    }

    @Test
    void 탈출한_방의_그림_보상만_받을_수_있다() {
        Stage second = stage(2L, 2);
        StageImageRepository.Content content = mock(StageImageRepository.Content.class);
        given(stageRewardRepository.findById(2L)).willReturn(Optional.of(StageReward.picture(second, "그림", null)));
        given(stageProgressRepository.existsByMemberIdAndStageIdAndStatus(7L, 2L, StageProgressStatus.ESCAPED)).willReturn(true);
        given(stageImageRepository.findContent(2L, 1)).willReturn(Optional.of(content));

        assertThat(inventoryService.image(7L, 2L)).isSameAs(content);
    }

    @Test
    void 안_깬_방이나_카드_보상의_그림은_받을_수_없다() {
        Stage first = stage(1L, 1);
        Stage second = stage(2L, 2);
        given(stageRewardRepository.findById(2L)).willReturn(Optional.of(StageReward.picture(second, "그림", null)));
        given(stageRewardRepository.findById(1L)).willReturn(Optional.of(StageReward.card(first, "시침", ClockHand.HOUR)));
        given(stageProgressRepository.existsByMemberIdAndStageIdAndStatus(7L, 2L, StageProgressStatus.ESCAPED)).willReturn(false);
        given(stageProgressRepository.existsByMemberIdAndStageIdAndStatus(7L, 1L, StageProgressStatus.ESCAPED)).willReturn(true);

        assertThatThrownBy(() -> inventoryService.image(7L, 2L))
                .extracting("errorCode").isEqualTo(ErrorCode.ITEM_IMAGE_NOT_FOUND);
        assertThatThrownBy(() -> inventoryService.image(7L, 1L))
                .extracting("errorCode").isEqualTo(ErrorCode.ITEM_IMAGE_NOT_FOUND);
        verify(stageImageRepository, never()).findContent(anyLong(), anyInt());
    }

    @Test
    void 보상이_없는_방이면_알림도_없다() {
        Stage first = stage(1L, 1);
        given(stageRewardRepository.findById(1L)).willReturn(Optional.empty());

        assertThat(inventoryService.rewardOf(first)).isNull();
    }
}
