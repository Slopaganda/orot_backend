package com.slop.orot.domain.answerreview.service;

import com.slop.orot.domain.answerreview.dto.ContactResponse;
import com.slop.orot.domain.answerreview.entity.ContactRequest;
import com.slop.orot.domain.answerreview.repository.ContactRequestRepository;
import com.slop.orot.domain.company.entity.Company;
import com.slop.orot.domain.company.entity.CompanyStatus;
import com.slop.orot.domain.member.entity.Member;
import com.slop.orot.domain.member.entity.MemberStatus;
import com.slop.orot.domain.submission.entity.Submission;
import com.slop.orot.domain.submission.repository.SubmissionRepository;
import com.slop.orot.domain.user.entity.User;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * [MATCH-003] 기업이 통과 답안의 참여자에게 연락처(이메일)를 요청한다.
 * 참여자가 이메일 제공에 동의했고 활성 회원이면 그때의 이메일을 저장해 PROVIDED, 아니면 DENIED로 기록한다.
 * 동의 여부는 요청하기 전에는 드러내지 않는다. 참여자 알림(NOTI-001)은 알림 기능이 생기면 저장 직후에 붙인다.
 * */
@Service
@RequiredArgsConstructor
public class ContactRequestService {

    private final AnswerReviewAccessChecker accessChecker;
    private final SubmissionRepository submissionRepository;
    private final ContactRequestRepository contactRequestRepository;

    /**
     * 연락처를 요청한다. 같은 기업이 같은 답안에 다시 요청하면 새로 만들지 않는다(멱등).
     * 이미 받았거나 재요청까지 거절됐으면 기존 결과를 그대로 돌려주고, 거절된 첫 요청은 7일 뒤 한 번만 다시 요청할 수 있다.
     * 풀이 행을 잠그고 처리하므로 같은 답안에 동시에 요청이 와도 행은 하나만 생긴다.
     *
     * @param memberId     로그인한 회원 ID
     * @param problemId    문제 ID
     * @param submissionId 풀이 ID
     * @return 요청 결과. 이메일은 PROVIDED일 때만 담는다.
     * @throws BusinessException 승인되지 않은 기업일 때(CONTACT_COMPANY_NOT_APPROVED),
     *                           내 기업의 마감 문제가 아니거나, AI 평가 중이거나, 이 문제의 통과 답안이 아닐 때(404),
     *                           거절된 뒤 7일이 지나지 않았을 때(CONTACT_REQUEST_TOO_EARLY)
     * */
    @Transactional
    public ContactResponse request(Long memberId, Long problemId, Long submissionId) {
        Company company = accessChecker.findCompany(memberId);
        // 승인(APPROVED)된 기업만 연락처를 요청할 수 있다. 문제를 게시한 뒤 승인 상태가 바뀌었을 수 있어 요청 때 다시 확인한다.
        if (company.getProcessStatus() != CompanyStatus.APPROVED) {
            throw new BusinessException(ErrorCode.CONTACT_COMPANY_NOT_APPROVED);
        }
        accessChecker.checkReviewable(company, problemId);
        Submission submission = submissionRepository.findPassedByIdAndProblemIdForUpdate(submissionId, problemId)
                .orElseThrow(() -> new BusinessException(ErrorCode.SUBMISSION_NOT_FOUND));
        LocalDateTime now = LocalDateTime.now();

        Optional<ContactRequest> existing = contactRequestRepository
                .findByCompanyCompanyIdAndSubmissionSubmissionId(company.getCompanyId(), submissionId);
        if (existing.isEmpty()) {
            ContactRequest created = contactRequestRepository.save(ContactRequest.builder()
                    .company(company)
                    .submission(submission)
                    .providedEmail(emailToProvide(submission))
                    .now(now)
                    .build());
            return ContactResponse.from(created);
        }

        ContactRequest request = existing.get();
        if (request.isFinished()) {
            return ContactResponse.from(request);
        }
        if (!request.canRequestAgain(now)) {
            throw new BusinessException(ErrorCode.CONTACT_REQUEST_TOO_EARLY);
        }
        // 재요청에서는 동의 여부를 다시 확인한다. 그사이 참여자가 동의했으면 이번에는 이메일을 받는다.
        request.requestAgain(emailToProvide(submission), now);
        return ContactResponse.from(request);
    }

    // 이메일 제공에 동의한 활성 회원이면 지금의 이메일, 아니면 null(DENIED). 탈퇴·정지 회원의 이메일은 내주지 않는다.
    private static String emailToProvide(Submission submission) {
        User user = submission.getUser();
        Member member = user.getMember();
        return user.isAgreed() && member.getStatus() == MemberStatus.ACTIVE ? member.getEmail() : null;
    }
}
