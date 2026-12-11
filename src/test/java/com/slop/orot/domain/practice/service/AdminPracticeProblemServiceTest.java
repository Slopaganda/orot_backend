package com.slop.orot.domain.practice.service;

import com.slop.orot.domain.member.entity.Member;
import com.slop.orot.domain.member.entity.Role;
import com.slop.orot.domain.member.repository.MemberRepository;
import com.slop.orot.domain.practice.dto.PracticeProblemGenerateRequest;
import com.slop.orot.domain.practice.dto.PracticeProblemGenerateResponse;
import com.slop.orot.domain.practice.entity.Difficulty;
import com.slop.orot.domain.practice.entity.PracticeProblemStatus;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class AdminPracticeProblemServiceTest {

    private static final Long MEMBER_ID = 7L;
    private static final PracticeProblemGenerateRequest REQUEST =
            new PracticeProblemGenerateRequest(1L, Difficulty.INTERMEDIATE, null);

    @Mock
    private MemberRepository memberRepository;
    @Mock
    private PracticeProblemGenerationService practiceProblemGenerationService;
    @InjectMocks
    private AdminPracticeProblemService service;

    @Test
    @DisplayName("관리자가 요청하면 문제를 만든다")
    void generate_admin() {
        PracticeProblemGenerateResponse generated =
                new PracticeProblemGenerateResponse(3L, PracticeProblemStatus.PUBLISHED, null, 1);
        given(memberRepository.findById(MEMBER_ID)).willReturn(Optional.of(member(Role.ADMIN)));
        given(practiceProblemGenerationService.generate(REQUEST)).willReturn(generated);

        assertThat(service.generate(MEMBER_ID, REQUEST)).isEqualTo(generated);
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"USER", "COMPANY"})
    @DisplayName("참여자나 기업 계정이 요청하면 ACCESS_DENIED이고 문제를 만들지 않는다")
    void generate_notAdmin(Role role) {
        given(memberRepository.findById(MEMBER_ID)).willReturn(Optional.of(member(role)));

        assertThatThrownBy(() -> service.generate(MEMBER_ID, REQUEST))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.ACCESS_DENIED);
        verify(practiceProblemGenerationService, never()).generate(any());
    }

    @Test
    @DisplayName("회원을 찾을 수 없으면 ACCESS_DENIED이고 문제를 만들지 않는다")
    void generate_memberNotFound() {
        given(memberRepository.findById(MEMBER_ID)).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.generate(MEMBER_ID, REQUEST))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.ACCESS_DENIED);
        verify(practiceProblemGenerationService, never()).generate(any());
    }

    private Member member(Role role) {
        return Member.builder().email("member@example.com").password("encoded").role(role).build();
    }
}
