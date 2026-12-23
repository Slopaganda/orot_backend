package com.slop.orot.domain.statistics.event;

import com.slop.orot.domain.statistics.config.StatisticsExecutionConfig;
import com.slop.orot.domain.statistics.service.StatisticsCompletionService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.TaskExecutor;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayDeque;
import java.util.Queue;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class StatisticsCompletionListenerTest {

    private final StatisticsCompletionService completionService = mock(StatisticsCompletionService.class);
    private final Queue<Runnable> tasks = new ArrayDeque<>();
    private boolean reject;
    private AnnotationConfigApplicationContext context;
    private TransactionTemplate transaction;

    @BeforeEach
    void setUp() {
        context = new AnnotationConfigApplicationContext();
        context.register(TransactionConfig.class, StatisticsCompletionListener.class);
        context.registerBean(StatisticsCompletionService.class, () -> completionService);
        context.registerBean(StatisticsExecutionConfig.REFRESH_EXECUTOR, TaskExecutor.class, () -> task -> {
            if (reject) {
                throw new TaskRejectedException("대기열 포화");
            }
            tasks.add(task);
        });
        context.refresh();
        transaction = new TransactionTemplate(new CallbackTransactionManager());
    }

    @AfterEach
    void close() {
        context.close();
    }

    @Test
    void 커밋_이전에는_전달하지_않고_커밋_이후에만_통계를_실행한다() {
        transaction.executeWithoutResult(status -> {
            context.publishEvent(new PracticeEvaluationCompletedEvent(7L));
            assertThat(tasks).isEmpty();
            verifyNoInteractions(completionService);
        });
        assertThat(tasks).hasSize(1);
        verifyNoInteractions(completionService);
        tasks.remove().run();
        verify(completionService).refreshPractice(7L);
    }

    @Test
    void 기업_평가는_기업_처리기로_전달한다() {
        transaction.executeWithoutResult(status -> context.publishEvent(new CompanyEvaluationCompletedEvent(7L)));
        tasks.remove().run();
        verify(completionService).refreshCompany(7L);
    }

    @Test
    void 롤백되면_작업을_전달하지_않는다() {
        transaction.executeWithoutResult(status -> {
            context.publishEvent(new PracticeEvaluationCompletedEvent(7L));
            status.setRollbackOnly();
        });
        assertThat(tasks).isEmpty();
        verifyNoInteractions(completionService);
    }

    @Test
    void 트랜잭션_없이_발행한_이벤트는_실행하지_않는다() {
        context.publishEvent(new CompanyEvaluationCompletedEvent(7L));
        assertThat(tasks).isEmpty();
        verifyNoInteractions(completionService);
    }

    @Test
    void 실행기_포화가_커밋한_평가_호출자로_전파되지_않는다() {
        reject = true;
        assertThatNoException().isThrownBy(() -> transaction.executeWithoutResult(
                status -> context.publishEvent(new PracticeEvaluationCompletedEvent(7L))));
        assertThat(tasks).isEmpty();
        verifyNoInteractions(completionService);
    }

    @Test
    void 통계_저장_실패를_격리하고_다음_작업은_계속_실행한다() {
        doThrow(new IllegalStateException("DB 장애")).when(completionService).refreshPractice(7L);
        transaction.executeWithoutResult(status -> {
            context.publishEvent(new PracticeEvaluationCompletedEvent(7L));
            context.publishEvent(new CompanyEvaluationCompletedEvent(8L));
        });
        assertThatNoException().isThrownBy(() -> tasks.remove().run());
        tasks.remove().run();
        verify(completionService).refreshCompany(8L);
    }

    @Configuration
    @EnableTransactionManagement
    static class TransactionConfig { }

    // 실제 Spring 트랜잭션 동기화를 사용한다. DB 저장·롤백 자체는 별도 통합 검증 대상이다.
    static class CallbackTransactionManager extends AbstractPlatformTransactionManager {
        @Override protected Object doGetTransaction() { return new Object(); }
        @Override protected void doBegin(Object transaction, TransactionDefinition definition) { }
        @Override protected void doCommit(DefaultTransactionStatus status) { }
        @Override protected void doRollback(DefaultTransactionStatus status) { }
    }
}
