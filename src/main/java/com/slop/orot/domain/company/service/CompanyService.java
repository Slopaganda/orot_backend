package com.slop.orot.domain.company.service;

import com.slop.orot.domain.company.dto.CompanyProfileResponse;
import com.slop.orot.domain.company.dto.CompanyProfileUpdateRequest;
import com.slop.orot.domain.company.entity.Company;
import com.slop.orot.domain.company.repository.CompanyRepository;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CompanyService {

    private final CompanyRepository companyRepository;

    /**
     * 내 기업 정보 조회
     * 기업 ID를 받지 않고 로그인한 회원 ID로만 찾아, 남의 기업 정보는 볼 수 없다.
     *
     * @param memberId 로그인한 회원 ID
     * @return 기업명, 사업자등록번호, 가입 일시, 마지막 저장 시각, 산업 분야, 기업 소개, 대표 이미지, 인증 상태
     * @throws BusinessException 로그인한 회원의 기업 정보가 없으면 COMPANY_NOT_FOUND
     */
    @Transactional(readOnly = true)
    public CompanyProfileResponse getMyProfile(Long memberId) {
        // 로그인한 회원의 기업을 읽는다. 참여자 계정처럼 기업이 없으면 404
        Company company = companyRepository.findByMember_MemberId(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.COMPANY_NOT_FOUND));

        // 가입 일시는 회원에서 읽으므로 트랜잭션 안에서 응답을 만든다
        return CompanyProfileResponse.from(company);
    }

    /**
     * 내 기업 정보 저장
     * 처음 저장하면 인증 신청이 되고, 반려된 기업은 다시 심사 중이 된다.
     *
     * @param memberId 로그인한 회원 ID
     * @param request  산업 분야, 기업 소개
     * @return 저장한 뒤의 기업 정보와 인증 상태
     * @throws BusinessException 로그인한 회원의 기업 정보가 없으면 COMPANY_NOT_FOUND
     */
    @Transactional
    public CompanyProfileResponse updateMyProfile(Long memberId, CompanyProfileUpdateRequest request) {
        // 저장하는 동안 인증 상태가 바뀌지 않게 잠그고 읽는다
        Company company = companyRepository.findByMemberIdForUpdate(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.COMPANY_NOT_FOUND));

        // 값을 바꾼다. 반려된 기업은 심사 중으로 돌아가고 마지막 저장 시각도 갱신된다
        company.updateProfile(request.industry(), request.introduction());

        // 바뀐 수정 시각이 응답에 담기도록 먼저 DB에 반영한다
        companyRepository.flush();

        // 저장된 기업 정보를 돌려준다. 응답 항목은 조회 API와 같다
        return CompanyProfileResponse.from(company);
    }
}
