package com.slop.orot.domain.village.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class PointRewardRecoverySchedulerTest {

    @Mock
    private PointRewardService pointRewardService;
    @InjectMocks
    private PointRewardRecoveryScheduler scheduler;

    @Test
    @DisplayName("하나를 주지 못해도 나머지 풀이에는 포인트를 준다")
    void run_continuesAfterFailure() {
        given(pointRewardService.findUnrewardedSubmissionIds()).willReturn(List.of(1L, 2L));
        willThrow(new IllegalStateException("DB 오류")).given(pointRewardService).reward(1L);

        scheduler.run();

        verify(pointRewardService).reward(2L);
    }
}
