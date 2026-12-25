package com.slop.orot.domain.headhunt.service;

import com.slop.orot.domain.company.entity.Company;
import com.slop.orot.domain.field.entity.Field;
import com.slop.orot.domain.field.repository.FieldRepository;
import com.slop.orot.domain.headhunt.dto.OfferCounts;
import com.slop.orot.domain.headhunt.dto.OfferListRequest;
import com.slop.orot.domain.headhunt.dto.OfferSendRequest;
import com.slop.orot.domain.headhunt.dto.OfferSendResponse;
import com.slop.orot.domain.headhunt.dto.ReceivedOfferResponse;
import com.slop.orot.domain.headhunt.dto.SentOfferListResponse;
import com.slop.orot.domain.headhunt.dto.SentOfferResponse;
import com.slop.orot.domain.headhunt.entity.EmploymentType;
import com.slop.orot.domain.headhunt.entity.HeadhuntOffer;
import com.slop.orot.domain.headhunt.entity.OfferStatus;
import com.slop.orot.domain.headhunt.repository.HeadhuntOfferRepository;
import com.slop.orot.domain.headhunt.repository.HeadhuntOfferRepository.OfferStatusCount;
import com.slop.orot.domain.headhunt.repository.HeadhuntSolutionRepository;
import com.slop.orot.domain.headhunt.repository.SolutionRow;
import com.slop.orot.domain.headhunt.support.ContactMasker;
import com.slop.orot.domain.member.entity.Member;
import com.slop.orot.domain.member.entity.MemberStatus;
import com.slop.orot.domain.member.entity.Role;
import com.slop.orot.domain.user.entity.User;
import com.slop.orot.domain.user.repository.UserRepository;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class HeadhuntOfferServiceTest {

    private static final Long USER_MEMBER_ID = 10L;
    private static final Long COMPANY_MEMBER_ID = 20L;
    private static final Long USER_ID = 3L;
    private static final Long COMPANY_ID = 5L;
    private static final Long OFFER_ID = 31L;
    private static final Long FIELD_ID = 1L;
    private static final String EMAIL = "user@example.com";

    @Mock
    private HeadhuntAccessChecker accessChecker;
    @Mock
    private HeadhuntOfferRepository offerRepository;
    @Mock
    private HeadhuntSolutionRepository solutionRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private FieldRepository fieldRepository;

    private HeadhuntOfferService offerService;
    private Member companyMember;
    private Company company;
    private User user;
    private Field field;

    @BeforeEach
    void setUp() {
        offerService = new HeadhuntOfferService(accessChecker, offerRepository, solutionRepository,
                userRepository, fieldRepository, new ContactMasker());

        companyMember = member("company@example.com", Role.COMPANY);
        company = company(COMPANY_ID, companyMember);
        user = User.builder().member(member(EMAIL, Role.USER)).nickname("밤샘커피").build();
        ReflectionTestUtils.setField(user, "userId", USER_ID);
        field = Field.builder().fieldName("백엔드").build();

        lenient().when(accessChecker.findActiveUser(USER_MEMBER_ID)).thenReturn(user);
        lenient().when(accessChecker.findApprovedCompany(COMPANY_MEMBER_ID)).thenReturn(company);
    }

    @Test
    @DisplayName("보낸 제안은 답변 대기 상태이고 답변 기한은 7일 뒤 밤 12시까지다")
    void send() {
        given(solutionRepository.findVisible(USER_ID)).willReturn(List.of(mock(SolutionRow.class)));
        given(userRepository.findById(USER_ID)).willReturn(Optional.of(user));
        given(fieldRepository.findById(FIELD_ID)).willReturn(Optional.of(field));
        given(offerRepository.save(any(HeadhuntOffer.class))).willAnswer(invocation -> invocation.getArgument(0));

        OfferSendResponse response = offerService.send(COMPANY_MEMBER_ID, sendRequest());

        assertThat(response.status()).isEqualTo(OfferStatus.PENDING);
        assertThat(response.expiresAt()).isEqualTo(response.createdAt().toLocalDate().plusDays(7).atTime(23, 59, 59));
    }

    @Test
    @DisplayName("제안 받기를 껐거나 보여 줄 풀이가 없는 사람에게는 번호를 알아도 보낼 수 없다")
    void send_notVisible() {
        given(solutionRepository.findVisible(USER_ID)).willReturn(List.of());

        assertError(() -> offerService.send(COMPANY_MEMBER_ID, sendRequest()), ErrorCode.TALENT_NOT_FOUND);
        verify(offerRepository, never()).save(any());
    }

    @Test
    @DisplayName("수락하면 그때의 이메일이 저장되고 제안한 기업이 볼 수 있다")
    void accept() {
        HeadhuntOffer offer = givenOffer(LocalDateTime.now().minusDays(1));

        ReceivedOfferResponse response = offerService.answer(USER_MEMBER_ID, OFFER_ID, OfferStatus.ACCEPTED);

        assertThat(response.status()).isEqualTo(OfferStatus.ACCEPTED);
        assertThat(response.email()).isEqualTo(EMAIL);
        assertThat(response.respondedAt()).isNotNull();
        assertThat(offer.getProvidedEmail()).isEqualTo(EMAIL);
    }

    @Test
    @DisplayName("거절하면 이메일을 저장하지 않는다")
    void reject() {
        HeadhuntOffer offer = givenOffer(LocalDateTime.now().minusDays(1));

        ReceivedOfferResponse response = offerService.answer(USER_MEMBER_ID, OFFER_ID, OfferStatus.REJECTED);

        assertThat(response.status()).isEqualTo(OfferStatus.REJECTED);
        assertThat(response.respondedAt()).isNotNull();
        assertThat(offer.getProvidedEmail()).isNull();
    }

    @Test
    @DisplayName("7일째 되는 날은 보낸 시각이 지나도 밤 12시까지 답할 수 있다")
    void answerOnLastDay() {
        HeadhuntOffer offer = givenOffer(LocalDateTime.of(2026, 12, 17, 9, 30));

        assertThat(offer.statusAt(LocalDateTime.of(2026, 12, 24, 23, 59, 59))).isEqualTo(OfferStatus.PENDING);
        assertThat(offer.statusAt(LocalDateTime.of(2026, 12, 25, 0, 0))).isEqualTo(OfferStatus.EXPIRED);
    }

    @Test
    @DisplayName("기한이 지나면 만료 처리가 돌기 전이어도 답하거나 취소할 수 없다")
    void expired() {
        HeadhuntOffer offer = givenOffer(LocalDateTime.now().minusDays(8));

        assertError(() -> offerService.answer(USER_MEMBER_ID, OFFER_ID, OfferStatus.ACCEPTED), ErrorCode.HEADHUNT_OFFER_EXPIRED);
        assertError(() -> offerService.cancel(COMPANY_MEMBER_ID, OFFER_ID, OfferStatus.CANCELED), ErrorCode.HEADHUNT_OFFER_EXPIRED);
        assertThat(offer.getProvidedEmail()).isNull();
    }

    @Test
    @DisplayName("취소된 제안은 수락할 수 없고, 답한 제안은 취소하거나 다시 답할 수 없다")
    void alreadyProcessed() {
        HeadhuntOffer canceled = givenOffer(LocalDateTime.now());
        offerService.cancel(COMPANY_MEMBER_ID, OFFER_ID, OfferStatus.CANCELED);
        assertError(() -> offerService.answer(USER_MEMBER_ID, OFFER_ID, OfferStatus.ACCEPTED), ErrorCode.ALREADY_PROCESSED);
        assertThat(canceled.getProvidedEmail()).isNull();
        assertThat(canceled.getRespondedAt()).isNull();

        givenOffer(LocalDateTime.now());
        offerService.answer(USER_MEMBER_ID, OFFER_ID, OfferStatus.REJECTED);
        assertError(() -> offerService.answer(USER_MEMBER_ID, OFFER_ID, OfferStatus.ACCEPTED), ErrorCode.ALREADY_PROCESSED);
        assertError(() -> offerService.cancel(COMPANY_MEMBER_ID, OFFER_ID, OfferStatus.CANCELED), ErrorCode.ALREADY_PROCESSED);
    }

    @ParameterizedTest
    @EnumSource(value = MemberStatus.class, names = "ACTIVE", mode = EnumSource.Mode.EXCLUDE)
    @DisplayName("탈퇴하거나 정지된 기업의 제안은 수락할 수 없고 거절은 할 수 있다")
    void inactiveCompany(MemberStatus status) {
        HeadhuntOffer offer = givenOffer(LocalDateTime.now());
        ReflectionTestUtils.setField(companyMember, "status", status);

        assertError(() -> offerService.answer(USER_MEMBER_ID, OFFER_ID, OfferStatus.ACCEPTED), ErrorCode.HEADHUNT_OFFER_UNAVAILABLE);
        assertThat(offer.getProvidedEmail()).isNull();
        assertThat(offerService.answer(USER_MEMBER_ID, OFFER_ID, OfferStatus.REJECTED).status()).isEqualTo(OfferStatus.REJECTED);
    }

    @Test
    @DisplayName("다른 사람이 받은 제안과 다른 기업이 보낸 제안은 볼 수도 바꿀 수도 없다")
    void others() {
        givenOffer(LocalDateTime.now());
        User otherUser = User.builder().member(member("other@example.com", Role.USER)).nickname("다른사람").build();
        ReflectionTestUtils.setField(otherUser, "userId", 99L);
        given(accessChecker.findActiveUser(98L)).willReturn(otherUser);
        given(accessChecker.findApprovedCompany(97L)).willReturn(company(96L, member("c@example.com", Role.COMPANY)));

        assertError(() -> offerService.getReceivedOffer(98L, OFFER_ID), ErrorCode.ACCESS_DENIED);
        assertError(() -> offerService.answer(98L, OFFER_ID, OfferStatus.ACCEPTED), ErrorCode.ACCESS_DENIED);
        assertError(() -> offerService.cancel(97L, OFFER_ID, OfferStatus.CANCELED), ErrorCode.ACCESS_DENIED);
    }

    @ParameterizedTest
    @EnumSource(OfferStatus.class)
    @DisplayName("구직자는 수락과 거절만, 기업은 취소만 보낼 수 있다")
    void invalidStatus(OfferStatus status) {
        if (status != OfferStatus.ACCEPTED && status != OfferStatus.REJECTED) {
            assertError(() -> offerService.answer(USER_MEMBER_ID, OFFER_ID, status), ErrorCode.INVALID_INPUT);
        }
        if (status != OfferStatus.CANCELED) {
            assertError(() -> offerService.cancel(COMPANY_MEMBER_ID, OFFER_ID, status), ErrorCode.INVALID_INPUT);
        }
    }

    @Test
    @DisplayName("닉네임에 적은 연락처는 기업에 가려서 보여 준다")
    void maskNickname() {
        givenOffer(LocalDateTime.now());
        ReflectionTestUtils.setField(user, "nickname", "01012345678");

        SentOfferResponse response = offerService.cancel(COMPANY_MEMBER_ID, OFFER_ID, OfferStatus.CANCELED);

        assertThat(response.nickname()).isEqualTo("[가림]");
        assertThat(response.email()).isNull();
    }

    @Test
    @DisplayName("보낸 제안 목록은 상태별 개수와 구직자가 활동 중인지를 함께 준다")
    void sentOffers() {
        HeadhuntOffer offer = givenOffer(LocalDateTime.now().minusDays(1));
        ReflectionTestUtils.setField(user.getMember(), "status", MemberStatus.INACTIVE);
        given(offerRepository.findSent(eq(COMPANY_ID), eq(OfferStatus.PENDING), any(), any()))
                .willReturn(new PageImpl<>(List.of(offer), PageRequest.of(0, 10), 1));
        given(offerRepository.countSentByStatus(eq(COMPANY_ID), any()))
                .willReturn(List.of(count(OfferStatus.PENDING, 1), count(OfferStatus.ACCEPTED, 2)));

        SentOfferListResponse response = offerService.getSentOffers(COMPANY_MEMBER_ID,
                new OfferListRequest(OfferStatus.PENDING, null, null));

        assertThat(response.counts()).isEqualTo(new OfferCounts(3, 1, 2, 0, 0, 0));
        assertThat(response.totalElements()).isEqualTo(1);
        assertThat(response.items()).singleElement()
                .satisfies(item -> assertThat(item.isUserActive()).isFalse());
    }

    private OfferStatusCount count(OfferStatus status, long count) {
        return new OfferStatusCount() {
            @Override
            public OfferStatus getStatus() {
                return status;
            }

            @Override
            public long getCount() {
                return count;
            }
        };
    }

    private HeadhuntOffer givenOffer(LocalDateTime createdAt) {
        HeadhuntOffer offer = HeadhuntOffer.builder()
                .company(company)
                .user(user)
                .field(field)
                .positionName("백엔드 개발자")
                .employmentType(EmploymentType.FULL_TIME)
                .location("서울")
                .message("안녕하세요.")
                .now(createdAt)
                .build();
        lenient().when(offerRepository.findByIdForUpdate(OFFER_ID)).thenReturn(Optional.of(offer));
        lenient().when(offerRepository.findById(OFFER_ID)).thenReturn(Optional.of(offer));
        return offer;
    }

    private OfferSendRequest sendRequest() {
        return new OfferSendRequest(USER_ID, "백엔드 개발자", FIELD_ID, EmploymentType.FULL_TIME, "서울", "안녕하세요.");
    }

    private Member member(String email, Role role) {
        Member member = Member.builder().email(email).password("pw").role(role).build();
        ReflectionTestUtils.setField(member, "status", MemberStatus.ACTIVE);
        return member;
    }

    private Company company(Long companyId, Member member) {
        Company result = Company.builder().member(member).companyName("다온페이").businessNumber("9990000101").build();
        ReflectionTestUtils.setField(result, "companyId", companyId);
        return result;
    }

    private void assertError(ThrowingCallable call, ErrorCode errorCode) {
        assertThatThrownBy(call)
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(errorCode);
    }
}
