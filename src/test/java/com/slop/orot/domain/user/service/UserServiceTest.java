package com.slop.orot.domain.user.service;

import com.slop.orot.domain.member.entity.Member;
import com.slop.orot.domain.member.entity.Role;
import com.slop.orot.domain.user.dto.EmailConsentResponse;
import com.slop.orot.domain.user.dto.EmailConsentUpdateRequest;
import com.slop.orot.domain.user.dto.SolutionHistoryItemResponse;
import com.slop.orot.domain.user.dto.SolutionHistoryRequest;
import com.slop.orot.domain.user.dto.SolutionHistoryResponse;
import com.slop.orot.domain.user.dto.SolutionType;
import com.slop.orot.domain.user.dto.UserProfileResponse;
import com.slop.orot.domain.user.dto.UserProfileUpdateRequest;
import com.slop.orot.domain.user.entity.User;
import com.slop.orot.domain.user.repository.SolutionHistoryRepository;
import com.slop.orot.domain.user.repository.UserRepository;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    private static final Long MEMBER_ID = 10L;

    private static final Long USER_ID = 7L;

    @Mock
    private UserRepository userRepository;

    @Mock
    private SolutionHistoryRepository solutionHistoryRepository;

    @InjectMocks
    private UserService userService;

    @Test
    @DisplayName("내 프로필을 조회하면 이메일과 닉네임을 돌려준다")
    void getMyProfile_returnsEmailAndNickname() {
        given(userRepository.findByMember_MemberId(MEMBER_ID)).willReturn(Optional.of(userOf("범수")));

        UserProfileResponse response = userService.getMyProfile(MEMBER_ID);

        assertThat(response.email()).isEqualTo("user@orot.com");
        assertThat(response.nickname()).isEqualTo("범수");
    }

    @Test
    @DisplayName("참여자가 아닌 계정(기업·관리자)이 조회하면 접근을 막는다")
    void getMyProfile_notUser_throwsAccessDenied() {
        given(userRepository.findByMember_MemberId(MEMBER_ID)).willReturn(Optional.empty());

        assertThatThrownBy(() -> userService.getMyProfile(MEMBER_ID))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.ACCESS_DENIED);
    }

    @Test
    @DisplayName("아무도 쓰지 않는 닉네임은 사용할 수 있다")
    void checkNickname_unused_available() {
        given(userRepository.findByMember_MemberId(MEMBER_ID)).willReturn(Optional.of(userOf("범수")));
        given(userRepository.existsByNickname("새닉네임")).willReturn(false);

        assertThat(userService.checkNickname(MEMBER_ID, "새닉네임").available()).isTrue();
    }

    @Test
    @DisplayName("다른 참여자가 쓰는 닉네임은 사용할 수 없다")
    void checkNickname_taken_notAvailable() {
        given(userRepository.findByMember_MemberId(MEMBER_ID)).willReturn(Optional.of(userOf("범수")));
        given(userRepository.existsByNickname("남의닉네임")).willReturn(true);

        assertThat(userService.checkNickname(MEMBER_ID, "남의닉네임").available()).isFalse();
    }

    @Test
    @DisplayName("지금 내 닉네임은 사용할 수 있다고 본다")
    void checkNickname_mine_available() {
        given(userRepository.findByMember_MemberId(MEMBER_ID)).willReturn(Optional.of(userOf("범수")));

        assertThat(userService.checkNickname(MEMBER_ID, "범수").available()).isTrue();
        verify(userRepository, never()).existsByNickname("범수");
    }

    @Test
    @DisplayName("중복이 아닌 닉네임으로 수정하면 바뀐 프로필을 돌려준다")
    void updateMyProfile_changesNickname() {
        User user = userOf("범수");
        given(userRepository.findByMember_MemberId(MEMBER_ID)).willReturn(Optional.of(user));
        given(userRepository.existsByNickname("새닉네임")).willReturn(false);

        UserProfileResponse response = userService.updateMyProfile(MEMBER_ID, new UserProfileUpdateRequest("새닉네임"));

        assertThat(user.getNickname()).isEqualTo("새닉네임");
        assertThat(response.nickname()).isEqualTo("새닉네임");
        verify(userRepository).flush();
    }

    @Test
    @DisplayName("다른 참여자가 쓰는 닉네임으로 수정하면 409로 거절하고 바꾸지 않는다")
    void updateMyProfile_duplicate_throws() {
        User user = userOf("범수");
        given(userRepository.findByMember_MemberId(MEMBER_ID)).willReturn(Optional.of(user));
        given(userRepository.existsByNickname("남의닉네임")).willReturn(true);

        assertThatThrownBy(() -> userService.updateMyProfile(MEMBER_ID, new UserProfileUpdateRequest("남의닉네임")))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.DUPLICATE_NICKNAME);
        assertThat(user.getNickname()).isEqualTo("범수");
    }

    @Test
    @DisplayName("동시에 같은 닉네임으로 바꿔 DB 유니크 제약에 걸리면 409로 돌려준다")
    void updateMyProfile_uniqueViolation_throwsDuplicate() {
        given(userRepository.findByMember_MemberId(MEMBER_ID)).willReturn(Optional.of(userOf("범수")));
        given(userRepository.existsByNickname("새닉네임")).willReturn(false);
        willThrow(new DataIntegrityViolationException("uk_nickname")).given(userRepository).flush();

        assertThatThrownBy(() -> userService.updateMyProfile(MEMBER_ID, new UserProfileUpdateRequest("새닉네임")))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.DUPLICATE_NICKNAME);
    }

    @Test
    @DisplayName("지금과 같은 닉네임으로 수정하면 중복 검사 없이 그대로 돌려준다")
    void updateMyProfile_sameNickname_noop() {
        given(userRepository.findByMember_MemberId(MEMBER_ID)).willReturn(Optional.of(userOf("범수")));

        UserProfileResponse response = userService.updateMyProfile(MEMBER_ID, new UserProfileUpdateRequest("범수"));

        assertThat(response.nickname()).isEqualTo("범수");
        verify(userRepository, never()).existsByNickname("범수");
        verify(userRepository, never()).flush();
    }

    @Test
    @DisplayName("풀이 내역을 조건 없이 조회하면 실무·연습을 함께 첫 페이지 20개로 조회한다")
    void getMySolutions_defaults_firstPageOfBoth() {
        given(userRepository.findByMember_MemberId(MEMBER_ID)).willReturn(Optional.of(userWithId()));
        SolutionHistoryItemResponse item = new SolutionHistoryItemResponse(SolutionType.PRACTICE, 3L, 9L, "제목",
                "DONE", LocalDateTime.now(), null, false, "백엔드", null, 80, true);
        given(solutionHistoryRepository.findPage(eq(USER_ID), isNull(), any(), eq(0L), eq(20)))
                .willReturn(List.of(item));
        given(solutionHistoryRepository.count(USER_ID, null)).willReturn(45L);

        SolutionHistoryResponse response = userService.getMySolutions(MEMBER_ID, new SolutionHistoryRequest(null, null, null));

        assertThat(response.items()).containsExactly(item);
        assertThat(response.page()).isZero();
        assertThat(response.size()).isEqualTo(20);
        assertThat(response.totalElements()).isEqualTo(45L);
        assertThat(response.totalPages()).isEqualTo(3);
    }

    @Test
    @DisplayName("종류를 고르면 그 종류만 조회하고, 페이지 번호와 크기로 건너뛸 개수를 계산한다")
    void getMySolutions_typeAndPage_passedToRepository() {
        given(userRepository.findByMember_MemberId(MEMBER_ID)).willReturn(Optional.of(userWithId()));
        given(solutionHistoryRepository.findPage(eq(USER_ID), eq(SolutionType.COMPANY), any(), eq(20L), eq(10)))
                .willReturn(List.of());
        given(solutionHistoryRepository.count(USER_ID, SolutionType.COMPANY)).willReturn(20L);

        SolutionHistoryResponse response = userService.getMySolutions(MEMBER_ID,
                new SolutionHistoryRequest(SolutionType.COMPANY, 2, 10));

        assertThat(response.items()).isEmpty();
        assertThat(response.totalPages()).isEqualTo(2);
    }

    @Test
    @DisplayName("페이지 번호가 아주 커도 건너뛸 개수가 음수로 넘치지 않는다")
    void getMySolutions_hugePage_offsetDoesNotOverflow() {
        given(userRepository.findByMember_MemberId(MEMBER_ID)).willReturn(Optional.of(userWithId()));
        long expectedOffset = (long) Integer.MAX_VALUE * 100;
        given(solutionHistoryRepository.findPage(eq(USER_ID), isNull(), any(), eq(expectedOffset), eq(100)))
                .willReturn(List.of());

        userService.getMySolutions(MEMBER_ID, new SolutionHistoryRequest(null, Integer.MAX_VALUE, 100));

        verify(solutionHistoryRepository).findPage(eq(USER_ID), isNull(), any(), eq(expectedOffset), eq(100));
    }

    @Test
    @DisplayName("풀이가 하나도 없으면 전체 페이지 수는 0이다")
    void getMySolutions_empty_zeroPages() {
        given(userRepository.findByMember_MemberId(MEMBER_ID)).willReturn(Optional.of(userWithId()));
        given(solutionHistoryRepository.findPage(anyLong(), any(), any(), anyLong(), anyInt())).willReturn(List.of());
        given(solutionHistoryRepository.count(USER_ID, null)).willReturn(0L);

        SolutionHistoryResponse response = userService.getMySolutions(MEMBER_ID, new SolutionHistoryRequest(null, null, null));

        assertThat(response.totalElements()).isZero();
        assertThat(response.totalPages()).isZero();
    }

    @Test
    @DisplayName("참여자가 아닌 계정(기업·관리자)이 풀이 내역을 조회하면 접근을 막는다")
    void getMySolutions_notUser_throwsAccessDenied() {
        given(userRepository.findByMember_MemberId(MEMBER_ID)).willReturn(Optional.empty());

        assertThatThrownBy(() -> userService.getMySolutions(MEMBER_ID, new SolutionHistoryRequest(null, null, null)))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.ACCESS_DENIED);
        verifyNoInteractions(solutionHistoryRepository);
    }

    @Test
    @DisplayName("이메일 제공 동의 상태를 조회하면 가입 때 동의한 값과 시각을 돌려준다")
    void getMyEmailConsent_returnsAgreedAndTime() {
        given(userRepository.findByMember_MemberId(MEMBER_ID)).willReturn(Optional.of(userOf("범수")));

        EmailConsentResponse response = userService.getMyEmailConsent(MEMBER_ID);

        assertThat(response.agreed()).isTrue();
        assertThat(response.agreedAt()).isNotNull();
    }

    @Test
    @DisplayName("동의를 철회하면 동의 여부가 false가 되고 동의 시각이 비워진다")
    void updateMyEmailConsent_revoke() {
        User user = userOf("범수");
        given(userRepository.findByMember_MemberId(MEMBER_ID)).willReturn(Optional.of(user));

        EmailConsentResponse response = userService.updateMyEmailConsent(MEMBER_ID, new EmailConsentUpdateRequest(false));

        assertThat(response.agreed()).isFalse();
        assertThat(response.agreedAt()).isNull();
        assertThat(user.isAgreed()).isFalse();
    }

    @Test
    @DisplayName("철회한 뒤 다시 동의하면 동의 시각이 새로 적힌다")
    void updateMyEmailConsent_reAgree() {
        User user = userOf("범수");
        user.revokeEmailProvision();
        given(userRepository.findByMember_MemberId(MEMBER_ID)).willReturn(Optional.of(user));
        LocalDateTime before = LocalDateTime.now();

        EmailConsentResponse response = userService.updateMyEmailConsent(MEMBER_ID, new EmailConsentUpdateRequest(true));

        assertThat(response.agreed()).isTrue();
        assertThat(response.agreedAt()).isAfterOrEqualTo(before);
    }

    @Test
    @DisplayName("이미 동의한 상태에서 다시 동의해도 처음 동의 시각은 바뀌지 않는다")
    void updateMyEmailConsent_alreadyAgreed_keepsTime() {
        User user = userOf("범수");
        LocalDateTime first = LocalDateTime.of(2026, 12, 1, 9, 0);
        ReflectionTestUtils.setField(user, "agreedAt", first);
        given(userRepository.findByMember_MemberId(MEMBER_ID)).willReturn(Optional.of(user));

        EmailConsentResponse response = userService.updateMyEmailConsent(MEMBER_ID, new EmailConsentUpdateRequest(true));

        assertThat(response.agreed()).isTrue();
        assertThat(response.agreedAt()).isEqualTo(first);
    }

    @Test
    @DisplayName("참여자가 아닌 계정은 이메일 제공 동의를 조회·변경할 수 없다")
    void emailConsent_notUser_throwsAccessDenied() {
        given(userRepository.findByMember_MemberId(MEMBER_ID)).willReturn(Optional.empty());

        assertThatThrownBy(() -> userService.getMyEmailConsent(MEMBER_ID))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.ACCESS_DENIED);
        assertThatThrownBy(() -> userService.updateMyEmailConsent(MEMBER_ID, new EmailConsentUpdateRequest(false)))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.ACCESS_DENIED);
    }

    private User userWithId() {
        User user = userOf("범수");
        ReflectionTestUtils.setField(user, "userId", USER_ID);
        return user;
    }

    private User userOf(String nickname) {
        Member member = Member.builder().email("user@orot.com").password("hash").role(Role.USER).build();
        return User.builder().member(member).nickname(nickname).build();
    }
}
