package com.slop.orot.domain.practice.event;

import com.slop.orot.domain.practice.service.PracticeGradingService;
import com.slop.orot.global.config.AsyncConfig;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class PracticeGradingListener {

    private final PracticeGradingService practiceGradingService;
    private final boolean resumeOnStartup;

    public PracticeGradingListener(
            PracticeGradingService practiceGradingService,
            @Value("${practice.grading.resume-on-startup}") boolean resumeOnStartup
            ) {
        this.practiceGradingService = practiceGradingService;
        this.resumeOnStartup = resumeOnStartup;
    }

    /**
     * 풀이 제출이나 다시 채점 요청이 DB에 반영된 뒤에 채점을 시작한다.
     * 요청은 채점을 기다리지 않고 바로 응답하고, 채점은 채점 전용 스레드에서 돈다.
     * 요청이 롤백되면 채점도 시작하지 않는다.
     *
     * @param practiceGradingRequestedEvent 채점할 풀이의 ID가 담긴 알림
     * */
    @Async(AsyncConfig.PRACTICE_GRADING_EXECUTOR)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onGradingRequested(PracticeGradingRequestedEvent practiceGradingRequestedEvent) {
        practiceGradingService.grade(practiceGradingRequestedEvent.practiceSubmissionId());
    }

    /**
     * 서버가 켜지면 평가 중에 멈춰 있는 풀이를 다시 채점한다.
     * 채점 전용 스레드 하나에서 순서대로 돌기 때문에 서버 시작을 늦추지 않는다.
     * practice.grading.resume-on-startup 설정이 false면 하지 않는다.
     * */
    @Async(AsyncConfig.PRACTICE_GRADING_EXECUTOR)
    @EventListener(ApplicationReadyEvent.class)
    public void onApplicationReady() {
        if (!resumeOnStartup) {
            return;
        }

        practiceGradingService.resumeUnfinished();
    }
}
