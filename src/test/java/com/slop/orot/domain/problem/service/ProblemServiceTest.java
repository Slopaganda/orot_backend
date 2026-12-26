package com.slop.orot.domain.problem.service;

import com.slop.orot.domain.company.entity.Company;
import com.slop.orot.domain.company.repository.CompanyRepository;
import com.slop.orot.domain.evaluation.support.CriteriaParser;
import com.slop.orot.domain.field.entity.Field;
import com.slop.orot.domain.field.repository.FieldRepository;
import com.slop.orot.domain.problem.dto.company.ProblemUpdateRequest;
import com.slop.orot.domain.problem.entity.Problem;
import com.slop.orot.domain.problem.entity.ProblemStatus;
import com.slop.orot.domain.problem.repository.ProblemFieldRepository;
import com.slop.orot.domain.problem.repository.ProblemRepository;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.lenient;

@ExtendWith(MockitoExtension.class)
class ProblemServiceTest {

    private static final Long MEMBER_ID = 1L;
    private static final Long COMPANY_ID = 2L;
    private static final Long PROBLEM_ID = 3L;

    @Mock
    private ProblemRepository problemRepository;
    @Mock
    private CompanyRepository companyRepository;
    @Mock
    private FieldRepository fieldRepository;
    @Mock
    private ProblemFieldRepository problemFieldRepository;
    @Spy
    private CriteriaParser criteriaParser = new CriteriaParser();

    @InjectMocks
    private ProblemService problemService;

    private Problem problem;

    @BeforeEach
    void setUp() {
        Company company = Company.builder().companyName("오롯").businessNumber("1234567890").build();
        company.approve(null);
        ReflectionTestUtils.setField(company, "companyId", COMPANY_ID);
        problem = Problem.builder().company(company).title("장애 대응").build();

        given(companyRepository.findByMember_MemberId(MEMBER_ID)).willReturn(Optional.of(company));
        given(problemRepository.findByIdForUpdate(PROBLEM_ID, COMPANY_ID)).willReturn(Optional.of(problem));
        given(problemRepository.findById(PROBLEM_ID)).willReturn(Optional.of(problem));
        given(fieldRepository.findByFieldNameIn(any())).willReturn(List.of(Field.builder().fieldName("백엔드").build()));
    }

    @Test
    @DisplayName("탈락 기준만 있고 꼭 포함할 내용이 없으면 게시하지 않는다")
    void publishWithoutRequiredCriteria() {
        // 다른 게시 조건은 모두 채워, 평가 기준 때문에 막히는지만 확인한다. 정상 흐름에서는 불리지 않아 lenient로 둔다.
        lenient().when(problemFieldRepository.existsByProblem(problem)).thenReturn(true);

        assertThatThrownBy(() -> problemService.publishProblem(MEMBER_ID, PROBLEM_ID,
                request("통과하려면 꼭 포함돼야 해요\n-\n\n이런 내용이 있으면 탈락이에요\n- 데이터 삭제")))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.PROBLEM_INCOMPLETE);
        assertThat(problem.getStatus()).isEqualTo(ProblemStatus.DRAFT);
    }

    @Test
    @DisplayName("꼭 포함할 내용만 있어도 게시한다")
    void publishWithRequiredCriteriaOnly() {
        given(problemFieldRepository.existsByProblem(problem)).willReturn(true);

        problemService.publishProblem(MEMBER_ID, PROBLEM_ID, request("통과하려면 꼭 포함돼야 해요\n- 원인 분석"));

        assertThat(problem.getStatus()).isEqualTo(ProblemStatus.OPEN);
    }

    private static ProblemUpdateRequest request(String criteria) {
        return new ProblemUpdateRequest("장애 대응", "상황", "요구 사항", criteria,
                LocalDateTime.now().plusDays(7), null, Set.of("Java"), Set.of("백엔드"));
    }
}
