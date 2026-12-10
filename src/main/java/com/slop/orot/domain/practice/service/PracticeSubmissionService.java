package com.slop.orot.domain.practice.service;

import com.slop.orot.domain.practice.dto.PracticeSubmissionCreateRequest;
import com.slop.orot.domain.practice.dto.PracticeSubmissionCreateResponse;
import com.slop.orot.domain.practice.entity.PracticeProblem;
import com.slop.orot.domain.practice.entity.PracticeSubmission;
import com.slop.orot.domain.practice.repository.PracticeProblemRepository;
import com.slop.orot.domain.practice.repository.PracticeSubmissionRepository;
import com.slop.orot.domain.user.entity.User;
import com.slop.orot.domain.user.repository.UserRepository;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PracticeSubmissionService {

    private final PracticeSubmissionRepository practiceSubmissionRepository;
    private final PracticeProblemRepository practiceProblemRepository;
    private final UserRepository userRepository;

    /**
     * 연습 문제 풀이 제출을 처리한다.
     * 참여자와 문제를 확인한 뒤 평가 중(EVALUATING) 상태로 저장한다.
     * 답안은 문제 난이도에 정해진 최대 글자 수까지만 받는다.
     * 같은 문제를 다시 풀어도 이전 풀이를 고치지 않고 새 제출 건을 만든다.
     *
     * @param memberId 로그인한 회원 ID
     * @param practiceProblemId 푼 연습 문제 ID
     * @param practiceSubmissionCreateRequest 답안이 담긴 제출 요청
     * @return 저장된 제출 건의 ID와 상태가 담긴 응답
     * @throws BusinessException 참여자가 아니거나, 문제가 없거나 공개 상태가 아니거나, 답안이 너무 길 때
     *
     */
    @Transactional
    public PracticeSubmissionCreateResponse submit(Long memberId, Long practiceProblemId,
                                                   PracticeSubmissionCreateRequest practiceSubmissionCreateRequest) {
        // 기업·관리자 계정은 tbl_user에 행이 없으므로 참여자가 아니면 여기서 걸러진다.
        User user = userRepository.findByMember_MemberId(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ACCESS_DENIED));

        PracticeProblem practiceProblem = practiceProblemRepository.findPublishedById(practiceProblemId)
                .orElseThrow(() -> new BusinessException(ErrorCode.PRACTICE_PROBLEM_NOT_FOUND));

        if (practiceSubmissionCreateRequest.content().length() > practiceProblem.getDifficulty().getMaxAnswerLength()) {
            throw new BusinessException(ErrorCode.PRACTICE_ANSWER_TOO_LONG);
        }

        PracticeSubmission practiceSubmission = PracticeSubmission.builder()
                .practiceProblem(practiceProblem)
                .user(user)
                .content(practiceSubmissionCreateRequest.content())
                .build();
        practiceSubmissionRepository.save(practiceSubmission);

        return new PracticeSubmissionCreateResponse(
                practiceSubmission.getPracticeSubmissionId(), practiceSubmission.getStatus());
    }
}
