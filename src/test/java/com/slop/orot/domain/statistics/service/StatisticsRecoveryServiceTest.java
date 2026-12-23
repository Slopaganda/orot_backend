package com.slop.orot.domain.statistics.service;

import com.slop.orot.domain.statistics.repository.StatisticsUserRepository;
import com.slop.orot.domain.statistics.support.StatisticsRecoveryResult;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class StatisticsRecoveryServiceTest {

    private final StatisticsUserRepository repository = mock(StatisticsUserRepository.class);
    private final CompetencyRefreshService refresh = mock(CompetencyRefreshService.class);
    private final StatisticsRecoveryService service = new StatisticsRecoveryService(repository, refresh, 2);
    private final PageRequest page = PageRequest.of(0, 2);

    @Test
    void 사용자가_없으면_평가나_통계를_조회하지_않는다() {
        assertThat(service.recover()).isEqualTo(new StatisticsRecoveryResult(0, 0, true));
        verifyNoInteractions(refresh);
    }

    @Test
    void 고정한_사용자_ID_상한까지_오프셋_없이_나눠_조회한다() {
        given(repository.findMaximumUserId()).willReturn(Optional.of(100L));
        given(repository.findCompletedUserIdsAfter(0L, 100L, page)).willReturn(List.of(10L, 20L));
        given(repository.findCompletedUserIdsAfter(20L, 100L, page)).willReturn(List.of(40L));

        assertThat(service.recover()).isEqualTo(new StatisticsRecoveryResult(3, 0, true));

        verify(repository).findCompletedUserIdsAfter(40L, 100L, page);
        verify(repository).findMaximumUserId();
        verify(refresh).refresh(10L);
        verify(refresh).refresh(20L);
        verify(refresh).refresh(40L);
    }

    @Test
    void 일부_사용자_실패가_뒤_사용자를_막지_않고_다음_순회에서_다시_시도한다() {
        given(repository.findMaximumUserId()).willReturn(Optional.of(20L));
        given(repository.findCompletedUserIdsAfter(0L, 20L, page)).willReturn(List.of(10L, 20L));
        doThrow(new IllegalStateException("저장 실패")).doNothing().when(refresh).refresh(10L);

        assertThat(service.recover()).isEqualTo(new StatisticsRecoveryResult(2, 1, true));
        assertThat(service.recover()).isEqualTo(new StatisticsRecoveryResult(2, 0, true));

        verify(refresh, times(2)).refresh(10L);
        verify(refresh, times(2)).refresh(20L);
        verify(repository, times(2)).findCompletedUserIdsAfter(0L, 20L, page);
    }

    @Test
    void 오래된_사용자의_평가가_늦게_완료돼도_다음_순회에서_포함한다() {
        given(repository.findMaximumUserId()).willReturn(Optional.of(30L));
        given(repository.findCompletedUserIdsAfter(0L, 30L, page))
                .willReturn(List.of(20L)).willReturn(List.of(5L, 20L));

        assertThat(service.recover().attemptedUsers()).isEqualTo(1);
        assertThat(service.recover().attemptedUsers()).isEqualTo(2);

        verify(refresh).refresh(5L);
        verify(refresh, times(2)).refresh(20L);
    }

    @Test
    void 순회_중_상한이_늘어도_진행중인_순회의_상한은_바꾸지_않는다() {
        given(repository.findMaximumUserId()).willReturn(Optional.of(20L)).willReturn(Optional.of(100L));
        given(repository.findCompletedUserIdsAfter(0L, 20L, page)).willReturn(List.of(20L));

        assertThat(service.recover()).isEqualTo(new StatisticsRecoveryResult(1, 0, true));

        verify(repository).findMaximumUserId();
        verify(refresh).refresh(20L);
    }

    @Test
    void 대상조회_중_장애가_나도_다음_순회는_처음부터_재검사한다() {
        given(repository.findMaximumUserId()).willReturn(Optional.of(100L));
        given(repository.findCompletedUserIdsAfter(0L, 100L, page)).willReturn(List.of(10L));
        given(repository.findCompletedUserIdsAfter(10L, 100L, page))
                .willThrow(new IllegalStateException("조회 실패")).willReturn(List.of());

        assertThatThrownBy(service::recover).isInstanceOf(IllegalStateException.class);
        assertThat(service.recover()).isEqualTo(new StatisticsRecoveryResult(1, 0, true));

        verify(refresh, times(2)).refresh(10L);
    }

    @Test
    void 종료_요청을_받은_스레드는_DB를_읽기_전에_중단한다() {
        try {
            Thread.currentThread().interrupt();
            assertThat(service.recover()).isEqualTo(new StatisticsRecoveryResult(0, 0, false));
            verifyNoInteractions(repository, refresh);
        } finally {
            Thread.interrupted();
        }
    }

    @Test
    void 사용자_처리_도중_종료되면_다음_사용자는_처리하지_않는다() {
        given(repository.findMaximumUserId()).willReturn(Optional.of(20L));
        given(repository.findCompletedUserIdsAfter(0L, 20L, page)).willReturn(List.of(10L, 20L));
        doAnswer(call -> { Thread.currentThread().interrupt(); return null; }).when(refresh).refresh(10L);
        try {
            assertThat(service.recover()).isEqualTo(new StatisticsRecoveryResult(1, 0, false));
            verify(refresh, never()).refresh(20L);
        } finally {
            Thread.interrupted();
        }
    }
}
