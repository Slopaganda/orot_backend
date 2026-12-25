package com.slop.orot.domain.headhunt.service;

import com.slop.orot.domain.field.entity.Field;
import com.slop.orot.domain.field.repository.FieldRepository;
import com.slop.orot.domain.headhunt.dto.HeadhuntPageResponse;
import com.slop.orot.domain.headhunt.dto.TalentDetailResponse;
import com.slop.orot.domain.headhunt.dto.TalentListRequest;
import com.slop.orot.domain.headhunt.dto.TalentRecommendationResponse;
import com.slop.orot.domain.headhunt.dto.TalentResponse;
import com.slop.orot.domain.headhunt.dto.TalentSolutionResponse;
import com.slop.orot.domain.headhunt.dto.TalentSort;
import com.slop.orot.domain.headhunt.entity.HeadhuntOffer;
import com.slop.orot.domain.headhunt.entity.SolutionType;
import com.slop.orot.domain.headhunt.repository.HeadhuntOfferRepository;
import com.slop.orot.domain.headhunt.repository.HeadhuntSolutionRepository;
import com.slop.orot.domain.headhunt.repository.SolutionRow;
import com.slop.orot.domain.headhunt.repository.TalentRow;
import com.slop.orot.domain.headhunt.support.ContactMasker;
import com.slop.orot.domain.practice.entity.PracticeProblem;
import com.slop.orot.domain.practice.entity.PracticeScore;
import com.slop.orot.domain.practice.entity.PracticeSubmission;
import com.slop.orot.domain.practice.repository.PracticeScoreRepository;
import com.slop.orot.domain.practice.repository.PracticeSubmissionRepository;
import com.slop.orot.domain.practice.support.PracticeFeedbackFilter;
import com.slop.orot.domain.problem.entity.Problem;
import com.slop.orot.domain.submission.entity.Submission;
import com.slop.orot.domain.submission.repository.SubmissionRepository;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class TalentService {

    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final int RECOMMENDATION_SIZE = 3;

    private final HeadhuntAccessChecker accessChecker;
    private final HeadhuntSolutionRepository solutionRepository;
    private final HeadhuntOfferRepository offerRepository;
    private final FieldRepository fieldRepository;
    private final PracticeSubmissionRepository practiceSubmissionRepository;
    private final PracticeScoreRepository practiceScoreRepository;
    private final SubmissionRepository submissionRepository;
    private final ContactMasker contactMasker;

    /**
     * [HEAD-002] 제안 받기를 켠 인재를 한 페이지 조회한다.
     * 분야를 고르면 그 분야의 풀이가 있는 인재만 나오고, 통과 수와 평균도 그 분야의 풀이로만 센다.
     *
     * @param memberId 로그인한 회원 ID
     * @param request 분야, 닉네임, 정렬, 페이지 번호와 크기, 비어 있으면 전체 분야 최근 통과순 0쪽 10개
     * @return 인재 목록과 페이지 정보
     * @throws BusinessException 승인된 기업이 아니거나 없는 분야일 때
     */
    // 목록과 전체 수를 따로 읽으므로 같은 시점의 값을 읽는다.
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public HeadhuntPageResponse<TalentResponse> getTalents(Long memberId, TalentListRequest request) {
        Long companyId = accessChecker.findApprovedCompany(memberId).getCompanyId();
        if (request.fieldId() != null) {
            findField(request.fieldId());
        }
        TalentSort sort = request.sort() == null ? TalentSort.RECENT : request.sort();
        int page = request.page() == null ? 0 : request.page();
        int size = request.size() == null ? DEFAULT_PAGE_SIZE : request.size();

        List<Long> userIds = null;
        if (request.nickname() != null && !request.nickname().isBlank()) {
            userIds = findUserIdsByNickname(request.nickname().strip());
            if (userIds.isEmpty()) {
                return HeadhuntPageResponse.of(List.of(), page, size, 0);
            }
        }

        List<TalentRow> talents = solutionRepository.findTalents(companyId, userIds, request.fieldId(), sort,
                HeadhuntOffer.expireBefore(LocalDateTime.now()), (long) page * size, size);

        return HeadhuntPageResponse.of(
                talents.stream().map(row -> TalentResponse.of(row, contactMasker.mask(row.nickname()))).toList(),
                page, size, solutionRepository.countTalents(userIds, request.fieldId()));
    }

    /**
     * [HEAD-008] 한 분야의 인재를 최대 3명 추천한다. 우리 기업이 제안을 보낸 적 있는 인재는 뺀다.
     *
     * @param memberId 로그인한 회원 ID
     * @param fieldId 추천받을 분야, null이면 우리 기업이 가장 많이 낸 분야
     * @return 추천한 분야와 인재, 낸 문제가 없어 분야를 정하지 못하면 빈 추천
     * @throws BusinessException 승인된 기업이 아니거나 없는 분야일 때
     */
    @Transactional(readOnly = true)
    public TalentRecommendationResponse getRecommendations(Long memberId, Long fieldId) {
        Long companyId = accessChecker.findApprovedCompany(memberId).getCompanyId();

        Long recommendFieldId = fieldId != null
                ? fieldId
                : solutionRepository.findMostPostedFieldId(companyId).orElse(null);
        if (recommendFieldId == null) {
            return new TalentRecommendationResponse(null, null, List.of());
        }

        Field field = findField(recommendFieldId);
        List<TalentRow> talents = solutionRepository.findRecommended(companyId, field.getFieldId(),
                HeadhuntOffer.expireBefore(LocalDateTime.now()), RECOMMENDATION_SIZE);

        return new TalentRecommendationResponse(field.getFieldId(), field.getFieldName(), talents.stream()
                .map(row -> new TalentRecommendationResponse.Item(row.userId(), contactMasker.mask(row.nickname()),
                        row.practiceCount(), row.averageScore(), row.submissionCount()))
                .toList());
    }

    /**
     * [HEAD-003] 인재 한 명의 통과한 풀이와 우리 기업이 보낸 제안을 조회한다.
     *
     * @param memberId 로그인한 회원 ID
     * @param userId 인재 ID
     * @return 통과 기록, 풀이 목록, 보낸 제안
     * @throws BusinessException 승인된 기업이 아니거나, 제안 받기를 껐거나 보여 줄 풀이가 없는 인재일 때(TALENT_NOT_FOUND)
     */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public TalentDetailResponse getTalent(Long memberId, Long userId) {
        Long companyId = accessChecker.findApprovedCompany(memberId).getCompanyId();
        LocalDateTime now = LocalDateTime.now();

        TalentRow talent = solutionRepository.findTalent(companyId, userId, HeadhuntOffer.expireBefore(now))
                .orElseThrow(() -> new BusinessException(ErrorCode.TALENT_NOT_FOUND));
        List<SolutionRow> solutions = solutionRepository.findVisible(userId);

        return new TalentDetailResponse(
                talent.userId(),
                contactMasker.mask(talent.nickname()),
                talent.fieldNames(),
                talent.practiceCount(),
                talent.averageScore(),
                talent.submissionCount(),
                talent.lastPassedAt(),
                solutions.stream()
                        .filter(row -> row.solutionType() == SolutionType.PRACTICE)
                        .map(TalentDetailResponse.Practice::from)
                        .toList(),
                solutions.stream()
                        .filter(row -> row.solutionType() == SolutionType.SUBMISSION)
                        .map(TalentDetailResponse.Submission::from)
                        .toList(),
                offerRepository.findAllSentTo(companyId, userId).stream()
                        .map(offer -> TalentDetailResponse.Offer.of(offer, now))
                        .toList());
    }

    /**
     * [HEAD-003] 인재의 풀이 한 건을 조회한다. 답안과 채점 결과에 적힌 이메일, 전화번호, 메신저와 SNS 주소는 가린다.
     *
     * @param memberId 로그인한 회원 ID
     * @param userId 인재 ID
     * @param solutionType 풀이 종류
     * @param solutionId 풀이 ID
     * @return 문제, 답안, 채점 결과(연습 풀이만)
     * @throws BusinessException 승인된 기업이 아니거나, 볼 수 없는 인재이거나, 숨겼거나 마감 전인 풀이일 때(404)
     */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public TalentSolutionResponse getSolution(Long memberId, Long userId, SolutionType solutionType, Long solutionId) {
        accessChecker.findApprovedCompany(memberId);

        List<SolutionRow> solutions = solutionRepository.findVisible(userId);
        if (solutions.isEmpty()) {
            throw new BusinessException(ErrorCode.TALENT_NOT_FOUND);
        }

        // 주소의 번호를 바꿔도 이 인재의 보이는 풀이가 아니면 열리지 않는다
        SolutionRow solution = solutions.stream()
                .filter(row -> row.solutionType() == solutionType && row.solutionId().equals(solutionId))
                .findFirst()
                .orElseThrow(() -> new BusinessException(notFoundCodeOf(solutionType)));

        return switch (solutionType) {
            case PRACTICE -> toPracticeResponse(solution);
            case SUBMISSION -> toSubmissionResponse(solution);
        };
    }

    private TalentSolutionResponse toPracticeResponse(SolutionRow solution) {
        PracticeSubmission submission = practiceSubmissionRepository.findWithProblemById(solution.solutionId())
                .orElseThrow(() -> new BusinessException(ErrorCode.PRACTICE_SUBMISSION_NOT_FOUND));
        PracticeProblem problem = submission.getPracticeProblem();

        // 총평과 이유에는 답안의 문장이 그대로 들어 있을 수 있어 함께 가린다. 글은 구직자가 보는 결과와 똑같이 거른다
        List<PracticeScore> scores = practiceScoreRepository.findWithCriteriaBySubmission(submission);
        List<TalentSolutionResponse.Item> items = scores.stream()
                .map(score -> new TalentSolutionResponse.Item(
                        score.getPracticeCriteria().getItem(),
                        score.getPracticeCriteria().getMaxScore(),
                        score.getScore(),
                        score.getVerdict(),
                        contactMasker.mask(PracticeFeedbackFilter.filterReason(score))))
                .toList();

        return toResponse(solution, problem.getSituation(), problem.getRequirement(), submission.getContent(),
                new TalentSolutionResponse.Evaluation(submission.getTotalScore(), problem.getPassScore(),
                        contactMasker.mask(PracticeFeedbackFilter.filterSummary(submission.getSummary(), scores)), items));
    }

    // 실무 풀이의 평가 결과는 문제를 낸 기업의 것이라 넣지 않는다.
    private TalentSolutionResponse toSubmissionResponse(SolutionRow solution) {
        Submission submission = submissionRepository.findById(solution.solutionId())
                .orElseThrow(() -> new BusinessException(ErrorCode.SUBMISSION_NOT_FOUND));
        Problem problem = submission.getProblem();

        return toResponse(solution, problem.getSituation(), problem.getRequirement(), submission.getContent(), null);
    }

    private TalentSolutionResponse toResponse(SolutionRow solution, String situation, String requirement,
                                              String content, TalentSolutionResponse.Evaluation evaluation) {
        return new TalentSolutionResponse(
                solution.solutionType(),
                solution.solutionId(),
                solution.title(),
                solution.fieldNames(),
                solution.difficulty(),
                solution.companyName(),
                situation,
                requirement,
                contactMasker.mask(content),
                solution.submittedAt(),
                evaluation);
    }

    // 기업에 보이는 닉네임에서만 찾는다. 원래 닉네임에서 찾으면 가린 전화번호를 한 자리씩 맞혀 볼 수 있다
    private List<Long> findUserIdsByNickname(String keyword) {
        String lowerKeyword = keyword.toLowerCase(Locale.ROOT);
        return solutionRepository.findOpenNicknames().entrySet().stream()
                .filter(entry -> contactMasker.mask(entry.getValue()).toLowerCase(Locale.ROOT).contains(lowerKeyword))
                .map(Map.Entry::getKey)
                .toList();
    }

    private Field findField(Long fieldId) {
        return fieldRepository.findById(fieldId)
                .orElseThrow(() -> new BusinessException(ErrorCode.FIELD_NOT_FOUND));
    }

    private ErrorCode notFoundCodeOf(SolutionType solutionType) {
        return switch (solutionType) {
            case PRACTICE -> ErrorCode.PRACTICE_SUBMISSION_NOT_FOUND;
            case SUBMISSION -> ErrorCode.SUBMISSION_NOT_FOUND;
        };
    }
}
