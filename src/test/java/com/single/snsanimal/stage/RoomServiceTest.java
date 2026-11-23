package com.single.snsanimal.stage;

import com.single.snsanimal.member.Member;
import com.single.snsanimal.stage.dto.RoomResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.BeanUtils;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

@ExtendWith(MockitoExtension.class)
class RoomServiceTest {

    @Mock StageProgressRepository stageProgressRepository;

    private static Stage stage() {
        Stage stage = BeanUtils.instantiateClass(Stage.class);
        ReflectionTestUtils.setField(stage, "id", 1L);
        ReflectionTestUtils.setField(stage, "stageNo", 1);
        ReflectionTestUtils.setField(stage, "animalCode", "RAT");
        ReflectionTestUtils.setField(stage, "animalName", "쥐");
        ReflectionTestUtils.setField(stage, "title", "쥐의 방");
        ReflectionTestUtils.setField(stage, "puzzle", "퍼즐 본문");
        return stage;
    }

    @Test
    void 지금_있는_방과_퍼즐을_돌려준다() {
        Member member = Member.signup("user1", "user1@test.com", "hash", "user1");
        given(stageProgressRepository.findInProgressWithStage(1L))
                .willReturn(Optional.of(StageProgress.start(member, stage(), LocalDateTime.now())));

        RoomResponse room = new RoomService(stageProgressRepository).currentRoom(1L);

        assertThat(room.getStage().getAnimalCode()).isEqualTo("RAT");
        assertThat(room.getPuzzle()).isEqualTo("퍼즐 본문");
    }

    @Test
    void 모든_방을_탈출했으면_빈_응답() {
        given(stageProgressRepository.findInProgressWithStage(1L)).willReturn(Optional.empty());

        RoomResponse room = new RoomService(stageProgressRepository).currentRoom(1L);

        assertThat(room.getStage()).isNull();
        assertThat(room.getPuzzle()).isNull();
    }
}
