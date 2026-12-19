package com.slop.orot.domain.admin.service;

import com.slop.orot.domain.admin.dto.AdminCompanyResponse;
import com.slop.orot.domain.admin.dto.CompanyVerificationRequest;
import com.slop.orot.domain.admin.dto.VerificationDecision;
import com.slop.orot.domain.company.dto.VerificationStatus;
import com.slop.orot.domain.company.entity.Company;
import com.slop.orot.domain.company.entity.CompanyStatus;
import com.slop.orot.domain.company.repository.CompanyRepository;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 관리자의 기업 승인 기능
 * 접근 권한은 SecurityConfig가 /api/admin/**를 ADMIN에게만 열어 막는다.
 * */
@Service
@RequiredArgsConstructor
public class AdminCompanyService {

    private final CompanyRepository companyRepository;

    /**
     * 인증 상태별 기업 목록을 신청 시각 최신순으로 돌려준다.
     * 심사 중(PENDING)에는 가입만 하고 인증을 신청하지 않은 기업이 들어가지 않는다.
     *
     * @param verifyStatus 심사 중, 승인, 반려 중 하나
     * @throws BusinessException INVALID_INPUT: 미신청(NOT_REQUESTED)을 요청했을 때
     */
    @Transactional(readOnly = true)
    public List<AdminCompanyResponse> getCompanies(VerificationStatus verifyStatus) {

        CompanyStatus status = switch (verifyStatus) {
            case PENDING -> CompanyStatus.PENDING;
            case APPROVED ->  CompanyStatus.APPROVED;
            case REJECTED ->  CompanyStatus.REJECTED;
            case NOT_REQUESTED -> throw new BusinessException(ErrorCode.INVALID_INPUT);
        };

        return companyRepository.findAllByProcessStatusWithMember(status).stream()
                .filter(company -> VerificationStatus.from(company) == verifyStatus)
                .map(AdminCompanyResponse::from)
                .toList();
    }

    /**
     * 심사 중인 기업을 승인하거나 반려한다. 사유는 앞뒤 공백을 지우고 저장하며, 비어 있으면 저장하지 않는다.
     * 기업 행을 잠그고 처리하므로 같은 기업을 동시에 처리하거나 기업의 저장과 겹쳐도 한 번만 처리된다.
     *
     * @throws BusinessException COMPANY_NOT_FOUND: 기업이 없을 때,
     *                           ALREADY_PROCESSED: 이미 승인·반려된 기업일 때,
     *                           COMPANY_NOT_REQUESTED: 인증을 신청하지 않은 기업일 때
     */
    @Transactional
    public AdminCompanyResponse process(Long companyId, CompanyVerificationRequest request) {
        Company company = companyRepository.findByIdForUpdate(companyId)
                .orElseThrow(() -> new BusinessException(ErrorCode.COMPANY_NOT_FOUND));

        if (company.getProcessStatus() != CompanyStatus.PENDING) {
            throw new BusinessException(ErrorCode.ALREADY_PROCESSED);
        }

        if (VerificationStatus.from(company) == VerificationStatus.NOT_REQUESTED) {
            throw new BusinessException(ErrorCode.COMPANY_NOT_REQUESTED);
        }

        String trimmed = request.reason() == null ? null : request.reason().trim();
        String reason = (trimmed == null || trimmed.isEmpty()) ? null : trimmed;

        if (request.decision() == VerificationDecision.APPROVE) {
            company.approve(reason);
        } else {
            company.reject(reason);
        }

        return AdminCompanyResponse.from(company);
    }
}
