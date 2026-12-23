package com.slop.orot.domain.statistics.service;

import com.slop.orot.domain.statistics.repository.StatisticsEvaluationRepository;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class StatisticsCompletionServiceTest {

    private final StatisticsEvaluationRepository repository = mock(StatisticsEvaluationRepository.class);
    private final CompetencyRefreshService refreshService = mock(CompetencyRefreshService.class);
    private final StatisticsCompletionService service = new StatisticsCompletionService(repository, refreshService);

    @Test
    void 연습_제출에서_실제_사용자를_찾아_갱신한다() {
        given(repository.findCompletedPracticeUserId(7L)).willReturn(Optional.of(31L));
        service.refreshPractice(7L);
        verify(refreshService).refresh(31L);
        verify(repository, never()).findCompletedCompanyUserId(7L);
    }

    @Test
    void 같은_숫자의_기업_평가_ID를_연습_제출_ID와_구분한다() {
        given(repository.findCompletedCompanyUserId(7L)).willReturn(Optional.of(42L));
        service.refreshCompany(7L);
        verify(refreshService).refresh(42L);
        verify(repository, never()).findCompletedPracticeUserId(7L);
    }

    @Test
    void 원본이_없거나_정상완료가_아니면_갱신하지_않는다() {
        service.refreshPractice(7L);
        service.refreshCompany(7L);
        verifyNoInteractions(refreshService);
    }
}
