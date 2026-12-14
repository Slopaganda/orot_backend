package com.slop.orot.domain.submission.service;

import com.slop.orot.domain.evaluation.entity.Evaluation;
import com.slop.orot.domain.evaluation.repository.EvaluationRepository;
import com.slop.orot.domain.problem.entity.Problem;
import com.slop.orot.domain.problem.entity.ProblemStatus;
import com.slop.orot.domain.problem.repository.ProblemFieldRepository;
import com.slop.orot.domain.problem.repository.ProblemRepository;
import com.slop.orot.domain.submission.dto.PrivacyCheckRequest;
import com.slop.orot.domain.submission.dto.PrivacyCheckResponse;
import com.slop.orot.domain.submission.dto.SubmissionCreateRequest;
import com.slop.orot.domain.submission.dto.SubmissionCreateResponse;
import com.slop.orot.domain.submission.dto.SubmissionListRequest;
import com.slop.orot.domain.submission.dto.SubmissionListResponse;
import com.slop.orot.domain.submission.dto.SubmissionResponse;
import com.slop.orot.domain.submission.dto.SubmissionSaveRequest;
import com.slop.orot.domain.submission.dto.SubmissionSaveResponse;
import com.slop.orot.domain.submission.dto.SubmissionSubmitRequest;
import com.slop.orot.domain.submission.dto.SubmissionSubmitResponse;
import com.slop.orot.domain.submission.dto.SubmissionSummaryResponse;
import com.slop.orot.domain.submission.entity.Submission;
import com.slop.orot.domain.submission.entity.SubmissionFile;
import com.slop.orot.domain.submission.entity.SubmissionStatus;
import com.slop.orot.domain.submission.repository.SubmissionFileRepository;
import com.slop.orot.domain.submission.repository.SubmissionRepository;
import com.slop.orot.domain.submission.support.PrivacyChecker;
import com.slop.orot.domain.user.entity.User;
import com.slop.orot.domain.user.repository.UserRepository;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class SubmissionService {

    private static final int DEFAULT_PAGE_SIZE = 20;

    // 익명 번호: 헷갈리는 0/O, 1/I를 뺀 32글자 중 8자리. 경우의 수가 1조 개 이상이라 충돌은 거의 없다.
    private static final String ANONYMOUS_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int ANONYMOUS_LENGTH = 8;
    private static final int ANONYMOUS_MAX_TRY = 5;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final SubmissionRepository submissionRepository;
    private final SubmissionFileRepository submissionFileRepository;
    private final ProblemRepository problemRepository;
    private final ProblemFieldRepository problemFieldRepository;
    private final UserRepository userRepository;
    private final EvaluationRepository evaluationRepository;
    private final PrivacyChecker privacyChecker;
    private final SubmissionAttachmentService submissionAttachmentService;

    /**
     * [API-SUB-01] 풀이 시작(참여하기)
     * 모집 중(OPEN)이고 마감 전인 문제만 참여할 수 있다. 문제당 풀이는 1개.
     * 마감 시각 = min(참여 시각 + 제한시간, 문제 마감일). 제한시간이 없으면 문제 마감일.
     * 공개 문제(제한시간 없음)를 취소했던 경우만 같은 행을 초기화해 다시 도전하게 한다(SUB-005).
     *
     * @param memberId 로그인한 회원 ID
     * @param request  참여할 문제 ID
     * @return 풀이 ID, 상태(DRAFT), 마감 시각
     * @throws BusinessException 참여자가 아니거나, 문제가 없거나 모집 중이 아니거나, 이미 참여했을 때
     */
    @Transactional
    public SubmissionCreateResponse start(Long memberId, SubmissionCreateRequest request) {
        User user = findUser(memberId);
        Problem problem = problemRepository.findById(request.problemId())
                .orElseThrow(() -> new BusinessException(ErrorCode.PROBLEM_NOT_FOUND));

        LocalDateTime now = LocalDateTime.now();
        if (problem.getStatus() != ProblemStatus.OPEN || !now.isBefore(problem.getDeadlineAt())) {
            throw new BusinessException(ErrorCode.PROBLEM_NOT_OPEN);
        }
        LocalDateTime deadlineAt = calculateDeadline(problem, now);

        // 잠근 뒤에 상태를 확인해야, 동시에 들어온 재참여 요청이 둘 다 CANCELED를 보고 restart하지 않는다.
        Optional<Submission> existing =
                submissionRepository.findByProblemIdAndUserIdForUpdate(problem.getProblemId(), user.getUserId());
        if (existing.isPresent()) {
            Submission submission = existing.get();
            boolean publicProblem = problem.getTimeLimitMinutes() == null;
            if (submission.getStatus() == SubmissionStatus.CANCELED && publicProblem) {
                // 잠금을 기다리는 동안 마감이 지났을 수 있으므로, 잠금을 얻은 시점에 다시 확인한다.
                if (!LocalDateTime.now().isBefore(problem.getDeadlineAt())) {
                    throw new BusinessException(ErrorCode.PROBLEM_NOT_OPEN);
                }
                submissionAttachmentService.deleteAll(submission.getSubmissionId());
                submission.restart(deadlineAt);
                return SubmissionCreateResponse.from(submission);
            }
            throw new BusinessException(ErrorCode.SUBMISSION_ALREADY_EXISTS);
        }

        Submission submission = Submission.builder()
                .problem(problem)
                .user(user)
                .deadlineAt(deadlineAt)
                .build();
        try {
            // 참여하기를 동시에 두 번 누르면 위 중복 확인을 둘 다 통과하고 UNIQUE(problem_id, user_id)에 걸린다.
            // 바로 flush해서 그 충돌을 여기서 409로 바꾼다. (안 하면 커밋 때 터져서 500)
            submissionRepository.saveAndFlush(submission);
        } catch (DataIntegrityViolationException e) {
            throw new BusinessException(ErrorCode.SUBMISSION_ALREADY_EXISTS);
        }
        return SubmissionCreateResponse.from(submission);
    }

    /**
     * [API-SUB-02] 임시 저장
     * 마감 전·DRAFT 상태에서만 가능하다. 상태는 클라이언트가 보내지 않고 서버가 DRAFT를 유지한다.
     *
     * @param memberId     로그인한 회원 ID
     * @param submissionId 저장할 풀이 ID
     * @param request      본문과 AI 사용 내역
     * @return 풀이 ID, 상태(DRAFT), 저장 시각
     * @throws BusinessException 본인 풀이가 없거나, DRAFT가 아니거나, 마감이 지났을 때
     */
    @Transactional
    public SubmissionSaveResponse saveDraft(Long memberId, Long submissionId, SubmissionSaveRequest request) {
        Submission submission = findOwnForUpdate(memberId, submissionId);
        validateWritable(submission, LocalDateTime.now());

        submission.saveDraft(request.content(), request.aiUsage());
        return new SubmissionSaveResponse(
                submission.getSubmissionId(), submission.getStatus(), submission.getUpdatedAt());
    }

    /**
     * [API-SUB-03] 풀이 제출
     * 순서: 중복 제출(409) → 상태·마감(409) → 개인정보 재검사(422) → 익명 번호 생성 → SUBMITTED
     * 클라이언트가 검토 API를 건너뛸 수 있으므로 서버에서 다시 검사한다.
     * 이메일 제공 동의는 가입 때 받은 값(User.isAgreed)을 쓰므로 여기서 받지 않는다.
     *
     * @param memberId     로그인한 회원 ID
     * @param submissionId 제출할 풀이 ID
     * @param request      본문과 AI 사용 내역
     * @return 풀이 ID, 상태(SUBMITTED), 익명 번호, 제출 시각
     * @throws BusinessException 이미 제출했거나, 마감이 지났거나, 문제가 모집 중이 아니거나, 개인정보가 있을 때
     */
    @Transactional
    public SubmissionSubmitResponse submit(Long memberId, Long submissionId, SubmissionSubmitRequest request) {
        Submission submission = findOwnForUpdate(memberId, submissionId);
        LocalDateTime now = LocalDateTime.now();

        if (submission.getStatus() == SubmissionStatus.SUBMITTED) {
            throw new BusinessException(ErrorCode.SUBMISSION_ALREADY_SUBMITTED);
        }
        validateWritable(submission, now);
        // 참여 후 기업이 문제를 취소(PROB-008)했을 수 있다.
        if (submission.getProblem().getStatus() != ProblemStatus.OPEN) {
            throw new BusinessException(ErrorCode.PROBLEM_NOT_OPEN);
        }
        if (!privacyChecker.check(request.content(), request.aiUsage()).safe()) {
            throw new BusinessException(ErrorCode.PRIVACY_DETECTED);
        }

        submission.submit(request.content(), request.aiUsage(), issueAnonymousNo(), now);
        return SubmissionSubmitResponse.from(submission);
    }

    /**
     * [API-SUB-04] 개인정보 검토. 저장하지 않고 검사 결과만 돌려준다.
     *
     * @param memberId 로그인한 회원 ID
     * @param request  본문과 AI 사용 내역
     * @return 안전 여부와 마스킹한 검출 목록
     * @throws BusinessException 참여자가 아닐 때
     */
    public PrivacyCheckResponse checkPrivacy(Long memberId, PrivacyCheckRequest request) {
        findUser(memberId);
        return privacyChecker.check(request.content(), request.aiUsage());
    }

    /**
     * [API-SUB-05] 풀이 상세·상태 조회 (임시 저장 불러오기 포함)
     * evaluationStatus로 평가 오류(EvaluationStatus.FAILED)와 1차 탈락(SubmissionStatus.FAILED)을 구분한다.
     *
     * @param memberId     로그인한 회원 ID
     * @param submissionId 조회할 풀이 ID
     * @return 풀이 상세, 문제 카드(평가 기준 제외), 평가 상태, 첨부 목록
     * @throws BusinessException 참여자가 아니거나, 본인 풀이가 없을 때
     */
    // 풀이·평가·첨부를 따로 SELECT하므로, 조회 중에 재참여가 커밋돼도 한 응답 안의 값이 섞이지 않게 같은 스냅샷에서 읽는다.
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public SubmissionResponse get(Long memberId, Long submissionId) {
        User user = findUser(memberId);
        Submission submission = submissionRepository.findBySubmissionIdAndUserUserId(submissionId, user.getUserId())
                .orElseThrow(() -> new BusinessException(ErrorCode.SUBMISSION_NOT_FOUND));

        // 문제 카드에 쓸 분야 이름. 기업명은 같은 트랜잭션 안에서 지연 로딩으로 읽는다.
        List<String> fieldNames = problemFieldRepository.findAllWithField(submission.getProblem()).stream()
                .map(problemField -> problemField.getField().getFieldName())
                .toList();
        Evaluation evaluation = evaluationRepository.findBySubmissionSubmissionId(submissionId).orElse(null);
        List<SubmissionFile> files = submissionFileRepository.findBySubmissionSubmissionId(submissionId);
        return SubmissionResponse.from(submission, fieldNames, evaluation, files, LocalDateTime.now());
    }

    /**
     * [API-SUB-06] 내 제출 목록
     * 회원 ID는 토큰에서만 꺼낸다. 실무 풀이만 돌려주고, 연습 풀이는 /api/practice/submissions에서 조회한다.
     * 페이지 번호는 0부터 시작하고, 보내지 않으면 첫 페이지를 20개씩 최신순으로 돌려준다.
     *
     * @param memberId 로그인한 회원 ID
     * @param request  문제 ID, 상태, 페이지 번호·크기
     * @return 풀이 요약 목록과 페이지 정보
     * @throws BusinessException 참여자가 아닐 때
     */
    @Transactional(readOnly = true)
    public SubmissionListResponse getList(Long memberId, SubmissionListRequest request) {
        User user = findUser(memberId);
        int page = request.page() == null ? 0 : request.page();
        int size = request.size() == null ? DEFAULT_PAGE_SIZE : request.size();

        Page<Submission> submissions = submissionRepository.findMine(
                user.getUserId(), request.problemId(), request.status(),
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt")));

        LocalDateTime now = LocalDateTime.now();
        List<SubmissionSummaryResponse> items = submissions.getContent().stream()
                .map(s -> SubmissionSummaryResponse.from(s, now))
                .toList();
        return new SubmissionListResponse(items, page, size,
                submissions.getTotalElements(), submissions.getTotalPages());
    }

    /**
     * [API-SUB-07] 제출 취소. 마감 전, 작성 중(DRAFT)이거나 제출한(SUBMITTED) 풀이만 취소할 수 있다.
     *
     * @param memberId     로그인한 회원 ID
     * @param submissionId 취소할 풀이 ID
     * @throws BusinessException 본인 풀이가 없거나, 취소할 수 없는 상태거나, 마감이 지났을 때
     */
    @Transactional
    public void cancel(Long memberId, Long submissionId) {
        Submission submission = findOwnForUpdate(memberId, submissionId);

        SubmissionStatus status = submission.getStatus();
        if (status != SubmissionStatus.DRAFT && status != SubmissionStatus.SUBMITTED) {
            throw new BusinessException(ErrorCode.SUBMISSION_NOT_CANCELABLE);
        }
        if (submission.isDeadlinePassed(LocalDateTime.now())) {
            throw new BusinessException(ErrorCode.SUBMISSION_DEADLINE_PASSED);
        }
        submission.cancel();
    }

    // 기업·관리자 계정은 tbl_user 행이 없어 여기서 걸러진다(연습 풀이와 같은 방식).
    private User findUser(Long memberId) {
        return userRepository.findByMember_MemberId(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ACCESS_DENIED));
    }

    // 남의 풀이는 403이 아니라 404로 응답해, 다른 사람의 풀이 ID가 있는지도 숨긴다.
    private Submission findOwnForUpdate(Long memberId, Long submissionId) {
        User user = findUser(memberId);
        return submissionRepository.findByIdAndUserIdForUpdate(submissionId, user.getUserId())
                .orElseThrow(() -> new BusinessException(ErrorCode.SUBMISSION_NOT_FOUND));
    }

    // 임시 저장·제출 공통: DRAFT이고 마감 전이어야 한다.
    private void validateWritable(Submission submission, LocalDateTime now) {
        if (submission.getStatus() != SubmissionStatus.DRAFT) {
            throw new BusinessException(ErrorCode.SUBMISSION_NOT_EDITABLE);
        }
        if (submission.isDeadlinePassed(now)) {
            throw new BusinessException(ErrorCode.SUBMISSION_DEADLINE_PASSED);
        }
    }

    private LocalDateTime calculateDeadline(Problem problem, LocalDateTime now) {
        LocalDateTime problemDeadline = problem.getDeadlineAt();
        if (problem.getTimeLimitMinutes() == null) {
            return problemDeadline;
        }
        LocalDateTime limitDeadline = now.plusMinutes(problem.getTimeLimitMinutes());
        return limitDeadline.isBefore(problemDeadline) ? limitDeadline : problemDeadline;
    }

    // [USER-002] 제출마다 새 익명 번호를 만든다. DB의 UNIQUE(anonymous_no)가 마지막 방어선이다.
    private String issueAnonymousNo() {
        for (int i = 0; i < ANONYMOUS_MAX_TRY; i++) {
            StringBuilder sb = new StringBuilder("AN-");
            for (int j = 0; j < ANONYMOUS_LENGTH; j++) {
                sb.append(ANONYMOUS_CHARS.charAt(RANDOM.nextInt(ANONYMOUS_CHARS.length())));
            }
            String anonymousNo = sb.toString();
            if (!submissionRepository.existsByAnonymousNo(anonymousNo)) {
                return anonymousNo;
            }
        }
        throw new IllegalStateException("익명 번호 생성에 실패했습니다.");
    }
}
