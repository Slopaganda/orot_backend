package com.slop.orot.global.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@Configuration
@EnableAsync
public class AsyncConfig {

    public static final String PRACTICE_GRADING_EXECUTOR = "practiceGradingExecutor";
    public static final String COMPANY_EVALUATION_EXECUTOR = "companyEvaluationExecutor";
    public static final String CHATBOT_SYNC_EXECUTOR = "chatbotSyncExecutor";

    /**
     * 연습 문제 채점을 요청 밖에서 돌리는 실행기
     * 정해진 수만큼만 동시에 채점하고, 나머지 풀이는 줄을 서서 기다린다.
     * 동시에 여러 건을 채점하면 답이 오래 걸리는 풀이 하나가 뒤의 풀이를 모두 막지 않는다.
     *
     * @param concurrency 동시에 채점할 풀이 수 (practice.grading.concurrency)
     * @return 채점 전용 실행기
     * */
    @Bean(PRACTICE_GRADING_EXECUTOR)
    public ThreadPoolTaskExecutor practiceGradingExecutor(
            @Value("${practice.grading.concurrency}") int concurrency) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(concurrency);
        executor.setMaxPoolSize(concurrency);
        executor.setThreadNamePrefix("practice-grading-");

        return executor;
    }

    /**
     * 기업 문제 풀이 AI 평가(EVAL)를 스케줄러 밖에서 돌리는 실행기
     *
     * @param concurrency 동시에 평가할 풀이 수 (company.evaluation.concurrency)
     * @return 평가 전용 실행기
     * */
    @Bean(COMPANY_EVALUATION_EXECUTOR)
    public ThreadPoolTaskExecutor companyEvaluationExecutor(
            @Value("${company.evaluation.concurrency}") int concurrency) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(concurrency);
        executor.setMaxPoolSize(concurrency);
        executor.setThreadNamePrefix("company-evaluation-");

        return executor;
    }

    /**
     * 챗봇 검색 글을 원본과 맞추는 일을 스케줄러 밖에서 돌리는 실행기
     *
     * @return 한 번에 하나만 돌리는 실행기
     * */
    @Bean(CHATBOT_SYNC_EXECUTOR)
    public ThreadPoolTaskExecutor chatbotSyncExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(1);
        executor.setMaxPoolSize(1);
        executor.setThreadNamePrefix("chatbot-sync-");

        return executor;
    }
}
