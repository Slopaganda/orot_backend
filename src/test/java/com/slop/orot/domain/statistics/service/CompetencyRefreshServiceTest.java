package com.slop.orot.domain.statistics.service;

import com.slop.orot.domain.field.entity.Field;
import com.slop.orot.domain.field.repository.FieldRepository;
import com.slop.orot.domain.practice.entity.Difficulty;
import com.slop.orot.domain.statistics.entity.Competency;
import com.slop.orot.domain.statistics.entity.CompetencyHistory;
import com.slop.orot.domain.statistics.repository.CompetencyHistoryRepository;
import com.slop.orot.domain.statistics.repository.CompetencyRepository;
import com.slop.orot.domain.statistics.repository.StatisticsUserRepository;
import com.slop.orot.domain.statistics.support.CompetencyCalculator;
import com.slop.orot.domain.statistics.support.EvaluatedProblem;
import com.slop.orot.domain.statistics.support.ProblemType;
import com.slop.orot.domain.statistics.support.StatisticsTime;
import com.slop.orot.domain.user.entity.User;
import com.slop.orot.global.exception.BusinessException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class CompetencyRefreshServiceTest {

    private static final Long USER_ID = 31L;
    private static final LocalDateTime BEFORE = LocalDateTime.of(2026, 12, 22, 12, 0);
    private static final LocalDateTime NOW = BEFORE.plusDays(1);

    @Mock private StatisticsUserRepository userRepository;
    @Mock private StatisticsEvaluationReader reader;
    @Mock private FieldRepository fieldRepository;
    @Mock private CompetencyRepository competencyRepository;
    @Mock private CompetencyHistoryRepository historyRepository;
    @Mock private StatisticsTime time;
    @Spy private CompetencyCalculator calculator;
    @InjectMocks private CompetencyRefreshService service;

    private final User user = User.builder().nickname("참여자").build();

    @Test
    void 사용자_잠금_이후_원본을_읽고_최초_역량과_이력을_같은_시각으로_만든다() {
        givenData(List.of(practice(1, 100, true, BEFORE)), List.of());
        given(competencyRepository.save(any())).willAnswer(call -> call.getArgument(0));

        service.refresh(USER_ID);

        var order = inOrder(userRepository, reader, competencyRepository, historyRepository);
        order.verify(userRepository).findByIdForUpdate(USER_ID);
        order.verify(reader).readCompleted(USER_ID);
        order.verify(competencyRepository).findAllByUser_UserId(USER_ID);
        order.verify(competencyRepository).save(any());
        order.verify(historyRepository).save(any());
        ArgumentCaptor<CompetencyHistory> history = ArgumentCaptor.forClass(CompetencyHistory.class);
        verify(historyRepository).save(history.capture());
        Competency competency = history.getValue().getCompetency();
        assertThat(competency.getUser()).isSameAs(user);
        assertThat(competency.getProficiencyScore()).isEqualTo(200);
        assertThat(competency.getCreatedAt()).isEqualTo(NOW);
        assertThat(competency.getUpdatedAt()).isEqualTo(NOW);
        assertThat(history.getValue().getCreatedAt()).isEqualTo(NOW);
        assertThat(history.getValue().getProficiencyScore()).isEqualTo(200);
    }

    @Test
    void 같은_평가를_다시_반영하면_점수와_이력과_수정시각이_늘지_않는다() {
        Competency competency = existing(200, 3);
        givenData(List.of(practice(1, 100, true, BEFORE)), List.of(competency));

        service.refresh(USER_ID);
        service.refresh(USER_ID);

        assertThat(competency.getProficiencyScore()).isEqualTo(200);
        assertThat(competency.getUpdatedAt()).isEqualTo(BEFORE);
        verifyNoInteractions(historyRepository);
        verify(competencyRepository, never()).save(any());
    }

    @Test
    void 최고점수_향상분을_반영하고_재호출에는_이력을_추가하지_않는다() {
        Competency competency = existing(140, 3);
        givenData(List.of(practice(1, 70, true, BEFORE), practice(2, 80, true, BEFORE)), List.of(competency));

        service.refresh(USER_ID);
        service.refresh(USER_ID);

        assertThat(competency.getProficiencyScore()).isEqualTo(160);
        assertThat(competency.getCreatedAt()).isEqualTo(BEFORE);
        assertThat(competency.getUpdatedAt()).isEqualTo(NOW);
        ArgumentCaptor<CompetencyHistory> history = ArgumentCaptor.forClass(CompetencyHistory.class);
        verify(historyRepository).save(history.capture());
        assertThat(history.getValue().getProficiencyScore()).isEqualTo(160);
    }

    @Test
    void 관심도만_변해도_이력을_남긴다() {
        Competency competency = existing(140, 3);
        givenData(List.of(practice(1, 70, true, BEFORE), practice(2, 50, false, NOW)), List.of(competency));

        service.refresh(USER_ID);

        assertThat(competency.getProficiencyScore()).isEqualTo(140);
        assertThat(competency.getInterestScore()).isEqualTo(4);
        verify(historyRepository).save(any());
    }

    @Test
    void 첫_정상_미통과도_숙련도_0인_역량과_이력을_만든다() {
        givenData(List.of(practice(1, 30, false, BEFORE)), List.of());
        given(competencyRepository.save(any())).willAnswer(call -> call.getArgument(0));

        service.refresh(USER_ID);

        ArgumentCaptor<Competency> competency = ArgumentCaptor.forClass(Competency.class);
        verify(competencyRepository).save(competency.capture());
        assertThat(competency.getValue().getProficiencyScore()).isZero();
        assertThat(competency.getValue().getInterestScore()).isEqualTo(3);
        verify(historyRepository).save(any());
    }

    @Test
    void 평가가_없는_사용자는_역량을_미리_생성하지_않는다() {
        given(userRepository.findByIdForUpdate(USER_ID)).willReturn(Optional.of(user));
        given(reader.readCompleted(USER_ID)).willReturn(List.of());

        service.refresh(USER_ID);

        verifyNoInteractions(fieldRepository, competencyRepository, historyRepository, time);
    }

    @Test
    void 사용자나_원본을_읽지_못하면_점수_저장을_시작하지_않는다() {
        assertThatThrownBy(() -> service.refresh(USER_ID)).isInstanceOf(BusinessException.class);
        verifyNoInteractions(reader, competencyRepository, historyRepository);
    }

    @Test
    void 원본조회_실패를_숨기지_않아_호출자가_재처리할_수_있다() {
        given(userRepository.findByIdForUpdate(USER_ID)).willReturn(Optional.of(user));
        given(reader.readCompleted(USER_ID)).willThrow(new IllegalStateException("원본 조회 실패"));

        assertThatThrownBy(() -> service.refresh(USER_ID)).isInstanceOf(IllegalStateException.class);

        verifyNoInteractions(fieldRepository, competencyRepository, historyRepository);
    }

    @Test
    void 분야가_누락되면_일부_역량만_저장하지_않는다() {
        given(userRepository.findByIdForUpdate(USER_ID)).willReturn(Optional.of(user));
        given(reader.readCompleted(USER_ID)).willReturn(List.of(practice(1, 100, true, BEFORE)));

        assertThatThrownBy(() -> service.refresh(USER_ID)).isInstanceOf(BusinessException.class);

        verifyNoInteractions(competencyRepository, historyRepository);
    }

    @Test
    void 이력저장_실패를_밖으로_전달해_트랜잭션이_롤백되게_한다() {
        givenData(List.of(practice(1, 100, true, BEFORE)), List.of());
        given(competencyRepository.save(any())).willAnswer(call -> call.getArgument(0));
        given(historyRepository.save(any())).willThrow(new IllegalStateException("저장 실패"));

        assertThatThrownBy(() -> service.refresh(USER_ID)).isInstanceOf(IllegalStateException.class);
    }

    private void givenData(List<EvaluatedProblem> evaluations, List<Competency> existing) {
        given(userRepository.findByIdForUpdate(USER_ID)).willReturn(Optional.of(user));
        given(reader.readCompleted(USER_ID)).willReturn(evaluations);
        given(fieldRepository.findAllById(List.of(1L))).willReturn(List.of(field()));
        given(competencyRepository.findAllByUser_UserId(USER_ID)).willReturn(existing);
        given(time.now()).willReturn(NOW);
    }

    private Competency existing(int proficiency, int interest) {
        return Competency.builder().user(user).field(field())
                .proficiencyScore(proficiency).interestScore(interest).now(BEFORE).build();
    }

    private Field field() {
        Field field = Field.builder().fieldName("분야").build();
        ReflectionTestUtils.setField(field, "fieldId", 1L);
        return field;
    }

    private EvaluatedProblem practice(long id, int score, boolean passed, LocalDateTime submittedAt) {
        return new EvaluatedProblem(ProblemType.PRACTICE, id, 1L, List.of(1L),
                Difficulty.INTERMEDIATE, score, passed, submittedAt);
    }
}
