package com.slop.orot.domain.practice.service;

import com.slop.orot.domain.practice.dto.PracticeCriteriaResponse;
import com.slop.orot.domain.practice.dto.PracticeProblemDrawRequest;
import com.slop.orot.domain.practice.dto.PracticeProblemResponse;
import com.slop.orot.domain.practice.entity.PracticeProblem;
import com.slop.orot.domain.practice.repository.PracticeCriteriaRepository;
import com.slop.orot.domain.practice.repository.PracticeProblemRepository;
import com.slop.orot.domain.user.entity.User;
import com.slop.orot.domain.user.repository.UserRepository;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

@Service
@RequiredArgsConstructor
public class PracticeProblemService {

    private final PracticeProblemRepository practiceProblemRepository;
    private final PracticeCriteriaRepository practiceCriteriaRepository;
    private final UserRepository userRepository;

    /**
     * 연습 문제 랜덤 출제를 처리한다.
     * 분야와 난이도에 맞는 공개(PUBLISHED) 문제 중 하나를 무작위로 뽑는다.
     * excludeSolved를 보내지 않거나 true면 이 참여자가 이미 푼 문제는 제외한다.
     * 출제 의도, 계산식, 정답 값, 채점 조건은 응답에 담지 않는다.
     *
     * @param memberId 로그인한 회원 ID
     * @param practiceProblemDrawRequest 분야, 난이도, 푼 문제 제외 여부가 담긴 출제 요청
     * @return 뽑힌 문제와 평가 기준이 담긴 응답
     * @throws BusinessException 참여자가 아니거나, 조건에 맞는 문제가 없거나, 모두 풀었을 때
     *
     */
    @Transactional(readOnly = true)
    public PracticeProblemResponse draw(Long memberId, PracticeProblemDrawRequest practiceProblemDrawRequest) {

        // 1. 참여자인지 확인 (기업·관리자 계정은 tbl_user에 행이 없다)
        User user = userRepository.findByMember_MemberId(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ACCESS_DENIED));

        // 2. 푼 문제를 제외할지 정하기 (보내지 않으면 제외한다)
        boolean excludeSolved = practiceProblemDrawRequest.excludeSolved() == null
                || practiceProblemDrawRequest.excludeSolved();

        // 3. 뽑을 수 있는 문제 ID 찾기
        List<Long> candidateIds = excludeSolved
                ? practiceProblemRepository.findUnsolvedPublishedIds(
                        practiceProblemDrawRequest.fieldId(), practiceProblemDrawRequest.difficulty(), user.getUserId())
                : practiceProblemRepository.findPublishedIds(
                        practiceProblemDrawRequest.fieldId(), practiceProblemDrawRequest.difficulty());

        // 4. 뽑을 문제가 없으면, 문제가 원래 없는지 모두 풀었는지 구분해서 알려주기
        if (candidateIds.isEmpty()) {
            if (excludeSolved && !practiceProblemRepository.findPublishedIds(
                    practiceProblemDrawRequest.fieldId(), practiceProblemDrawRequest.difficulty()).isEmpty()) {
                throw new BusinessException(ErrorCode.PRACTICE_PROBLEM_EXHAUSTED);
            }
            throw new BusinessException(ErrorCode.PRACTICE_PROBLEM_NOT_FOUND);
        }

        // 5. 그중 하나를 무작위로 고르기
        Long pickedId = candidateIds.get(ThreadLocalRandom.current().nextInt(candidateIds.size()));

        return toResponse(pickedId);
    }

    /**
     * 연습 문제 상세 조회를 처리한다.
     * 공개(PUBLISHED) 문제만 조회되며, 다시 풀기에서 같은 문제를 열 때 사용한다.
     * 출제 의도, 계산식, 정답 값, 채점 조건은 응답에 담지 않는다.
     *
     * @param memberId 로그인한 회원 ID
     * @param practiceProblemId 조회할 연습 문제 ID
     * @return 문제와 평가 기준이 담긴 응답
     * @throws BusinessException 참여자가 아니거나, 문제가 없거나 공개 상태가 아닐 때
     *
     */
    @Transactional(readOnly = true)
    public PracticeProblemResponse get(Long memberId, Long practiceProblemId) {
        if (userRepository.findByMember_MemberId(memberId).isEmpty()) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }

        return toResponse(practiceProblemId);
    }

    /**
     * 연습 문제를 응답으로 바꾼다.
     * 풀이 이력처럼 이미 읽어 온 문제를 보여 줄 때 사용하며, 공개 상태는 확인하지 않는다.
     * 출제 의도, 계산식, 정답 값, 채점 조건은 응답에 담지 않는다.
     *
     * @param practiceProblem 분야를 함께 읽어 온 연습 문제
     * @return 문제와 평가 기준이 담긴 응답
     *
     */
    @Transactional(readOnly = true)
    public PracticeProblemResponse toResponse(PracticeProblem practiceProblem) {
        List<PracticeCriteriaResponse> criteria = practiceCriteriaRepository
                .findByPracticeProblemOrderByPracticeCriteriaIdAsc(practiceProblem).stream()
                .map(practiceCriteria -> new PracticeCriteriaResponse(
                        practiceCriteria.getPracticeCriteriaId(),
                        practiceCriteria.getItemType(),
                        practiceCriteria.getItem(),
                        practiceCriteria.getMaxScore()))
                .toList();

        return new PracticeProblemResponse(
                practiceProblem.getPracticeProblemId(),
                practiceProblem.getTitle(),
                practiceProblem.getSituation(),
                practiceProblem.getRequirement(),
                practiceProblem.getField().getFieldId(),
                practiceProblem.getField().getFieldName(),
                practiceProblem.getDifficulty(),
                practiceProblem.getEstimatedMinutes(),
                practiceProblem.getPassScore(),
                practiceProblem.getDifficulty().getMaxAnswerLength(),
                criteria);
    }

    private PracticeProblemResponse toResponse(Long practiceProblemId) {
        // 없는 문제와 공개 전 문제를 구분하지 않아야 공개 전 문제의 존재가 노출되지 않음.
        PracticeProblem practiceProblem = practiceProblemRepository.findPublishedById(practiceProblemId)
                .orElseThrow(() -> new BusinessException(ErrorCode.PRACTICE_PROBLEM_NOT_FOUND));

        return toResponse(practiceProblem);
    }
}
