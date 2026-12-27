package com.slop.orot.domain.chatbot.service;

import com.slop.orot.domain.chatbot.repository.ChatbotProblemRepository;
import com.slop.orot.domain.chatbot.support.ChatbotDocument;
import com.slop.orot.domain.chatbot.support.ChatbotDocumentType;
import com.slop.orot.domain.problem.entity.Problem;
import com.slop.orot.domain.problem.repository.ProblemFieldRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.data.domain.Limit;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 모집 중인 실무 문제를 챗봇이 읽을 글로 바꾼다.
 * 평가 기준은 어떤 문제에서도 넣지 않고, 비공개 문제(제한시간 있음)는 상황과 요구사항도 넣지 않는다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ChatbotProblemReader {

    // 글 하나의 최대 글자 수. 한글은 한 글자가 3토큰까지 될 수 있어, 이 길이면 임베딩 입력 한도(8,192토큰)를 넘지 않는다.
    // 한도를 넘는 글이 하나라도 있으면 함께 보낸 다른 글도 저장되지 않는다
    private static final int MAX_CONTENT_LENGTH = 2400;

    // 상황이 길어도 요구사항이 들어갈 자리를 남긴다
    private static final int MAX_SITUATION_LENGTH = 1200;

    // 분야를 골랐을 때 한 번에 새로 소개할 문제 수
    private static final int FIELD_PROBLEMS = 3;

    private static final DateTimeFormatter DEADLINE_FORMAT = DateTimeFormatter.ofPattern("yyyy년 M월 d일 HH:mm");

    private final ChatbotProblemRepository chatbotProblemRepository;
    private final ProblemFieldRepository problemFieldRepository;

    public List<ChatbotDocument> readAllOpen() {
        return toDocuments(chatbotProblemRepository.findAllOpen(LocalDateTime.now()));
    }

    // 분야 선택은 의미 검색 순위에 맡기지 않고 실제 분야 연결과 모집 상태로 조회한다.
    // '다른 것도'라고 할 때 새 문제가 나오도록 이미 소개한 수만큼 더 읽는다
    public List<ChatbotDocument> readOpenByField(String fieldName, int introducedCount) {
        return toDocuments(chatbotProblemRepository.findOpenByField(
                fieldName, LocalDateTime.now(), Limit.of(FIELD_PROBLEMS + introducedCount)));
    }

    /**
     * 고른 문제 가운데 지금 모집 중인 것만 다시 읽는다.
     *
     * @param problemIds 문제 ID
     * @return 모집 중인 문제의 글
     */
    public List<ChatbotDocument> readOpen(Collection<Long> problemIds) {
        if (problemIds.isEmpty()) {
            return List.of();
        }
        return toDocuments(chatbotProblemRepository.findOpenByIds(problemIds, LocalDateTime.now()));
    }

    private List<ChatbotDocument> toDocuments(List<Problem> problems) {
        if (problems.isEmpty()) {
            return List.of();
        }
        // 분야는 한 번에 읽어 문제별로 모은다(N+1 방지)
        Map<Long, List<String>> fieldNames = problemFieldRepository.findAllWithFieldByProblems(problems).stream()
                .collect(Collectors.groupingBy(
                        problemField -> problemField.getProblem().getProblemId(),
                        Collectors.mapping(problemField -> problemField.getField().getFieldName(), Collectors.toList())));
        return problems.stream()
                .map(problem -> new ChatbotDocument(ChatbotDocumentType.PROBLEM, problem.getTitle(),
                        problem.getProblemId(),
                        toContent(problem, fieldNames.getOrDefault(problem.getProblemId(), List.of()))))
                .toList();
    }

    private static String toContent(Problem problem, List<String> fieldNames) {
        StringBuilder content = new StringBuilder()
                .append("실무 문제: ").append(problem.getTitle())
                .append("\n기업: ").append(problem.getCompany().getCompanyName())
                // 읽을 때마다 순서가 달라지면 바뀐 글로 보여 다시 저장하므로 정렬한다
                .append("\n분야: ").append(String.join(", ", fieldNames.stream().sorted().toList()))
                .append("\n기술 태그: ").append(String.join(", ", problem.getTags().stream().sorted().toList()))
                .append("\n마감: ").append(problem.getDeadlineAt().format(DEADLINE_FORMAT));
        if (problem.getTimeLimitMinutes() != null) {
            return content.append("\n풀이 방식: 비공개 문제, 제한 시간 ").append(problem.getTimeLimitMinutes())
                    .append("분. 상황과 요구사항은 참여해야 볼 수 있음").toString();
        }
        content.append("\n풀이 방식: 공개 문제, 마감 전까지 시간 제한 없음")
                .append("\n상황: ").append(shorten(problem.getSituation(), MAX_SITUATION_LENGTH))
                .append("\n요구사항: ").append(problem.getRequirement());
        return shorten(content.toString(), MAX_CONTENT_LENGTH);
    }

    private static String shorten(String text, int maxLength) {
        return text.length() <= maxLength ? text : text.substring(0, maxLength - 1) + "…";
    }
}
