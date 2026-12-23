package com.slop.orot.domain.statistics.service;

import com.slop.orot.domain.field.entity.Field;
import com.slop.orot.domain.field.repository.FieldRepository;
import com.slop.orot.domain.practice.entity.Difficulty;
import com.slop.orot.domain.statistics.dto.HistoryPeriod;
import com.slop.orot.domain.statistics.entity.Competency;
import com.slop.orot.domain.statistics.repository.CompetencyHistoryData;
import com.slop.orot.domain.statistics.repository.CompetencyHistoryRepository;
import com.slop.orot.domain.statistics.repository.CompetencyRepository;
import com.slop.orot.domain.statistics.support.CompetencyCalculator;
import com.slop.orot.domain.statistics.support.EvaluatedProblem;
import com.slop.orot.domain.statistics.support.ProblemType;
import com.slop.orot.domain.statistics.support.StatisticsTime;
import com.slop.orot.domain.user.entity.User;
import com.slop.orot.domain.user.repository.UserRepository;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;
import java.util.stream.LongStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class StatisticsQueryServiceTest {

    private static final Long MEMBER_ID = 701L;
    private static final Long USER_ID = 31L;
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 23, 12, 0);

    @Mock private UserRepository userRepository;
    @Mock private FieldRepository fieldRepository;
    @Mock private CompetencyRepository competencyRepository;
    @Mock private CompetencyHistoryRepository historyRepository;
    @Mock private StatisticsEvaluationReader reader;
    @Mock private StatisticsTime time;
    @Spy private CompetencyCalculator calculator;
    @InjectMocks private StatisticsQueryService service;

    @Test
    void 로그인_회원에서_User를_찾고_미평가인_기존_6분야를_0점_Lv0으로_반환한다() {
        givenUser();

        var actual = service.getCurrent(MEMBER_ID);

        assertThat(actual.fields()).hasSize(6).allSatisfy(field -> {
            assertThat(field.evaluated()).isFalse();
            assertThat(field.proficiencyScore()).isZero();
            assertThat(field.interestScore()).isZero();
            assertThat(field.level()).isZero();
        });
        assertThat(actual.fields()).extracting(field -> field.fieldId()).containsExactly(10L, 20L, 30L, 40L, 50L, 60L);
        assertThat(actual.primaryFieldId()).isNull();
        assertThat(actual.updatedAt()).isNull();
        verify(reader).readCompleted(USER_ID);
        verify(competencyRepository).findAllByUser_UserId(USER_ID);
        verify(competencyRepository, never()).save(any());
    }

    @Test
    void 정상_미통과_역량은_0점_Lv1이고_풀이수에는_포함한다() {
        givenUser();
        given(competencyRepository.findAllByUser_UserId(USER_ID)).willReturn(List.of(competency(10, 0, 3)));
        given(reader.readCompleted(USER_ID)).willReturn(List.of(new EvaluatedProblem(
                ProblemType.PRACTICE, 1L, 1L, List.of(10L), Difficulty.BEGINNER, 30, false, NOW)));

        var actual = service.getCurrent(MEMBER_ID);

        assertThat(actual.fields().getFirst().evaluated()).isTrue();
        assertThat(actual.fields().getFirst().level()).isEqualTo(1);
        assertThat(actual.fields().getFirst().practiceCount()).isEqualTo(1);
        assertThat(actual.evaluationCounts().evaluatedCount()).isEqualTo(1);
        assertThat(actual.evaluationCounts().passedCount()).isZero();
    }

    @Test
    void 기업_복수분야는_분야별로_세되_전체_평가수는_한번만_센다() {
        givenUser();
        given(reader.readCompleted(USER_ID)).willReturn(List.of(new EvaluatedProblem(
                ProblemType.COMPANY, 1L, 1L, List.of(10L, 20L), null, 0, true, NOW)));

        var actual = service.getCurrent(MEMBER_ID);

        assertThat(actual.evaluationCounts().evaluatedCount()).isEqualTo(1);
        assertThat(actual.evaluationCounts().companyCount()).isEqualTo(1);
        assertThat(actual.fields().get(0).companyCount()).isEqualTo(1);
        assertThat(actual.fields().get(1).companyCount()).isEqualTo(1);
    }

    @Test
    void 현재점수와_30일_변화는_표시상한을_적용하고_다음레벨_소수점을_유지한다() {
        givenUser();
        given(competencyRepository.findAllByUser_UserId(USER_ID)).willReturn(List.of(
                competency(10, 6480, 50), competency(20, 12000, 70)));
        given(historyRepository.findLatestByUserIdAt(USER_ID, NOW.minusDays(30)))
                .willReturn(List.of(history(20, 1, 9900, 60, NOW.minusDays(40))));

        var actual = service.getCurrent(MEMBER_ID);

        assertThat(actual.primaryFieldId()).isEqualTo(20);
        assertThat(actual.primaryFieldGrowth30Days()).isEqualTo(1);
        assertThat(actual.fields().get(0).remainingScore()).isEqualTo(10.2);
        assertThat(actual.fields().get(0).nextLevelScore()).isEqualTo(75);
        assertThat(actual.fields().get(1).proficiencyScore()).isEqualTo(100);
        assertThat(actual.fields().get(1).nextLevel()).isNull();
    }

    @Test
    void 주간_활동이_없는_날에는_직전값을_유지하고_최초이력_전에는_Lv0이다() {
        givenUser();
        LocalDateTime start = NOW.minusWeeks(1);
        LocalDateTime firstActivity = NOW.minusDays(2).withHour(10);
        given(historyRepository.findChangesByUserIdBetween(USER_ID, start, NOW)).willReturn(List.of(
                history(10, 1, 100, 3, firstActivity), history(10, 2, 200, 3, firstActivity)));
        given(competencyRepository.findAllByUser_UserId(USER_ID)).willReturn(List.of(competency(10, 200, 3)));

        var actual = service.getHistory(MEMBER_ID, HistoryPeriod.WEEK);

        assertThat(actual.points()).hasSize(7);
        assertThat(actual.comparisonAt()).isEqualTo(start);
        assertThat(actual.points().get(0).fields().getFirst().level()).isZero();
        assertThat(actual.points().get(4).fields().getFirst().proficiencyScore()).isEqualTo(2);
        assertThat(actual.points().get(5).fields().getFirst().proficiencyScore()).isEqualTo(2);
        assertThat(actual.points().get(6).fields().getFirst().proficiencyScore()).isEqualTo(2);
        assertThat(actual.comparison().getFirst().previous().level()).isZero();
        assertThat(actual.comparison().getFirst().proficiencyChange()).isEqualTo(2);
        assertThat(actual.points()).allSatisfy(point -> assertThat(point.fields()).hasSize(6));
        verify(historyRepository).findLatestByUserIdAt(USER_ID, start);
        verifyNoInteractions(reader);
    }

    @Test
    void 기간_전_기준값을_이어받고_비교시각과_같은_변경도_포함한다() {
        givenUser();
        LocalDateTime baselineAt = YearMonth.from(NOW).minusMonths(5).atEndOfMonth().atTime(23, 59, 59, 999_999_000);
        LocalDateTime comparisonAt = NOW.minusMonths(1);
        given(historyRepository.findLatestByUserIdAt(USER_ID, baselineAt))
                .willReturn(List.of(history(10, 1, 1000, 10, baselineAt.minusDays(10))));
        given(historyRepository.findChangesByUserIdBetween(USER_ID, baselineAt, NOW))
                .willReturn(List.of(history(10, 2, 2000, 20, comparisonAt)));
        given(competencyRepository.findAllByUser_UserId(USER_ID)).willReturn(List.of(competency(10, 2000, 20)));

        var actual = service.getHistory(MEMBER_ID, HistoryPeriod.MONTH);

        assertThat(actual.points()).hasSize(6);
        assertThat(actual.points().getFirst().fields().getFirst().proficiencyScore()).isEqualTo(10);
        assertThat(actual.comparison().getFirst().previous().proficiencyScore()).isEqualTo(20);
        assertThat(actual.comparison().getFirst().proficiencyChange()).isZero();
        verify(historyRepository).findChangesByUserIdBetween(USER_ID, baselineAt, NOW);
    }

    @Test
    void 평가가_없어도_월간_6시점과_6분야를_반환한다() {
        givenUser();

        var actual = service.getHistory(MEMBER_ID, HistoryPeriod.MONTH);

        assertThat(actual.points()).hasSize(6).allSatisfy(point ->
                assertThat(point.fields()).hasSize(6).allSatisfy(field -> assertThat(field.level()).isZero()));
        assertThat(actual.comparison()).hasSize(6);
    }

    @Test
    void 인증값이나_User_매핑이_없으면_통계_데이터를_읽지_않는다() {
        assertThatThrownBy(() -> service.getCurrent(null)).isInstanceOfSatisfying(BusinessException.class,
                exception -> assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.UNAUTHORIZED));
        assertThatThrownBy(() -> service.getCurrent(MEMBER_ID)).isInstanceOfSatisfying(BusinessException.class,
                exception -> assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.ACCESS_DENIED));
        verifyNoInteractions(fieldRepository, competencyRepository, historyRepository, reader, time);
    }

    private void givenUser() {
        User user = User.builder().nickname("참여자").build();
        ReflectionTestUtils.setField(user, "userId", USER_ID);
        given(userRepository.findByMember_MemberId(MEMBER_ID)).willReturn(Optional.of(user));
        given(fieldRepository.findAll()).willReturn(LongStream.rangeClosed(1, 6).mapToObj(id -> field(id * 10)).toList());
        given(time.now()).willReturn(NOW);
    }

    private Field field(long id) {
        Field field = Field.builder().fieldName("분야" + id).build();
        ReflectionTestUtils.setField(field, "fieldId", id);
        return field;
    }

    private Competency competency(long fieldId, int proficiency, int interest) {
        return Competency.builder().field(field(fieldId)).proficiencyScore(proficiency).interestScore(interest)
                .now(NOW).build();
    }

    private CompetencyHistoryData history(long fieldId, long historyId, int proficiency, int interest,
                                           LocalDateTime at) {
        return new CompetencyHistoryData(fieldId, historyId, proficiency, interest, at);
    }
}
