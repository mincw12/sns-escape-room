package com.single.snsanimal.mystery;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface MysteryImageRepository extends JpaRepository<MysteryImage, Long> {

    /** 그림 데이터 없이 한 줄 (크기는 MySQL LENGTH — JPQL 길이 함수는 바이너리를 받지 않는다) */
    interface MetaRow {
        Long getId();

        String getImageKey();

        String getReveal();

        String getClueKey();

        String getAlt();

        String getOverlays();

        Long getSize();
    }

    @Query(value = """
            SELECT id, image_key AS imageKey, reveal, clue_key AS clueKey, alt, overlays, LENGTH(data) AS size
            FROM mystery_image WHERE case_id = :caseId ORDER BY image_key
            """, nativeQuery = true)
    List<MetaRow> findMetaRows(@Param("caseId") Long caseId);

    /** 그림 데이터 없이 (판 화면마다 읽는다) */
    default List<MysteryImageMeta> findMetaByCaseId(Long caseId) {
        return findMetaRows(caseId).stream().map(r -> new MysteryImageMeta(r.getId(), r.getImageKey(),
                ImageReveal.valueOf(r.getReveal()), r.getClueKey(), r.getAlt(), r.getOverlays(),
                r.getSize() == null ? 0 : r.getSize())).toList();
    }

    Optional<MysteryImage> findByIdAndCaseId(Long id, Long caseId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from MysteryImage i where i.caseId = :caseId and i.imageKey = :imageKey")
    int deleteByCaseIdAndImageKey(@Param("caseId") Long caseId, @Param("imageKey") String imageKey);
}
