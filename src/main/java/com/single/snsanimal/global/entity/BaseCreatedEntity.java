package com.single.snsanimal.global.entity;

import jakarta.persistence.Column;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;

/**
 * created_at 만 자동으로 채우는 공통 부모. 한 번 쓰고 수정하지 않는 기록성 테이블용
 * (answer_attempt, turtle_soup_question, email_verification 등).
 * 수정되는 테이블은 updated_at 까지 있는 BaseTimeEntity 를 쓴다.
 * JpaConfig 의 @EnableJpaAuditing 이 있어야 동작한다.
 */
@Getter
@MappedSuperclass
@EntityListeners(AuditingEntityListener.class)
public abstract class BaseCreatedEntity {

    @CreatedDate
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
