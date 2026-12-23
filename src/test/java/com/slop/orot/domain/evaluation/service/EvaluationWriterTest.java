package com.slop.orot.domain.evaluation.service;

import com.slop.orot.domain.evaluation.dto.EvaluationDetails;
import com.slop.orot.domain.evaluation.entity.Evaluation;
import com.slop.orot.domain.evaluation.entity.EvaluationStatus;
import com.slop.orot.domain.evaluation.repository.EvaluationRepository;
import com.slop.orot.domain.evaluation.support.EvaluationRetryPolicy;
import com.slop.orot.domain.statistics.event.CompanyEvaluationCompletedEvent;
import com.slop.orot.domain.submission.entity.Submission;
import com.slop.orot.domain.submission.entity.SubmissionStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.ApplicationEventPublisher;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class EvaluationWriterTest {

    private final EvaluationRepository repository = mock(EvaluationRepository.class);
    private final ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);
    private final EvaluationWriter writer = new EvaluationWriter(repository, mock(EvaluationRetryPolicy.class),
            JsonMapper.builder().build(), publisher);
    private final EvaluationDetails details = new EvaluationDetails(null, null, null);
    private Evaluation evaluation;

    @BeforeEach
    void setUp() {
        Submission submission = Submission.builder().build();
        submission.submit("답안", null, "익명1", LocalDateTime.of(2026, 12, 23, 12, 0));
        submission.startEvaluation();
        evaluation = Evaluation.builder().submission(submission).build();
        given(repository.findByIdForUpdate(7L)).willReturn(Optional.of(evaluation));
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void 정상_완료는_통과_여부와_무관하게_이벤트를_발행한다(boolean passed) {
        writer.complete(7L, passed, "기업 총평", "공개 피드백", details, "model");
        assertThat(evaluation.getStatus()).isEqualTo(EvaluationStatus.DONE);
        assertThat(evaluation.getSubmission().getStatus())
                .isEqualTo(passed ? SubmissionStatus.PASSED : SubmissionStatus.FAILED);
        verify(publisher).publishEvent(new CompanyEvaluationCompletedEvent(7L));
    }

    @Test
    void 완료된_평가를_다시_호출해도_이벤트는_한번만_발행한다() {
        writer.complete(7L, true, "기업 총평", "공개 피드백", details, "model");
        writer.complete(7L, true, "다른 총평", "다른 피드백", details, "model");
        verify(publisher).publishEvent(new CompanyEvaluationCompletedEvent(7L));
        assertThat(evaluation.getSummary()).isEqualTo("기업 총평");
    }

    @Test
    void 부적합은_정상_완료_이벤트를_발행하지_않는다() {
        writer.invalidate(7L, "부적합", details, "model");
        assertThat(evaluation.getStatus()).isEqualTo(EvaluationStatus.INVALID);
        verifyNoInteractions(publisher);
    }

    @Test
    void 평가_오류에는_정상_완료_이벤트를_발행하지_않는다() {
        writer.recordFailure(7L);
        verifyNoInteractions(publisher);
    }
}
