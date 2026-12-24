package com.slop.orot.domain.auth.service;

import com.slop.orot.domain.auth.dto.BusinessVerificationRequest;
import com.slop.orot.domain.auth.repository.EmailVerificationRepository;
import com.slop.orot.domain.company.repository.CompanyRepository;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import com.slop.orot.infra.business.NtsBusinessClient;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class BusinessVerificationService {

    private final EmailVerificationRepository emailVerificationRepository;
    private final CompanyRepository companyRepository;
    private final NtsBusinessClient ntsBusinessClient;

    // 확인 버튼과 최종 가입에서 같은 검증을 한다. 브라우저의 확인 상태를 신뢰하지 않는다.
    public void verify(BusinessVerificationRequest request) {
        if (!emailVerificationRepository.isVerified(request.email(), request.emailToken())) {
            throw new BusinessException(ErrorCode.EMAIL_NOT_VERIFIED);
        }
        if (!hasValidChecksum(request.businessNumber())) {
            throw new BusinessException(ErrorCode.BUSINESS_NUMBER_INVALID);
        }

        ntsBusinessClient.verify(request);

        if (companyRepository.existsByBusinessNumber(request.businessNumber())) {
            throw new BusinessException(ErrorCode.DUPLICATE_BUSINESS_NUMBER);
        }
    }

    static boolean hasValidChecksum(String number) {
        if (number == null || !number.matches("[0-9]{10}") || number.chars().allMatch(c -> c == '0')) {
            return false;
        }
        int[] weights = {1, 3, 7, 1, 3, 7, 1, 3, 5};
        int sum = 0;
        for (int i = 0; i < weights.length; i++) {
            sum += (number.charAt(i) - '0') * weights[i];
        }
        sum += (number.charAt(8) - '0') * 5 / 10;
        return (10 - sum % 10) % 10 == number.charAt(9) - '0';
    }
}
