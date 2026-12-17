package com.slop.orot.domain.problem.service;

import com.slop.orot.domain.problem.entity.ProblemStatus;
import com.slop.orot.domain.problem.repository.ProblemBookmarkRepository;
import com.slop.orot.domain.problem.repository.ProblemRepository;
import com.slop.orot.domain.user.entity.User;
import com.slop.orot.domain.user.repository.UserRepository;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ProblemBookmarkService {

    private final ProblemBookmarkRepository bookmarkRepository;
    private final ProblemRepository problemRepository;
    private final UserRepository userRepository;

    /**
     * 문제를 관심 문제로 담는다. 이미 담은 문제를 다시 담아도 오류 없이 넘어간다.
     *
     * @param memberId  로그인한 회원 ID
     * @param problemId 담을 문제 ID
     * @throws BusinessException 참여자 정보가 없으면 ACCESS_DENIED, 모집 중(OPEN)이 아니면 PROBLEM_NOT_FOUND
     */
    @Transactional
    public void addBookmark(Long memberId, Long problemId) {
        // 로그인한 회원의 참여자 정보 조회
        User user = userRepository.findByMember_MemberId(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ACCESS_DENIED));

        // 모집 중(OPEN)인 문제만 담을 수 있다. 없는 문제와 OPEN이 아닌 문제는 404를 던진다.
        problemRepository.findById(problemId)
                .filter(problem -> problem.getStatus() == ProblemStatus.OPEN)
                .orElseThrow(() -> new BusinessException(ErrorCode.PROBLEM_NOT_FOUND));

        // 반환값 없음(컨트롤러가 204). 이미 담은 문제면 DB가 삽입을 건너뛰어 오류가 나지 않는다.
        bookmarkRepository.addIfAbsent(user.getUserId(), problemId);
    }

    /**
     * 관심 문제에서 뺀다. 담지 않았거나 이후에 숨겨진 문제여도 오류 없이 넘어간다.
     *
     * @param memberId  로그인한 회원 ID
     * @param problemId 뺄 문제 ID
     * @throws BusinessException 참여자 정보가 없으면 ACCESS_DENIED
     */
    @Transactional
    public void removeBookmark(Long memberId, Long problemId) {
        // 로그인한 회원의 참여자 정보 조회
        User user = userRepository.findByMember_MemberId(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ACCESS_DENIED));

        // 반환값 없음(컨트롤러가 204). 담지 않은 문제여도 지울 행이 없을 뿐 오류가 나지 않는다.
        bookmarkRepository.deleteByUserAndProblem(user.getUserId(), problemId);
    }
}
