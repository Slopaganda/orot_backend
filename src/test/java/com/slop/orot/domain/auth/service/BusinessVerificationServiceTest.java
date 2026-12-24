package com.slop.orot.domain.auth.service;

import com.slop.orot.domain.auth.dto.BusinessVerificationRequest;
import com.slop.orot.domain.auth.repository.EmailVerificationRepository;
import com.slop.orot.domain.company.repository.CompanyRepository;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import com.slop.orot.infra.business.NtsBusinessClient;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.BDDMockito.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BusinessVerificationServiceTest {
    @Mock EmailVerificationRepository emails;
    @Mock CompanyRepository companies;
    @Mock NtsBusinessClient nts;
    @InjectMocks BusinessVerificationService service;

    private BusinessVerificationRequest request(String number) {
        return new BusinessVerificationRequest("test@example.com", "token", "테스트기업",
                number, "대표자", LocalDate.of(2020, 1, 1));
    }

    @Test
    void expiredEmailDoesNotCallExternalApi() {
        assertThatThrownBy(() -> service.verify(request("1234567891")))
                .isInstanceOf(BusinessException.class).extracting("errorCode").isEqualTo(ErrorCode.EMAIL_NOT_VERIFIED);
        verifyNoInteractions(nts, companies);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"1234567890", "0000000000", "123-45-67891", "abcdefghij", "123"})
    void rejectsMalformedOrInvalidChecksum(String number) {
        given(emails.isVerified("test@example.com", "token")).willReturn(true);
        assertThatThrownBy(() -> service.verify(request(number)))
                .isInstanceOf(BusinessException.class).extracting("errorCode").isEqualTo(ErrorCode.BUSINESS_NUMBER_INVALID);
        verifyNoInteractions(nts, companies);
    }

    @Test
    void checksNtsThenDuplicate() {
        var request = request("1234567891");
        given(emails.isVerified(request.email(), request.emailToken())).willReturn(true);
        service.verify(request);
        var order = inOrder(nts, companies);
        order.verify(nts).verify(request);
        order.verify(companies).existsByBusinessNumber(request.businessNumber());
    }

    @Test
    void rejectsExistingBusinessAfterNtsCheck() {
        var request = request("1234567891");
        given(emails.isVerified(request.email(), request.emailToken())).willReturn(true);
        given(companies.existsByBusinessNumber(request.businessNumber())).willReturn(true);
        assertThatThrownBy(() -> service.verify(request))
                .extracting("errorCode").isEqualTo(ErrorCode.DUPLICATE_BUSINESS_NUMBER);
    }

    @Test
    void failedNtsCheckDoesNotProceedToDuplicate() {
        var request = request("1234567891");
        given(emails.isVerified(request.email(), request.emailToken())).willReturn(true);
        willThrow(new BusinessException(ErrorCode.BUSINESS_INFORMATION_MISMATCH)).given(nts).verify(request);
        assertThatThrownBy(() -> service.verify(request))
                .extracting("errorCode").isEqualTo(ErrorCode.BUSINESS_INFORMATION_MISMATCH);
        verifyNoInteractions(companies);
    }
}
