package com.slop.orot.domain.practice.service;

import com.slop.orot.domain.field.entity.Field;
import com.slop.orot.domain.practice.dto.PracticeCriteriaResponse;
import com.slop.orot.domain.practice.dto.PracticeProblemDrawRequest;
import com.slop.orot.domain.practice.dto.PracticeProblemResponse;
import com.slop.orot.domain.practice.entity.CriteriaType;
import com.slop.orot.domain.practice.entity.Difficulty;
import com.slop.orot.domain.practice.entity.PracticeCriteria;
import com.slop.orot.domain.practice.entity.PracticeProblem;
import com.slop.orot.domain.practice.repository.PracticeCriteriaRepository;
import com.slop.orot.domain.practice.repository.PracticeProblemRepository;
import com.slop.orot.domain.user.entity.User;
import com.slop.orot.domain.user.repository.UserRepository;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.lang.reflect.RecordComponent;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class PracticeProblemServiceTest {

    private static final Long MEMBER_ID = 10L;
    private static final Long USER_ID = 20L;
    private static final Long FIELD_ID = 1L;

    @Mock
    private PracticeProblemRepository practiceProblemRepository;

    @Mock
    private PracticeCriteriaRepository practiceCriteriaRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private PracticeProblemService practiceProblemService;

    @Test
    @DisplayName("기본은 이미 푼 문제를 빼고 뽑는다")
    void draw_excludesSolvedByDefault() {
        givenUser();
        PracticeProblem problem = problemOf(7L);
        given(practiceProblemRepository.findUnsolvedPublishedIds(FIELD_ID, Difficulty.BEGINNER, USER_ID))
                .willReturn(List.of(7L));
        given(practiceProblemRepository.findPublishedById(7L)).willReturn(Optional.of(problem));
        given(practiceCriteriaRepository.findByPracticeProblemOrderByPracticeCriteriaIdAsc(problem))
                .willReturn(List.of(findCriteriaOf(problem), judgeCriteriaOf(problem)));

        PracticeProblemResponse response = practiceProblemService.draw(MEMBER_ID, drawRequest(null));

        assertThat(response.practiceProblemId()).isEqualTo(7L);
        assertThat(response.fieldId()).isEqualTo(FIELD_ID);
        assertThat(response.fieldName()).isEqualTo("백엔드");
        assertThat(response.criteria())
                .extracting(PracticeCriteriaResponse::itemType, PracticeCriteriaResponse::maxScore)
                .containsExactly(
                        tuple(CriteriaType.FIND, 40),
                        tuple(CriteriaType.JUDGE, 60));
        verify(practiceProblemRepository, never()).findPublishedIds(any(), any());
    }

    @Test
    @DisplayName("excludeSolved가 false면 푼 문제도 포함해서 뽑는다")
    void draw_includesSolvedWhenExcludeSolvedIsFalse() {
        givenUser();
        PracticeProblem problem = problemOf(3L);
        given(practiceProblemRepository.findPublishedIds(FIELD_ID, Difficulty.BEGINNER)).willReturn(List.of(3L));
        given(practiceProblemRepository.findPublishedById(3L)).willReturn(Optional.of(problem));

        PracticeProblemResponse response = practiceProblemService.draw(MEMBER_ID, drawRequest(false));

        assertThat(response.practiceProblemId()).isEqualTo(3L);
        verify(practiceProblemRepository, never()).findUnsolvedPublishedIds(any(), any(), any());
    }

    @Test
    @DisplayName("여러 문제 중에서는 후보 안에서만 뽑는다")
    void draw_picksOnlyFromCandidates() {
        givenUser();
        given(practiceProblemRepository.findUnsolvedPublishedIds(FIELD_ID, Difficulty.BEGINNER, USER_ID))
                .willReturn(List.of(1L, 2L, 3L));
        given(practiceProblemRepository.findPublishedById(any()))
                .willAnswer(invocation -> Optional.of(problemOf(invocation.getArgument(0))));

        for (int i = 0; i < 30; i++) {
            PracticeProblemResponse response = practiceProblemService.draw(MEMBER_ID, drawRequest(true));

            assertThat(response.practiceProblemId()).isIn(1L, 2L, 3L);
        }
    }

    @Test
    @DisplayName("조건에 맞는 문제가 없으면 PRACTICE_PROBLEM_NOT_FOUND")
    void draw_noProblem_throwsNotFound() {
        givenUser();
        given(practiceProblemRepository.findUnsolvedPublishedIds(FIELD_ID, Difficulty.BEGINNER, USER_ID))
                .willReturn(List.of());
        given(practiceProblemRepository.findPublishedIds(FIELD_ID, Difficulty.BEGINNER)).willReturn(List.of());

        assertThatThrownBy(() -> practiceProblemService.draw(MEMBER_ID, drawRequest(true)))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.PRACTICE_PROBLEM_NOT_FOUND);
    }

    @Test
    @DisplayName("문제는 있는데 모두 풀었으면 PRACTICE_PROBLEM_EXHAUSTED")
    void draw_allSolved_throwsExhausted() {
        givenUser();
        given(practiceProblemRepository.findUnsolvedPublishedIds(FIELD_ID, Difficulty.BEGINNER, USER_ID))
                .willReturn(List.of());
        given(practiceProblemRepository.findPublishedIds(FIELD_ID, Difficulty.BEGINNER)).willReturn(List.of(1L));

        assertThatThrownBy(() -> practiceProblemService.draw(MEMBER_ID, drawRequest(true)))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.PRACTICE_PROBLEM_EXHAUSTED);
    }

    @Test
    @DisplayName("참여자가 아니면 출제와 조회 모두 ACCESS_DENIED")
    void notUser_throwsAccessDenied() {
        given(userRepository.findByMember_MemberId(MEMBER_ID)).willReturn(Optional.empty());

        assertThatThrownBy(() -> practiceProblemService.draw(MEMBER_ID, drawRequest(true)))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.ACCESS_DENIED);
        assertThatThrownBy(() -> practiceProblemService.get(MEMBER_ID, 1L))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.ACCESS_DENIED);
    }

    @Test
    @DisplayName("공개된 문제는 상세 조회된다")
    void get_returnsPublishedProblem() {
        givenUser();
        PracticeProblem problem = problemOf(5L);
        given(practiceProblemRepository.findPublishedById(5L)).willReturn(Optional.of(problem));

        PracticeProblemResponse response = practiceProblemService.get(MEMBER_ID, 5L);

        assertThat(response.title()).isEqualTo("느린 주문 조회 API");
        assertThat(response.estimatedMinutes()).isEqualTo(30);
        assertThat(response.passScore()).isEqualTo(60);
        assertThat(response.maxAnswerLength()).isEqualTo(3000);
    }

    @Test
    @DisplayName("없거나 공개 전인 문제를 조회하면 PRACTICE_PROBLEM_NOT_FOUND")
    void get_unpublished_throwsNotFound() {
        givenUser();
        given(practiceProblemRepository.findPublishedById(99L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> practiceProblemService.get(MEMBER_ID, 99L))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.PRACTICE_PROBLEM_NOT_FOUND);
    }

    @Test
    @DisplayName("응답에는 출제 의도와 정답 칸이 없다")
    void response_hasNoHiddenFields() {
        assertThat(componentNames(PracticeProblemResponse.class))
                .doesNotContain("intent", "formula", "checkReason", "status");
        assertThat(componentNames(PracticeCriteriaResponse.class))
                .doesNotContain("expectedValue", "conditions");
    }

    private void givenUser() {
        User user = User.builder().nickname("범수").build();
        ReflectionTestUtils.setField(user, "userId", USER_ID);
        given(userRepository.findByMember_MemberId(MEMBER_ID)).willReturn(Optional.of(user));
    }

    private static PracticeProblemDrawRequest drawRequest(Boolean excludeSolved) {
        return new PracticeProblemDrawRequest(FIELD_ID, Difficulty.BEGINNER, excludeSolved);
    }

    private static PracticeProblem problemOf(Long practiceProblemId) {
        Field field = Field.builder().fieldName("백엔드").build();
        ReflectionTestUtils.setField(field, "fieldId", FIELD_ID);

        PracticeProblem problem = PracticeProblem.builder()
                .field(field)
                .difficulty(Difficulty.BEGINNER)
                .title("느린 주문 조회 API")
                .situation("주문 조회 API의 응답이 3초를 넘는다.")
                .requirement("원인을 찾고 해결 방법을 정한다.")
                .intent("인덱스가 없는 컬럼 조회를 찾게 한다.")
                .formula("3200 - 180 = 3020")
                .estimatedMinutes(30)
                .passScore(60)
                .build();
        ReflectionTestUtils.setField(problem, "practiceProblemId", practiceProblemId);
        return problem;
    }

    private static PracticeCriteria findCriteriaOf(PracticeProblem problem) {
        return PracticeCriteria.builder()
                .practiceProblem(problem)
                .itemType(CriteriaType.FIND)
                .item("가장 느린 쿼리의 실행 시간을 찾았는가")
                .expectedValue("3020")
                .maxScore(40)
                .build();
    }

    private static PracticeCriteria judgeCriteriaOf(PracticeProblem problem) {
        return PracticeCriteria.builder()
                .practiceProblem(problem)
                .itemType(CriteriaType.JUDGE)
                .item("원인과 해결 방법을 설명했는가")
                .conditions(List.of("인덱스가 없다는 점을 말한다", "인덱스 추가를 제안한다"))
                .maxScore(60)
                .build();
    }

    private static List<String> componentNames(Class<? extends Record> recordType) {
        return Arrays.stream(recordType.getRecordComponents()).map(RecordComponent::getName).toList();
    }
}
