package com.single.snsanimal.admin;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ContentVersionRepository extends JpaRepository<ContentVersion, Long> {

    /** 그 대상의 버전 (새것부터) */
    List<ContentVersion> findByTargetAndTargetIdOrderByIdDesc(ContentTarget target, Long targetId);

    boolean existsByTargetAndTargetId(ContentTarget target, Long targetId);
}
