package com.single.snsanimal.stage;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface StageImageRepository extends JpaRepository<StageImage, Long>, StageImageStorage {

    @Query("select i.id as id, i.seq as seq, i.altText as altText from StageImage i where i.stage.id = :stageId and i.seq > 0 order by i.seq")
    List<Info> findInfos(@Param("stageId") Long stageId);

    @Query("select i.contentType as contentType, i.data as data from StageImage i where i.stage.id = :stageId and i.seq = :seq")
    Optional<Content> findContent(@Param("stageId") Long stageId, @Param("seq") int seq);

    @Query("select i.id as id, i.seq as seq, i.altText as altText from StageImage i where i.stage.id = :stageId and i.seq = 0")
    Optional<Info> findReward(@Param("stageId") Long stageId);

    @Query("select i.thumbnail from StageImage i where i.stage.id = :stageId and i.seq = 0 and i.thumbnail is not null")
    Optional<byte[]> findThumbnailData(@Param("stageId") Long stageId);

    /** 보상 그림의 썸네일. 형식(PNG · JPEG)은 저장하지 않고 데이터 앞부분으로 판별한다 */
    @Override
    default Optional<Content> findThumbnail(Long stageId) {
        return findThumbnailData(stageId)
                .map(data -> new StageImageStorage.Bytes(ImageProcessor.thumbnailContentType(data), data));
    }

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from StageImage i where i.stage.id = :stageId and i.seq = 0")
    void deleteReward(@Param("stageId") Long stageId);

    /** 관리자가 퍼즐 이미지를 통째로 바꿀 때 */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from StageImage i where i.stage.id = :stageId and i.seq > 0")
    void deleteByStage(@Param("stageId") Long stageId);
}
