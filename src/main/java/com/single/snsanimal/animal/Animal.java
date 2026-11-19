package com.single.snsanimal.animal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 동물 8마리 (마스터 데이터, V2 시드). id는 시드에서 직접 지정하므로 @GeneratedValue 없음 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Animal {

    @Id
    private Long id;

    @Column(nullable = false, unique = true, length = 20)
    private String code;

    @Column(nullable = false, length = 20)
    private String name;

    @Column(nullable = false, length = 100)
    private String description;

    @Column(nullable = false)
    private int displayOrder;

    @Column(nullable = false)
    private String faceUrl;

    @Column(nullable = false)
    private String defaultBodyUrl;
}
