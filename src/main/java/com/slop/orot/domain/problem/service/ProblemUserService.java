package com.slop.orot.domain.problem.service;

import com.slop.orot.domain.problem.dto.user.ProblemListRequest;
import com.slop.orot.domain.problem.dto.user.ProblemListResponse;
import com.slop.orot.domain.problem.dto.user.ProblemSort;
import com.slop.orot.domain.problem.dto.user.ProblemSummaryResponse;
import com.slop.orot.domain.problem.dto.user.ProblemUserDetailResponse;
import com.slop.orot.domain.problem.entity.Problem;
import com.slop.orot.domain.problem.entity.ProblemStatus;
import com.slop.orot.domain.problem.repository.ProblemBookmarkRepository;
import com.slop.orot.domain.problem.repository.ProblemFieldRepository;
import com.slop.orot.domain.problem.repository.ProblemRepository;
import com.slop.orot.domain.user.entity.User;
import com.slop.orot.domain.user.repository.UserRepository;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ProblemUserService {

    private static final int DEFAULT_PAGE_SIZE = 6;

    // 참여자가 상세를 볼 수 있는 상태. 임시 저장, 숨김, 취소는 볼 수 없다.
    private static final List<ProblemStatus> VIEWABLE_STATUSES = List.of(ProblemStatus.OPEN);

    private final ProblemRepository problemRepository;
    private final ProblemFieldRepository problemFieldRepository;
    private final ProblemBookmarkRepository problemBookmarkRepository;
    private final UserRepository userRepository;

    /**
     * 모집 중(OPEN)인 문제 목록을 조회한다. 마감 시각은 따지지 않고 상태만 본다.
     * 검색어는 제목, 기업명, 태그에서 찾고, 보내지 않은 조건은 거르지 않는다.
     * 보내지 않으면 마감 임박순으로 첫 페이지를 6개씩 돌려준다. 페이지 번호는 0부터 시작한다.
     * 로그인하지 않아도 볼 수 있다. 로그인한 참여자에게는 각 문제를 담았는지(bookmarked)도 알려 준다.
     *
     * @param memberId 로그인한 회원 ID. 로그인하지 않았으면 null
     * @param request  검색어, 분야, 풀이 방식, 관심 문제만 보기, 정렬, 페이지 번호·크기
     * @return 문제 카드 목록과 페이지 정보
     * @throws BusinessException 관심 문제만 보기인데 로그인하지 않았으면 UNAUTHORIZED, 참여자가 아니면 ACCESS_DENIED
     */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ProblemListResponse getProblems(Long memberId, ProblemListRequest request) {
        // 로그인한 회원이 참여자인지 확인한다. 로그인하지 않았거나 기업이면 참여자가 없다
        User user = memberId == null ? null : userRepository.findByMember_MemberId(memberId).orElse(null);

        // 관심 문제만 보기 여부. 보내지 않았거나 null이면 false로 본다
        boolean bookmarkedOnly = Boolean.TRUE.equals(request.bookmarkedOnly());

        // 관심 문제만 보려는데 로그인하지 않았으면 401
        if (bookmarkedOnly && memberId == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }

        // 로그인했지만 참여자가 아니면 담은 문제가 있을 수 없으므로 403
        if (bookmarkedOnly && user == null) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }

        // 쿼리에 넘길 참여자 ID. 참여자가 없으면(비로그인·기업) null이고
        Long userId = user == null ? null : user.getUserId();

        int page = request.page() == null ? 0 : request.page();
        int size = request.size() == null ? DEFAULT_PAGE_SIZE : request.size();

        boolean includePublic = request.includePublic() == null || request.includePublic();
        boolean includePrivate = request.includePrivate() == null || request.includePrivate();

        // 분야를 보내지 않으면 빈 문자열로 넘겨 거르지 않는다
        String fieldName = StringUtils.hasText(request.field()) ? request.field().trim() : "";

        // 같은 값이 겹칠 때 순서가 흔들리지 않게 문제 ID를 마지막 기준으로 덧붙인다
        Sort sort = request.sort() == ProblemSort.LATEST
                ? Sort.by(Sort.Direction.DESC, "publishedAt").and(Sort.by(Sort.Direction.DESC, "problemId"))
                : Sort.by(Sort.Direction.ASC, "deadlineAt").and(Sort.by(Sort.Direction.ASC, "problemId"));

        // 모집 중(OPEN)인 문제만 조회
        Page<Problem> problems = problemRepository.search(
                ProblemStatus.OPEN,
                fieldName,
                toLikePattern(request.keyword()),
                includePublic,
                includePrivate,
                bookmarkedOnly,
                userId,
                PageRequest.of(page, size, sort));

        List<Problem> content = problems.getContent();
        List<ProblemSummaryResponse> items = new ArrayList<>();

        if (!content.isEmpty()) {
            // 분야는 한 번에 읽어 문제별로 모은다. 태그는 읽을 때 묶어서 가져온다(Problem의 @BatchSize).
            Map<Long, List<String>> fieldNamesByProblem = problemFieldRepository
                    .findAllWithFieldByProblems(content).stream()
                    .collect(Collectors.groupingBy(
                            problemField -> problemField.getProblem().getProblemId(),
                            Collectors.mapping(problemField -> problemField.getField().getFieldName(),
                                    Collectors.toList())));

            // 참여자가 담은 문제는 현재 페이지 문제들을 한 번에 조회한다. 참여자가 없으면 조회하지 않는다
            Set<Long> bookmarkedIds = user == null
                    ? Set.of()
                    : new HashSet<>(problemBookmarkRepository.findBookmarkedProblemIds(userId, content));

            for (Problem problem : content) {
                items.add(ProblemSummaryResponse.from(problem,
                        fieldNamesByProblem.getOrDefault(problem.getProblemId(), List.of()),
                        bookmarkedIds.contains(problem.getProblemId())));
            }
        }

        // 카드 목록과 페이지 번호·크기, 조건에 맞는 전체 문제 수·전체 페이지 수를 응답으로 반환
        return new ProblemListResponse(items, page, size,
                problems.getTotalElements(), problems.getTotalPages());
    }

    /**
     * 문제 한 건의 상세를 조회한다. 모집 중(OPEN)인 문제만 볼 수 있고, 마감된 문제도 볼 수 없다.
     * 비공개 문제(제한시간 있음)는 상황과 요구사항이 null이다.
     * 로그인한 참여자가 이 문제를 관심 문제로 담았는지(bookmarked)도 알려 준다.
     * 없는 문제와 볼 수 없는 상태의 문제는 구분하지 않고 같은 404 에러를 던져 준다.
     * 본문, 분야, 태그를 나눠 읽으므로 REPEATABLE_READ로 같은 시점의 데이터를 본다.
     *
     * @param memberId  로그인한 회원 ID
     * @param problemId 조회할 문제 ID
     * @return 문제 본문, 분야, 태그, 일정, 출제 기업 정보, 담음 여부
     * @throws BusinessException 문제가 없거나 모집 중(OPEN)이 아니면 PROBLEM_NOT_FOUND
     */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ProblemUserDetailResponse getProblem(Long memberId, Long problemId) {
        // 볼 수 있는 상태의 문제를 기업과 함께 읽는다. 없으면 404
        Problem problem = problemRepository.findViewableById(problemId, VIEWABLE_STATUSES)
                .orElseThrow(() -> new BusinessException(ErrorCode.PROBLEM_NOT_FOUND));

        // 분야는 별도 엔티티라 따로 읽어 이름만 모은다
        List<String> fieldNames = problemFieldRepository.findAllWithField(problem).stream()
                .map(pf -> pf.getField().getFieldName())
                .toList();

        // 로그인한 참여자가 이 문제를 담았는지 확인한다. 참여자 정보가 없으면 담지 않은 것으로 본다
        boolean bookmarked = userRepository.findByMember_MemberId(memberId)
                .map(user -> problemBookmarkRepository.existsByUserUserIdAndProblemProblemId(user.getUserId(), problemId))
                .orElse(false);

        // 문제 본문과 분야, 태그, 기업 정보, 담음 여부를 응답으로 반환
        return ProblemUserDetailResponse.from(problem, fieldNames, bookmarked);
    }

    // 검색어를 소문자 LIKE 패턴으로 바꾼다.
    // 검색어가 없으면 모든 값에 맞는 "%"를 돌려준다.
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
