package com.slop.orot.domain.practice.service;

import com.slop.orot.domain.member.entity.Member;
import com.slop.orot.domain.member.entity.Role;
import com.slop.orot.domain.member.repository.MemberRepository;
import com.slop.orot.domain.practice.dto.PracticeProblemGenerateRequest;
import com.slop.orot.domain.practice.dto.PracticeProblemGenerateResponse;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 관리자만 쓰는 연습 문제 기능의 입구.
 * 요청한 회원이 관리자인지 확인한 뒤 일을 맡긴다.
 * 문제 생성은 LLM 응답을 몇 분씩 기다리므로 여기에 트랜잭션을 걸지 않는다.
 * */
@Service
@RequiredArgsConstructor
public class AdminPracticeProblemService {

    private final MemberRepository memberRepository;
    private final PracticeProblemGenerationService practiceProblemGenerationService;

    /**
     * 관리자가 요청했을 때만 연습 문제 하나를 만들어 저장한다.
     *
     * @param memberId 로그인한 회원 ID
     * @param request 분야, 난이도, 주제(선택)
     * @return 저장된 문제 ID와 상태
     * @throws BusinessException ACCESS_DENIED: 관리자가 아닐 때. 그 밖의 실패는 PracticeProblemGenerationService와 같다
     * */
    public PracticeProblemGenerateResponse generate(Long memberId, PracticeProblemGenerateRequest request) {
        // 관리자인지 확인 (참여자·기업 계정은 문제를 만들 수 없다)
        Member member = memberRepository.findById(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ACCESS_DENIED));
        if (member.getRole() != Role.ADMIN) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }

        return practiceProblemGenerationService.generate(request);
    }
}
