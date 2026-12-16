package com.single.snsanimal.stage;

import java.util.List;
import java.util.Optional;

/** 방 단위로 이미지 목록, 원본, 미리보기를 분리해서 읽는 저장소. */
public interface StageImageStorage {

    /** 이미지 데이터 없이 순서와 설명 글만 (방 화면 목록용) */
    interface Info {
        /** 행 id. 그림을 바꾸면 새 행이 생겨서 바뀐다 → 이미지 주소의 버전(v)으로 쓴다 */
        long getId();

        int getSeq();

        String getAltText();
    }

    /** 이미지 한 장의 형식과 데이터 (내려줄 때) */
    interface Content {
        String getContentType();

        byte[] getData();
    }

    /** 쿼리 프로젝션이 아닌 곳에서 만든 Content (썸네일처럼 형식을 데이터로 판별할 때) */
    record Bytes(String contentType, byte[] data) implements Content {
        @Override
        public String getContentType() {
            return contentType;
        }

        @Override
        public byte[] getData() {
            return data;
        }
    }

    List<Info> findInfos(Long stageId);
    Optional<Info> findReward(Long stageId);
    Optional<Content> findContent(Long stageId, int seq);
    Optional<Content> findThumbnail(Long stageId);
    void deleteReward(Long stageId);
    void deleteByStage(Long stageId);
    <S extends StageImage> List<S> saveAll(Iterable<S> images);
}
