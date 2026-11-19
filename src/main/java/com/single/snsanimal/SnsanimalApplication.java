package com.single.snsanimal;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import java.util.TimeZone;

@SpringBootApplication
public class SnsanimalApplication {

    public static void main(String[] args) {
        // 출석 날짜·인증 만료 등 "지금/오늘" 판단을 한국 시간 기준으로 고정.
        // AWS 서버는 기본이 UTC라 이걸 안 하면 오전 9시에 날짜가 바뀐다.
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Seoul"));
        SpringApplication.run(SnsanimalApplication.class, args);
    }

}
