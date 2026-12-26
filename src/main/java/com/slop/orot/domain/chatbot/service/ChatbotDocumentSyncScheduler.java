package com.slop.orot.domain.chatbot.service;

import com.slop.orot.global.config.AsyncConfig;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 1분마다 챗봇 검색 글을 원본과 맞춘다.
 * OpenAI를 기다릴 수 있어서, 문제 자동 마감과 같이 쓰는 스케줄러 스레드 대신 실행기에서 돌린다.
 */
@Slf4j
@Component
public class ChatbotDocumentSyncScheduler {

    private final ChatbotDocumentSyncService syncService;
    private final TaskExecutor executor;

    // 앞 차례가 아직 끝나지 않았으면 이번 차례는 건너뛴다
    private final AtomicBoolean running = new AtomicBoolean();

    public ChatbotDocumentSyncScheduler(ChatbotDocumentSyncService syncService,
                                        @Qualifier(AsyncConfig.CHATBOT_SYNC_EXECUTOR) TaskExecutor executor) {
        this.syncService = syncService;
        this.executor = executor;
    }

    @Scheduled(initialDelay = 10_000, fixedDelay = 60_000)
    public void run() {
        if (!running.compareAndSet(false, true)) {
            return;
        }
        try {
            executor.execute(this::sync);
        } catch (RuntimeException e) {
            running.set(false);
            log.warn("챗봇 검색 글 맞추기를 실행기에 넘기지 못했습니다.", e);
        }
    }

    private void sync() {
        try {
            syncService.sync();
        } catch (RuntimeException e) {
            // 테이블이나 API 키가 없는 환경에서는 매번 실패한다. 로그가 길어지지 않게 한 줄만 남긴다
            log.warn("챗봇 검색 글을 맞추지 못했습니다. 1분 뒤 다시 합니다. 원인: {}", e.toString());
        } finally {
            running.set(false);
        }
    }
}
