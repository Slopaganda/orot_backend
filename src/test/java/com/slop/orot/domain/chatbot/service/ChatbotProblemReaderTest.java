package com.slop.orot.domain.chatbot.service;

import com.slop.orot.domain.chatbot.repository.ChatbotProblemRepository;
import com.slop.orot.domain.chatbot.support.ChatbotDocument;
import com.slop.orot.domain.company.entity.Company;
import com.slop.orot.domain.field.entity.Field;
import com.slop.orot.domain.problem.entity.Problem;
import com.slop.orot.domain.problem.entity.ProblemField;
import com.slop.orot.domain.problem.repository.ProblemFieldRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class ChatbotProblemReaderTest {

    @Mock
    private ChatbotProblemRepository chatbotProblemRepository;
    @Mock
    private ProblemFieldRepository problemFieldRepository;
    @InjectMocks
    private ChatbotProblemReader problemReader;

    @Test
    @DisplayName("공개 문제는 상황과 요구사항을 넣고 평가 기준은 넣지 않는다")
    void publicProblem() {
        ChatbotDocument document = read(problem(null));

        assertThat(document.problemId()).isEqualTo(7L);
        assertThat(document.title()).isEqualTo("주문 API 지연");
        assertThat(document.content())
                .contains("오롯커머스", "백엔드", "비밀상황", "비밀요구", "2027년 1월 5일 18:00")
                .doesNotContain("비밀기준");
    }

    @Test
    @DisplayName("비공개 문제는 상황, 요구사항, 평가 기준을 모두 넣지 않는다")
    void privateProblem() {
        assertThat(read(problem(90)).content())
                .contains("비공개 문제", "90분")
                .doesNotContain("비밀상황", "비밀요구", "비밀기준");
    }

    @Test
    @DisplayName("긴 문제는 임베딩 입력 한도를 넘지 않게 줄이고, 요구사항도 남긴다")
    void longProblem() {
        String content = read(problem(null, "상".repeat(5000), "요".repeat(5000))).content();

        assertThat(content).hasSize(2400).contains("상상상", "요구사항: 요요요");
    }

    @Test
    @DisplayName("고른 문제가 없으면 DB를 조회하지 않는다")
    void noProblemIds() {
        assertThat(problemReader.readOpen(List.of())).isEmpty();
        verifyNoInteractions(chatbotProblemRepository, problemFieldRepository);
    }

    private ChatbotDocument read(Problem problem) {
        given(chatbotProblemRepository.findAllOpen(any())).willReturn(List.of(problem));
        given(problemFieldRepository.findAllWithFieldByProblems(List.of(problem))).willReturn(List.of(
                ProblemField.builder().problem(problem).field(Field.builder().fieldName("백엔드").build()).build()));
        return problemReader.readAllOpen().getFirst();
    }

    private static Problem problem(Integer timeLimitMinutes) {
        return problem(timeLimitMinutes, "비밀상황", "비밀요구");
    }

    private static Problem problem(Integer timeLimitMinutes, String situation, String requirement) {
        Problem problem = Problem.builder()
                .company(Company.builder().companyName("오롯커머스").businessNumber("1234567890").build())
                .title("주문 API 지연").situation(situation).requirement(requirement).criteria("비밀기준")
                .deadlineAt(LocalDateTime.of(2027, 1, 5, 18, 0)).timeLimitMinutes(timeLimitMinutes)
                .build();
        ReflectionTestUtils.setField(problem, "problemId", 7L);
        return problem;
    }
}
