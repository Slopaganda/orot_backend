package com.slop.orot;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

// 테스트가 로컬 DB에 남은 풀이를 LLM으로 채점하지 않도록 서버 시작 때의 채점 복구를 끈다
@SpringBootTest(properties = "practice.grading.resume-on-startup=false")
class OrotBackendApplicationTests {

    @Test
    void contextLoads() {
    }

}
