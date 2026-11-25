package com.single.snsanimal.admin;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

/** 관리자 작업 기록. 저장과 조회만 쓴다 (지우는 API 는 만들지 않는다) */
public interface AdminActionLogRepository extends JpaRepository<AdminActionLog, Long> {

    @Query(value = "select l from AdminActionLog l join fetch l.admin order by l.id desc",
            countQuery = "select count(l) from AdminActionLog l")
    Page<AdminActionLog> findRecent(Pageable pageable);
}
