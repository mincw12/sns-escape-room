package com.single.snsanimal.stage;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface StageImageRepository extends JpaRepository<StageImage, Long> {

    /** 이미지 데이터 없이 순서와 설명 글만 (방 화면 목록용) */
    interface Info {
        int getSeq();

        String getAltText();
    }

    /** 이미지 한 장의 형식과 데이터 (내려줄 때) */
    interface Content {
        String getContentType();

        byte[] getData();
    }

    @Query("select i.seq as seq, i.altText as altText from StageImage i where i.stage.id = :stageId order by i.seq")
    List<Info> findInfos(@Param("stageId") Long stageId);

    @Query("select i.contentType as contentType, i.data as data from StageImage i where i.stage.id = :stageId and i.seq = :seq")
    Optional<Content> findContent(@Param("stageId") Long stageId, @Param("seq") int seq);

    /** 관리자가 이미지를 통째로 바꿀 때 */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from StageImage i where i.stage.id = :stageId")
    void deleteByStage(@Param("stageId") Long stageId);
}
