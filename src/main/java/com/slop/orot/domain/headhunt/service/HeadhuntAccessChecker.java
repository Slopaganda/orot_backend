package com.slop.orot.domain.headhunt.service;

import com.slop.orot.domain.company.entity.Company;
import com.slop.orot.domain.company.entity.CompanyStatus;
import com.slop.orot.domain.company.repository.CompanyRepository;
import com.slop.orot.domain.member.entity.MemberStatus;
import com.slop.orot.domain.user.entity.User;
import com.slop.orot.domain.user.repository.UserRepository;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

// 포지션 제안 API의 공통 접근 확인. 탈퇴하거나 정지된 회원도 Access Token이 끝날 때까지는 요청을 보낼 수 있어 상태를 매번 확인한다.
@Component
@RequiredArgsConstructor
public class HeadhuntAccessChecker {

    private final UserRepository userRepository;
    private final CompanyRepository companyRepository;

    /**
     * 로그인한 구직자를 찾는다.
     *
     * @param memberId 로그인한 회원 ID
     * @return 활동 중인 구직자
     * @throws BusinessException 구직자가 아니거나(ACCESS_DENIED) 활성 상태가 아닐 때(INACTIVE_MEMBER)
     */
    public User findActiveUser(Long memberId) {
        User user = userRepository.findByMember_MemberId(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ACCESS_DENIED));

        if (user.getMember().getStatus() != MemberStatus.ACTIVE) {
            throw new BusinessException(ErrorCode.INACTIVE_MEMBER);
        }

        return user;
    }

    /**
     * 로그인한 기업을 찾는다. 승인이 취소됐을 수 있어 요청할 때마다 확인한다.
     *
     * @param memberId 로그인한 회원 ID
     * @return 활동 중이고 승인된 기업
     * @throws BusinessException 기업이 아니거나(ACCESS_DENIED), 활성 상태가 아니거나(INACTIVE_MEMBER),
     *                           승인되지 않았을 때(HEADHUNT_COMPANY_NOT_APPROVED)
     */
    public Company findApprovedCompany(Long memberId) {
        Company company = companyRepository.findByMember_MemberId(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ACCESS_DENIED));

        if (company.getMember().getStatus() != MemberStatus.ACTIVE) {
            throw new BusinessException(ErrorCode.INACTIVE_MEMBER);
        }
        if (company.getProcessStatus() != CompanyStatus.APPROVED) {
            throw new BusinessException(ErrorCode.HEADHUNT_COMPANY_NOT_APPROVED);
        }

        return company;
    }
}
