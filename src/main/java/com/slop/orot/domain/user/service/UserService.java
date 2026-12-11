package com.slop.orot.domain.user.service;

import com.slop.orot.domain.user.dto.NicknameCheckResponse;
import com.slop.orot.domain.user.dto.SolutionHistoryItemResponse;
import com.slop.orot.domain.user.dto.SolutionHistoryRequest;
import com.slop.orot.domain.user.dto.SolutionHistoryResponse;
import com.slop.orot.domain.user.dto.UserProfileResponse;
import com.slop.orot.domain.user.dto.UserProfileUpdateRequest;
import com.slop.orot.domain.user.entity.User;
import com.slop.orot.domain.user.repository.SolutionHistoryRepository;
import com.slop.orot.domain.user.repository.UserRepository;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class UserService {

    private static final int DEFAULT_PAGE_SIZE = 20;

    private final UserRepository userRepository;
    private final SolutionHistoryRepository solutionHistoryRepository;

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
     * [USER-003] 내가 푼 실무 문제와 AI 연습 문제를 한 목록으로 최신순 조회한다.
     * 실무 풀이는 제출 시각(제출 전이면 마지막으로 저장한 시각), 연습 풀이는 제출 시각으로 정렬한다. 취소한 실무 풀이는 뺀다.
     * 항목을 누르면 type에 따라 실무 풀이 상세(SUB-003)나 연습 이력 상세(PRAC-006)로 이동한다.
     *
     * @param memberId 로그인한 회원 ID
     * @param request 종류(실무·연습, 없으면 둘 다), 페이지 번호·크기
     * @return 풀이 내역 한 페이지와 페이지 정보
     * @throws BusinessException 참여자 계정이 아닐 때
     * */
    @Transactional(readOnly = true)
    public SolutionHistoryResponse getMySolutions(Long memberId, SolutionHistoryRequest request) {
        User user = findUser(memberId);
        int page = request.page() == null ? 0 : request.page();
        int size = request.size() == null ? DEFAULT_PAGE_SIZE : request.size();

        // 페이지 번호가 아주 크면 int 곱셈이 넘쳐 음수가 되므로 long으로 계산한다
        long offset = (long) page * size;
        List<SolutionHistoryItemResponse> items = solutionHistoryRepository.findPage(
                user.getUserId(), request.type(), LocalDateTime.now(), offset, size);
        long totalElements = solutionHistoryRepository.count(user.getUserId(), request.type());
        int totalPages = (int) ((totalElements + size - 1) / size);

        return new SolutionHistoryResponse(items, page, size, totalElements, totalPages);
    }

    private User findUser(Long memberId) {
        return userRepository.findByMember_MemberId(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ACCESS_DENIED));
    }
}
