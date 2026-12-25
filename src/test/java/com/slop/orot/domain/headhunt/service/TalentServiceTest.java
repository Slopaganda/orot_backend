package com.slop.orot.domain.headhunt.service;

import com.slop.orot.domain.company.entity.Company;
import com.slop.orot.domain.field.repository.FieldRepository;
import com.slop.orot.domain.headhunt.dto.HeadhuntPageResponse;
import com.slop.orot.domain.headhunt.dto.TalentListRequest;
import com.slop.orot.domain.headhunt.dto.TalentResponse;
import com.slop.orot.domain.headhunt.dto.TalentSort;
import com.slop.orot.domain.headhunt.repository.HeadhuntOfferRepository;
import com.slop.orot.domain.headhunt.repository.HeadhuntSolutionRepository;
import com.slop.orot.domain.headhunt.repository.TalentRow;
import com.slop.orot.domain.headhunt.support.ContactMasker;
import com.slop.orot.domain.practice.repository.PracticeScoreRepository;
import com.slop.orot.domain.practice.repository.PracticeSubmissionRepository;
import com.slop.orot.domain.submission.repository.SubmissionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class TalentServiceTest {

    private static final Long MEMBER_ID = 20L;
    private static final Long COMPANY_ID = 5L;

    @Mock
    private HeadhuntAccessChecker accessChecker;
    @Mock
    private HeadhuntSolutionRepository solutionRepository;
    @Mock
    private HeadhuntOfferRepository offerRepository;
    @Mock
    private FieldRepository fieldRepository;
    @Mock
    private PracticeSubmissionRepository practiceSubmissionRepository;
    @Mock
    private PracticeScoreRepository practiceScoreRepository;
    @Mock
    private SubmissionRepository submissionRepository;

    private TalentService talentService;

    @BeforeEach
    void setUp() {
        talentService = new TalentService(accessChecker, solutionRepository, offerRepository, fieldRepository,
                practiceSubmissionRepository, practiceScoreRepository, submissionRepository, new ContactMasker());

        Company company = Company.builder().companyName("다온페이").businessNumber("9990000101").build();
        ReflectionTestUtils.setField(company, "companyId", COMPANY_ID);
        given(accessChecker.findApprovedCompany(MEMBER_ID)).willReturn(company);
    }

    @ParameterizedTest
    @CsvSource({"커피, 1", "' 샘커 ', 1", "COFFEE, 3"})
    @DisplayName("닉네임의 일부만 적어도 찾고, 앞뒤 빈칸과 영문 대소문자는 가리지 않는다")
    void searchNickname(String keyword, Long userId) {
        givenNicknames();
        given(solutionRepository.findTalents(eq(COMPANY_ID), eq(List.of(userId)), any(), any(), any(), eq(0L), eq(10)))
                .willReturn(List.of(row(userId)));
        given(solutionRepository.countTalents(List.of(userId), null)).willReturn(1L);

        HeadhuntPageResponse<TalentResponse> response = search(keyword);

        assertThat(response.items()).extracting(TalentResponse::userId).containsExactly(userId);
        assertThat(response.totalElements()).isEqualTo(1);
    }

    @Test
    @DisplayName("닉네임에 적은 전화번호는 가려져 있어 번호로 찾을 수 없다")
    void searchNickname_masked() {
        givenNicknames();

        assertThat(search("0101234").items()).isEmpty();
        verify(solutionRepository, never()).findTalents(any(), any(), any(), any(), any(), any(Long.class), any(Integer.class));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "  "})
    @DisplayName("닉네임을 적지 않으면 모든 인재를 조회한다")
    void searchNickname_blank(String keyword) {
        given(solutionRepository.findTalents(eq(COMPANY_ID), eq(null), any(), any(), any(), eq(0L), eq(10)))
                .willReturn(List.of(row(1L)));
        given(solutionRepository.countTalents(null, null)).willReturn(1L);

        assertThat(search(keyword).items()).hasSize(1);
        verify(solutionRepository, never()).findOpenNicknames();
    }

    private void givenNicknames() {
        given(solutionRepository.findOpenNicknames())
                .willReturn(Map.of(1L, "밤샘커피", 2L, "01012345678", 3L, "CoffeeDuck"));
    }

    private HeadhuntPageResponse<TalentResponse> search(String nickname) {
        return talentService.getTalents(MEMBER_ID, new TalentListRequest(null, nickname, TalentSort.RECENT, null, null));
    }

    private TalentRow row(Long userId) {
        return new TalentRow(userId, "닉네임", List.of("백엔드"), 1, 80, 0, LocalDateTime.now(), null);
    }
}
