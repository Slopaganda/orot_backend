package com.slop.orot.domain.company.service;

import com.slop.orot.domain.company.dto.CompanyProfileResponse;
import com.slop.orot.domain.company.dto.CompanyProfileUpdateRequest;
import com.slop.orot.domain.company.dto.VerificationStatus;
import com.slop.orot.domain.company.entity.Company;
import com.slop.orot.domain.company.repository.CompanyRepository;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import com.slop.orot.infra.storage.FileStorage;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.util.Locale;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class CompanyService {

    // 저장 폴더. uploads 안에 생긴다
    private static final String IMAGE_DIRECTORY = "company-images";

    // 저장 경로 앞에 붙여 화면에 내려줄 주소를 만든다
    private static final String URL_ROOT = "/api/";

    // 올릴 수 있는 이미지 확장자 (jpg와 jpeg는 같은 형식)
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("jpg", "jpeg", "png", "webp");

    private final CompanyRepository companyRepository;
    private final FileStorage fileStorage;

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

        // 심사 중에는 관리자가 보는 내용이 바뀌지 않도록 수정을 막는다
        validateNotUnderReview(company);

        // 값을 바꾼다. 반려된 기업은 심사 중으로 돌아가고 마지막 저장 시각도 갱신된다
        company.updateProfile(request.industry(), request.introduction());

        // 바뀐 수정 시각이 응답에 담기도록 먼저 DB에 반영한다
        companyRepository.flush();

        // 저장된 기업 정보를 돌려준다. 응답 항목은 조회 API와 같다
        return CompanyProfileResponse.from(company);
    }

    /**
     * 내 기업 대표 이미지 등록·변경
     * 새 파일을 저장해 주소를 바꾸고, 이전 파일은 DB 반영이 끝난 뒤에 지운다.
     *
     * @param memberId 로그인한 회원 ID
     * @param file     업로드한 이미지
     * @return 바꾼 뒤의 기업 정보
     * @throws BusinessException 기업 정보가 없으면 COMPANY_NOT_FOUND, 파일이 없거나 형식이 다르면 COMPANY_IMAGE_INVALID
     */
    @Transactional
    public CompanyProfileResponse updateMyImage(Long memberId, MultipartFile file) {
        // 업로드 가능한 형식인지 먼저 확인한다
        validateImage(file);

        // 로그인한 회원의 기업을 잠그고 읽는다
        Company company = companyRepository.findByMemberIdForUpdate(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.COMPANY_NOT_FOUND));

        // 심사 중에는 수정을 막는다. 파일을 저장하기 전에 확인해 쓸모없는 파일이 남지 않게 한다
        validateNotUnderReview(company);

        // 지울 파일을 알 수 있게 옛 주소를 먼저 담아 둔다
        String oldImageUrl = company.getImageUrl();

        // 파일을 저장하고, DB 반영에 실패하면 방금 저장한 파일을 지운다
        String storedPath = fileStorage.store(file, IMAGE_DIRECTORY);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status != STATUS_COMMITTED) {
                    fileStorage.delete(storedPath);
                }
            }
        });

        // 새 주소로 바꾸고, 저장이 성공하면 옛 파일을 지운다
        company.changeImageUrl(URL_ROOT + storedPath);
        deleteImageAfterCommit(oldImageUrl);

        // 바뀐 수정 시각이 응답에 담기도록 먼저 DB에 반영한다
        companyRepository.flush();

        // 바뀐 기업 정보를 돌려준다
        return CompanyProfileResponse.from(company);
    }

    /**
     * 내 기업 대표 이미지 삭제
     * 주소를 비워 기본 이미지로 되돌린다. 이미지가 없으면 아무것도 바꾸지 않는다.
     *
     * @param memberId 로그인한 회원 ID
     * @throws BusinessException 로그인한 회원의 기업 정보가 없으면 COMPANY_NOT_FOUND
     */
    @Transactional
    public void deleteMyImage(Long memberId) {
        // 로그인한 회원의 기업을 잠그고 읽는다
        Company company = companyRepository.findByMemberIdForUpdate(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.COMPANY_NOT_FOUND));

        // 심사 중에는 이미지가 없어도 수정 시각이 바뀌지 않도록 먼저 막는다
        validateNotUnderReview(company);

        // 지울 파일을 알 수 있게 옛 주소를 먼저 담아 둔다
        String oldImageUrl = company.getImageUrl();

        // 이미지가 없으면 바꾸지 않고 끝낸다
        if (oldImageUrl == null) {
            return;
        }

        // 주소를 비우고, 저장이 성공하면 파일을 지운다
        company.changeImageUrl(null);
        deleteImageAfterCommit(oldImageUrl);
    }

    // 인증을 신청해 심사 중인 기업이면 수정을 막는다. 가입만 한 기업, 승인·반려된 기업은 수정할 수 있다
    private void validateNotUnderReview(Company company) {
        if (VerificationStatus.from(company) == VerificationStatus.PENDING) {
            throw new BusinessException(ErrorCode.COMPANY_UNDER_REVIEW);
        }
    }

    // 파일이 있고 허용한 확장자인지 확인한다. 크기 제한은 multipart 설정이 맡는다
    private void validateImage(MultipartFile file) {
        // 파일이 없거나 빈 파일
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ErrorCode.COMPANY_IMAGE_INVALID);
        }

        // 확장자가 없거나 허용하지 않는 형식
        String extension = StringUtils.getFilenameExtension(file.getOriginalFilename());
        if (extension == null || !ALLOWED_EXTENSIONS.contains(extension.toLowerCase(Locale.ROOT))) {
            throw new BusinessException(ErrorCode.COMPANY_IMAGE_INVALID);
        }
    }

    // 우리 저장소에 있는 파일만, DB 반영이 끝난 뒤에 지운다. 롤백되면 파일은 그대로 남는다
    private void deleteImageAfterCommit(String imageUrl) {
        // 이미지가 없거나 우리 저장소의 파일이 아니면 지우지 않는다
        if (imageUrl == null || !imageUrl.startsWith(URL_ROOT + IMAGE_DIRECTORY + "/")) {
            return;
        }

        // 주소에서 /api/ 를 떼면 저장 경로가 된다
        String storedPath = imageUrl.substring(URL_ROOT.length());

        // DB 저장이 성공한 뒤에 지우도록 예약한다
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                fileStorage.delete(storedPath);
            }
        });
    }
}
