package com.slop.orot.domain.user.service;

import com.slop.orot.domain.user.dto.EmailConsentResponse;
import com.slop.orot.domain.user.dto.EmailConsentUpdateRequest;
import com.slop.orot.domain.user.dto.EmailTransferListRequest;
import com.slop.orot.domain.user.dto.EmailTransferListResponse;
import com.slop.orot.domain.user.dto.EmailTransferResponse;
import com.slop.orot.domain.user.dto.NicknameCheckResponse;
import com.slop.orot.domain.user.dto.UserProfileResponse;
import com.slop.orot.domain.user.dto.UserProfileUpdateRequest;
import com.slop.orot.domain.user.entity.User;
import com.slop.orot.domain.user.repository.EmailTransferRow;
import com.slop.orot.domain.user.repository.UserRepository;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class UserService {

    private static final int DEFAULT_TRANSFER_PAGE_SIZE = 10;

    private final UserRepository userRepository;

    /**
     * 내 프로필을 조회한다.
     *
     * @param memberId 로그인한 회원 ID
     * @return 이메일과 닉네임
     * @throws BusinessException 참여자 계정이 아닐 때 (기업·관리자는 tbl_user에 행이 없다)
     * */
    @Transactional(readOnly = true)
    public UserProfileResponse getMyProfile(Long memberId) {
        return UserProfileResponse.from(findUser(memberId));
    }

    /**
     * 닉네임을 쓸 수 있는지 확인한다. 지금 내 닉네임과 같으면 쓸 수 있다고 본다.
     *
     * @param memberId 로그인한 회원 ID
     * @param nickname 확인할 닉네임
     * @return 사용 가능 여부
     * @throws BusinessException 참여자 계정이 아닐 때
     * */
    @Transactional(readOnly = true)
    public NicknameCheckResponse checkNickname(Long memberId, String nickname) {
        User user = findUser(memberId);

        boolean available = user.getNickname().equals(nickname)
                || !userRepository.existsByNickname(nickname);

        return new NicknameCheckResponse(available);
    }

    /**
     * 내 프로필을 수정한다. 닉네임은 중복 검사를 통과해야 바꿀 수 있다.
     *
     * @param memberId 로그인한 회원 ID
     * @param userProfileUpdateRequest 새 닉네임이 담긴 수정 요청
     * @return 수정된 프로필
     * @throws BusinessException 참여자 계정이 아니거나, 다른 참여자가 쓰는 닉네임일 때
     * */
    @Transactional
    public UserProfileResponse updateMyProfile(Long memberId, UserProfileUpdateRequest userProfileUpdateRequest) {
        User user = findUser(memberId);
        String nickname = userProfileUpdateRequest.nickname();

        // 같은 닉네임이면 바꿀 것이 없다
        if (user.getNickname().equals(nickname)) {
            return UserProfileResponse.from(user);
        }

        if (userRepository.existsByNickname(nickname)) {
            throw new BusinessException(ErrorCode.DUPLICATE_NICKNAME);
        }

        user.changeNickname(nickname);

        // 두 사람이 같은 닉네임으로 동시에 바꾸면 검사를 둘 다 통과하므로, DB 유니크 제약에 걸린 쪽은 409로 돌려준다
        try {
            userRepository.flush();
        } catch (DataIntegrityViolationException e) {
            throw new BusinessException(ErrorCode.DUPLICATE_NICKNAME);
        }

        return UserProfileResponse.from(user);
    }

    /**
     * [USER-004] 가입 때 정한 이메일 제공 동의 상태를 조회한다.
     *
     * @param memberId 로그인한 회원 ID
     * @return 동의 여부와 동의 시각
     * @throws BusinessException 참여자 계정이 아닐 때
     * */
    @Transactional(readOnly = true)
    public EmailConsentResponse getMyEmailConsent(Long memberId) {
        return EmailConsentResponse.from(findUser(memberId));
    }

    /**
     * [USER-004] 이메일 제공 동의를 철회하거나 다시 동의한다.
     * 철회하면 이후 기업의 이메일 요청(MATCH-003)이 막히고, 이미 제공된 이메일은 되돌리지 않는다.
     * 지금과 같은 값을 보내면 바꾸지 않는다(동의 시각도 그대로).
     *
     * @param memberId 로그인한 회원 ID
     * @param request  동의 여부 (true 동의, false 철회)
     * @return 바뀐 동의 상태
     * @throws BusinessException 참여자 계정이 아닐 때
     * */
    @Transactional
    public EmailConsentResponse updateMyEmailConsent(Long memberId, EmailConsentUpdateRequest request) {
        User user = findUser(memberId);

        if (request.agreed()) {
            user.agreeEmailProvision(LocalDateTime.now());
        } else {
            user.revokeEmailProvision();
        }

        return EmailConsentResponse.from(user);
    }

    /**
     * 내 이메일이 기업에 전달된 내역을 최신순으로 조회한다.
     *
     * @param memberId 로그인한 회원 ID
     * @param request  종류 필터와 페이지
     * @return 전달 내역 한 페이지
     * @throws BusinessException 참여자 계정이 아닐 때
     */
    @Transactional(readOnly = true)
    public EmailTransferListResponse getEmailTransfers(Long memberId, EmailTransferListRequest request) {
        // 로그인한 회원의 참여자 정보를 찾는다
        User user = findUser(memberId);

        // 페이지 번호와 크기를 보내지 않으면 첫 페이지, 10개로 본다
        int page = request.page() == null ? 0 : request.page();
        int size = request.size() == null ? DEFAULT_TRANSFER_PAGE_SIZE : request.size();

        // 종류를 보내지 않으면 빈 문자열로 넘겨 두 종류를 모두 읽는다
        String type = request.type() == null ? "" : request.type().name();

        // 수락한 포지션 제안과 이메일이 제공된 연락처 요청을 합쳐 최신순으로 읽는다
        Page<EmailTransferRow> rows = userRepository.findEmailTransfers(
                user.getUserId(), type, PageRequest.of(page, size));

        // 전달 내역과 페이지 번호·크기, 전체 건수·전체 페이지 수를 응답으로 반환
        return new EmailTransferListResponse(
                rows.getContent().stream().map(EmailTransferResponse::from).toList(),
                page,
                size,
                rows.getTotalElements(),
                rows.getTotalPages());
    }

    private User findUser(Long memberId) {
        return userRepository.findByMember_MemberId(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ACCESS_DENIED));
    }
}
