package com.slop.orot.domain.submission.service;

import com.slop.orot.domain.evaluation.entity.Evaluation;
import com.slop.orot.domain.evaluation.repository.EvaluationRepository;
import com.slop.orot.domain.problem.entity.Problem;
import com.slop.orot.domain.problem.entity.ProblemStatus;
import com.slop.orot.domain.problem.repository.ProblemFieldRepository;
import com.slop.orot.domain.problem.repository.ProblemRepository;
import com.slop.orot.domain.submission.dto.PrivacyCheckRequest;
import com.slop.orot.domain.submission.dto.MySubmissionDetailResponse;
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
import org.springframework.util.StringUtils;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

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

    /**
     * [API-SUB-01] 풀이 시작(참여하기)
     * 모집 중(OPEN)이고 마감 전인 문제만 참여할 수 있다. 문제당 풀이는 1개.
     * 마감 시각 = min(참여 시각 + 제한시간, 문제 마감일). 제한시간이 없으면 문제 마감일.
     * 공개 문제(제한시간 없음)를 취소했던 경우만 새 풀이로 다시 도전하게 한다(SUB-005).
     *
     * @param memberId 로그인한 회원 ID
     * @param request  참여할 문제 ID
     * @return 풀이 ID, 상태(DRAFT), 마감 시각
     * @throws BusinessException 참여자가 아니거나, 문제가 없거나 모집 중이 아니거나, 이미 참여했을 때
     */
    @Transactional
    public SubmissionCreateResponse start(Long memberId, SubmissionCreateRequest request) {
        // 같은 사용자의 참여 요청이 동시에 와도 아래 검사를 하나씩 하도록 사용자 행을 잠근다.
        User user = userRepository.findByMemberIdForUpdate(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ACCESS_DENIED));
        Problem problem = problemRepository.findById(request.problemId())
                .orElseThrow(() -> new BusinessException(ErrorCode.PROBLEM_NOT_FOUND));

        LocalDateTime now = LocalDateTime.now();
        if (problem.getStatus() != ProblemStatus.OPEN || !now.isBefore(problem.getDeadlineAt())) {
            throw new BusinessException(ErrorCode.PROBLEM_NOT_OPEN);
        }

        // 취소하지 않은 풀이가 있으면 이미 참여한 것이다.
        if (submissionRepository.findActiveByProblemIdAndUserIdForUpdate(problem.getProblemId(), user.getUserId())
                .isPresent()) {
            throw new BusinessException(ErrorCode.SUBMISSION_ALREADY_EXISTS);
        }
        // 잠금을 기다리는 동안 마감이 지났을 수 있으므로, 잠금을 얻은 시각으로 다시 확인하고 마감 시각을 계산한다.
        now = LocalDateTime.now();
        if (!now.isBefore(problem.getDeadlineAt())) {
            throw new BusinessException(ErrorCode.PROBLEM_NOT_OPEN);
        }
        LocalDateTime deadlineAt = calculateDeadline(problem, now);
        // 취소 후 다시 도전은 공개 문제만 된다. 취소한 행은 그대로 두고 새 행을 만든다.
        boolean publicProblem = problem.getTimeLimitMinutes() == null;
        if (!publicProblem && submissionRepository.existsByProblemProblemIdAndUserUserIdAndStatus(
                problem.getProblemId(), user.getUserId(), SubmissionStatus.CANCELED)) {
            throw new BusinessException(ErrorCode.SUBMISSION_ALREADY_EXISTS);
        }

        Submission submission = Submission.builder()
                .problem(problem)
                .user(user)
                .deadlineAt(deadlineAt)
                .build();
        try {
            // 참여하기를 동시에 두 번 누르면 위 중복 확인을 둘 다 통과하고 부분 유니크 인덱스(취소 제외)에 걸린다.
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
     * @throws BusinessException 참여자가 아니거나, 본인 풀이가 없거나, 취소한 풀이일 때
     */
    // 풀이·평가·첨부를 따로 SELECT하므로, 조회 중에 재참여가 커밋돼도 한 응답 안의 값이 섞이지 않게 같은 스냅샷에서 읽는다.
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public SubmissionResponse get(Long memberId, Long submissionId) {
        User user = findUser(memberId);
        Submission submission = submissionRepository.findBySubmissionIdAndUserUserId(submissionId, user.getUserId())
                .orElseThrow(() -> new BusinessException(ErrorCode.SUBMISSION_NOT_FOUND));
        // 취소한 풀이는 주소로 들어와도 열지 않는다. 비공개 문제는 취소 뒤 다시 참여할 수 없어서, 열어 주면 문제 본문이 새 나간다.
        if (submission.getStatus() == SubmissionStatus.CANCELED) {
            throw new BusinessException(ErrorCode.SUBMISSION_CANCELED);
        }

        // 문제 카드에 쓸 분야 이름. 기업명은 같은 트랜잭션 안에서 지연 로딩으로 읽는다.
        List<String> fieldNames = problemFieldRepository.findAllWithField(submission.getProblem()).stream()
                .map(problemField -> problemField.getField().getFieldName())
                .toList();
        Evaluation evaluation = evaluationRepository.findBySubmissionSubmissionId(submissionId).orElse(null);
        List<SubmissionFile> files = submissionFileRepository.findBySubmissionSubmissionId(submissionId);
        return SubmissionResponse.from(submission, fieldNames, evaluation, files, LocalDateTime.now());
    }

    /**
     * [API-SUB-11] 마이페이지 풀이 상세. 공개·비공개를 isPublic으로 구분하고, 비공개면 문제 내용과 답안을 주지 않는다.
     *
     * @param memberId     로그인한 회원 ID
     * @param submissionId 조회할 풀이 ID
     * @return 문제 정보, 공개 여부, (공개일 때) 문제 내용과 제출 답안, 참여자용 AI 피드백
     * @throws BusinessException 참여자가 아니거나, 본인 풀이가 없을 때
     */
    // 풀이와 평가를 따로 SELECT하므로, 그 사이 평가가 끝나도 한 응답 안의 값이 섞이지 않게 같은 스냅샷에서 읽는다.
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public MySubmissionDetailResponse getMyDetail(Long memberId, Long submissionId) {
        User user = findUser(memberId);
        Submission submission = submissionRepository.findBySubmissionIdAndUserUserId(submissionId, user.getUserId())
                .orElseThrow(() -> new BusinessException(ErrorCode.SUBMISSION_NOT_FOUND));
        return MySubmissionDetailResponse.from(submission, findFieldNames(submission.getProblem()),
                evaluationRepository.findBySubmissionSubmissionId(submissionId).orElse(null));
    }

    private List<String> findFieldNames(Problem problem) {
        return problemFieldRepository.findAllWithField(problem).stream()
                .map(problemField -> problemField.getField().getFieldName())
                .toList();
    }

    /**
     * [API-SUB-06] 내 제출 목록
     * 회원 ID는 토큰에서만 꺼낸다. 실무 풀이만 돌려주고, 연습 풀이는 /api/practice/submissions에서 조회한다.
     * 페이지 번호는 0부터 시작하고, 보내지 않으면 첫 페이지를 20개씩 최신순으로 돌려준다.
     *
     * @param memberId 로그인한 회원 ID
     * @param request  문제 ID, 상태(여러 개 가능, 비우면 전체), 페이지 번호·크기
     * @return 풀이 요약 목록과 페이지 정보
     * @throws BusinessException 참여자가 아닐 때
     */
    @Transactional(readOnly = true)
    public SubmissionListResponse getList(Long memberId, SubmissionListRequest request) {
        User user = findUser(memberId);
        int page = request.page() == null ? 0 : request.page();
        int size = request.size() == null ? DEFAULT_PAGE_SIZE : request.size();

        Collection<SubmissionStatus> statuses = request.status() == null || request.status().isEmpty()
                ? EnumSet.allOf(SubmissionStatus.class)
                : request.status();

        Page<Submission> submissions = submissionRepository.findMine(
                user.getUserId(), request.problemId(), statuses, toLikePattern(request.keyword()),
                StringUtils.hasText(request.field()) ? request.field().trim() : "",
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt")));

        // 목록에 나온 문제들의 분야를 한 번에 읽는다(N+1 방지).
        List<Problem> problems = submissions.getContent().stream()
                .map(Submission::getProblem)
                .distinct()
                .toList();
        Map<Long, List<String>> fieldNamesByProblem = problems.isEmpty() ? Map.of()
                : problemFieldRepository.findAllWithFieldByProblems(problems).stream()
                .collect(Collectors.groupingBy(
                        problemField -> problemField.getProblem().getProblemId(),
                        Collectors.mapping(problemField -> problemField.getField().getFieldName(),
                                Collectors.toList())));

        // 평가 완료 시각은 평가가 끝난 풀이만 한 번에 읽는다. 평가 오류로 남은 풀이(EVALUATING)의 시각은 내려주지 않는다.
        List<Long> evaluatedIds = submissions.getContent().stream()
                .filter(s -> s.getStatus() == SubmissionStatus.PASSED || s.getStatus() == SubmissionStatus.FAILED)
                .map(Submission::getSubmissionId)
                .toList();
        Map<Long, LocalDateTime> evaluatedAtBySubmission = new HashMap<>();
        if (!evaluatedIds.isEmpty()) {
            evaluationRepository.findBySubmissionSubmissionIdIn(evaluatedIds).forEach(evaluation ->
                    evaluatedAtBySubmission.put(evaluation.getSubmission().getSubmissionId(), evaluation.getEvaluatedAt()));
        }

        LocalDateTime now = LocalDateTime.now();
        List<SubmissionSummaryResponse> items = submissions.getContent().stream()
                .map(s -> SubmissionSummaryResponse.from(s,
                        fieldNamesByProblem.getOrDefault(s.getProblem().getProblemId(), List.of()),
                        evaluatedAtBySubmission.get(s.getSubmissionId()), now))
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

        if (submission.isExpired(LocalDateTime.now())) {
            throw new BusinessException(ErrorCode.SUBMISSION_DEADLINE_PASSED);
        }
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
        if (submission.isExpired(now)) {
            throw new BusinessException(ErrorCode.SUBMISSION_DEADLINE_PASSED);
        }
        if (submission.getStatus() != SubmissionStatus.DRAFT) {
            throw new BusinessException(ErrorCode.SUBMISSION_NOT_EDITABLE);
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

    // 검색어를 소문자 LIKE 패턴으로 바꾼다. 검색어가 없으면 모든 값에 맞는 "%"를 돌려준다.
    private String toLikePattern(String keyword) {
        if (!StringUtils.hasText(keyword)) {
            return "%";
        }
        String escaped = keyword.trim().toLowerCase(Locale.ROOT)
                .replace("!", "!!")
                .replace("%", "!%")
                .replace("_", "!_");
        return "%" + escaped + "%";
    }
}
