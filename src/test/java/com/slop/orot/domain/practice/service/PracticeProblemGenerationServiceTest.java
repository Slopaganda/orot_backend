package com.slop.orot.domain.practice.service;

import com.slop.orot.domain.field.entity.Field;
import com.slop.orot.domain.field.repository.FieldRepository;
import com.slop.orot.domain.practice.dto.PracticeProblemDraft;
import com.slop.orot.domain.practice.dto.PracticeProblemGenerateRequest;
import com.slop.orot.domain.practice.dto.PracticeProblemGenerateResponse;
import com.slop.orot.domain.practice.entity.Difficulty;
import com.slop.orot.domain.practice.entity.PracticeProblem;
import com.slop.orot.domain.practice.entity.PracticeProblemStatus;
import com.slop.orot.domain.practice.repository.PracticeProblemRepository;
import com.slop.orot.domain.practice.support.PracticeGenerationPromptBuilder;
import com.slop.orot.domain.practice.support.PracticeGenerationResponseFormat;
import com.slop.orot.domain.practice.support.PracticeProblemDraftFixture;
import com.slop.orot.domain.practice.support.PracticeProblemDraftValidator;
import com.slop.orot.domain.practice.support.PracticeProblemReviewer;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import com.slop.orot.infra.ai.LlmClient;
import com.slop.orot.infra.ai.LlmException;
import com.slop.orot.infra.ai.LlmTimeoutException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class PracticeProblemGenerationServiceTest {

    private static final Long FIELD_ID = 1L;
    private static final int MAX_ATTEMPTS = 3;
    private static final int MAX_TOKENS = 12000;
    private static final long TIMEOUT_SECONDS = 600;
    private static final long TOTAL_TIMEOUT_SECONDS = 1200;
    private static final PracticeProblemGenerateRequest REQUEST =
            new PracticeProblemGenerateRequest(FIELD_ID, Difficulty.INTERMEDIATE, null);

    @Mock
    private FieldRepository fieldRepository;
    @Mock
    private PracticeProblemRepository practiceProblemRepository;
    @Mock
    private PracticeProblemWriter practiceProblemWriter;
    @Mock
    private LlmClient llmClient;

    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private PracticeProblemGenerationService service;
    private Field field;

    @BeforeEach
    void setUp() {
        service = new PracticeProblemGenerationService(fieldRepository, practiceProblemRepository,
                practiceProblemWriter, new PracticeGenerationPromptBuilder(),
                new PracticeGenerationResponseFormat(jsonMapper), new PracticeProblemDraftValidator(),
                new PracticeProblemReviewer(), llmClient, MAX_ATTEMPTS, MAX_TOKENS, TIMEOUT_SECONDS, TOTAL_TIMEOUT_SECONDS);

        field = Field.builder().fieldName("백엔드").build();
        ReflectionTestUtils.setField(field, "fieldId", FIELD_ID);
    }

    @Test
    @DisplayName("형식과 검수를 모두 통과하면 검수 사유 없이 한 번에 저장하고, 관리자 확인 대기로 응답한다")
    void generate_reviewPassed() {
        givenField();
        given(llmClient.complete(anyString(), anyString(), anyMap(), eq(MAX_TOKENS), any()))
                .willReturn(json(PracticeProblemDraftFixture.valid()));
        givenSaved("관리자 확인 대기");

        PracticeProblemGenerateResponse response = service.generate(REQUEST);

        assertThat(response.status()).isEqualTo(PracticeProblemStatus.NEEDS_CHECK);
        assertThat(response.attempts()).isEqualTo(1);
        verify(practiceProblemWriter).save(eq(field), eq(Difficulty.INTERMEDIATE), any(), eq(List.of()));
    }

    @Test
    @DisplayName("계산식이 맞지 않으면 검수 사유와 함께 저장한다")
    void generate_needsCheck() {
        givenField();
        PracticeProblemDraft wrong = PracticeProblemDraftFixture.withFormulas(List.of("150,000 - 10,000 != 140,000"));
        given(llmClient.complete(anyString(), anyString(), anyMap(), eq(MAX_TOKENS), any())).willReturn(json(wrong));
        givenSaved("계산식이 맞지 않습니다");

        service.generate(REQUEST);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<String>> reasons = ArgumentCaptor.forClass(List.class);
        verify(practiceProblemWriter).save(eq(field), eq(Difficulty.INTERMEDIATE), any(), reasons.capture());
        assertThat(reasons.getValue()).singleElement().asString().startsWith("계산식이 맞지 않습니다");
        verify(llmClient, times(MAX_ATTEMPTS)).complete(anyString(), anyString(), anyMap(), eq(MAX_TOKENS), any());
    }

    @Test
    @DisplayName("마지막 시도에서 단서 인용만 자료에 없으면 버리지 않고 검수 사유와 함께 저장한다")
    void generate_clueQuoteOnlyNeedsCheck() {
        givenField();
        PracticeProblemDraft valid = PracticeProblemDraftFixture.valid();
        PracticeProblemDraft wrongQuote = new PracticeProblemDraft(valid.title(), valid.situation(), valid.requirement(),
                List.of(new com.slop.orot.domain.practice.dto.PracticeProblemDraft.PracticeClueDraft(
                        "승인 지연 시간은 999ms", "자료에 없는 인용")),
                valid.formulas(), valid.estimatedMinutes(), valid.passScore(), valid.criteria());
        given(llmClient.complete(anyString(), anyString(), anyMap(), eq(MAX_TOKENS), any())).willReturn(json(wrongQuote));
        givenSaved("출제 의도의 단서가 문제 자료에 없습니다");

        service.generate(REQUEST);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<String>> reasons = ArgumentCaptor.forClass(List.class);
        verify(practiceProblemWriter).save(eq(field), eq(Difficulty.INTERMEDIATE), any(), reasons.capture());
        assertThat(reasons.getValue()).singleElement().asString().contains("999ms");
    }

    @Test
    @DisplayName("검수에 걸린 초안을 보관한 뒤 시간 초과가 나면, 보관한 초안을 확인 필요로 저장한다")
    void generate_timeoutAfterReview() {
        givenField();
        PracticeProblemDraft wrong = PracticeProblemDraftFixture.withFormulas(List.of("150,000 - 10,000 != 140,000"));
        given(llmClient.complete(anyString(), anyString(), anyMap(), eq(MAX_TOKENS), any()))
                .willReturn(json(wrong))
                .willThrow(new LlmTimeoutException("시간 초과", null));
        givenSaved("계산식이 맞지 않습니다");

        PracticeProblemGenerateResponse response = service.generate(REQUEST);

        assertThat(response.attempts()).isEqualTo(2);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<String>> reasons = ArgumentCaptor.forClass(List.class);
        verify(practiceProblemWriter).save(eq(field), eq(Difficulty.INTERMEDIATE), any(), reasons.capture());
        assertThat(reasons.getValue()).singleElement().asString().startsWith("계산식이 맞지 않습니다");
    }

    @Test
    @DisplayName("검수에 걸리면 걸린 이유를 알려 주며 다시 만들고, 고친 초안은 검수 사유 없이 저장한다")
    void generate_retryAfterReview() {
        givenField();
        PracticeProblemDraft wrong = PracticeProblemDraftFixture.withFormulas(List.of("150,000 - 10,000 != 140,000"));
        given(llmClient.complete(anyString(), anyString(), anyMap(), eq(MAX_TOKENS), any()))
                .willReturn(json(wrong), json(PracticeProblemDraftFixture.valid()));
        givenSaved("관리자 확인 대기");

        PracticeProblemGenerateResponse response = service.generate(REQUEST);

        assertThat(response.attempts()).isEqualTo(2);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<String>> reasons = ArgumentCaptor.forClass(List.class);
        verify(practiceProblemWriter).save(eq(field), eq(Difficulty.INTERMEDIATE), any(), reasons.capture());
        assertThat(reasons.getValue()).isEmpty();
        ArgumentCaptor<String> prompts = ArgumentCaptor.forClass(String.class);
        verify(llmClient, times(2)).complete(anyString(), prompts.capture(), anyMap(), eq(MAX_TOKENS), any());
        assertThat(prompts.getAllValues().get(1)).contains("계산식이 맞지 않습니다");
    }

    @Test
    @DisplayName("형식 검증에 걸리면 걸린 이유를 알려 주며 다시 만든다")
    void generate_retryWithFeedback() {
        givenField();
        PracticeProblemDraft valid = PracticeProblemDraftFixture.valid();
        PracticeProblemDraft blankTitle = new PracticeProblemDraft(" ", valid.situation(), valid.requirement(),
                valid.clues(), valid.formulas(), valid.estimatedMinutes(), valid.passScore(), valid.criteria());
        given(llmClient.complete(anyString(), anyString(), anyMap(), eq(MAX_TOKENS), any()))
                .willReturn(json(blankTitle), json(valid));
        givenSaved("관리자 확인 대기");

        PracticeProblemGenerateResponse response = service.generate(REQUEST);

        assertThat(response.attempts()).isEqualTo(2);
        ArgumentCaptor<String> prompts = ArgumentCaptor.forClass(String.class);
        verify(llmClient, times(2)).complete(anyString(), prompts.capture(), anyMap(), eq(MAX_TOKENS), any());
        assertThat(prompts.getAllValues().get(0)).doesNotContain("버려진 이유", "[시도]");
        assertThat(prompts.getAllValues().get(1))
                .contains("버려진 이유", "title이 비어 있습니다.", MAX_ATTEMPTS + "번 중 2번째 시도입니다.");
    }

    @Test
    @DisplayName("평가 항목 목록이 빠진 답변을 받으면 서버 오류 없이 다시 만든다")
    void generate_retryOnMissingItemLists() {
        givenField();
        given(llmClient.complete(anyString(), anyString(), anyMap(), eq(MAX_TOKENS), any()))
                .willReturn("{}", json(PracticeProblemDraftFixture.valid()));
        givenSaved("관리자 확인 대기");

        PracticeProblemGenerateResponse response = service.generate(REQUEST);

        assertThat(response.attempts()).isEqualTo(2);
        ArgumentCaptor<String> prompts = ArgumentCaptor.forClass(String.class);
        verify(llmClient, times(2)).complete(anyString(), prompts.capture(), anyMap(), eq(MAX_TOKENS), any());
        assertThat(prompts.getAllValues().get(1)).contains("버려진 이유", "criteria");
    }

    @Test
    @DisplayName("정해진 횟수 안에 형식에 맞는 답을 받지 못하면 저장하지 않고 실패한다")
    void generate_exhausted() {
        givenField();
        given(llmClient.complete(anyString(), anyString(), anyMap(), eq(MAX_TOKENS), any()))
                .willReturn("JSON이 아닙니다")
                .willThrow(new LlmException("호출 실패"))
                .willReturn("{\"title\": }");

        assertThatThrownBy(() -> service.generate(REQUEST))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.PRACTICE_GENERATION_FAILED);
        verify(llmClient, times(MAX_ATTEMPTS)).complete(anyString(), anyString(), anyMap(), anyInt(), any());
        verify(practiceProblemWriter, never()).save(any(), any(), any(), anyList());
    }

    @Test
    @DisplayName("생성 전체에 쓸 시간을 다 쓰면 남은 시도가 있어도 멈춘다")
    void generate_totalTimeout() {
        service = new PracticeProblemGenerationService(fieldRepository, practiceProblemRepository,
                practiceProblemWriter, new PracticeGenerationPromptBuilder(),
                new PracticeGenerationResponseFormat(jsonMapper), new PracticeProblemDraftValidator(),
                new PracticeProblemReviewer(), llmClient, MAX_ATTEMPTS, MAX_TOKENS, TIMEOUT_SECONDS, 1);
        givenField();
        given(llmClient.complete(anyString(), anyString(), anyMap(), eq(MAX_TOKENS), any())).willAnswer(invocation -> {
            Thread.sleep(1100);
            throw new LlmException("본문을 받다가 끊김");
        });

        assertThatThrownBy(() -> service.generate(REQUEST))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.PRACTICE_GENERATION_FAILED);
        verify(llmClient, times(1)).complete(anyString(), anyString(), anyMap(), anyInt(), any());
    }

    @Test
    @DisplayName("LLM이 시간 안에 답하지 않으면 다시 부르지 않고 실패한다")
    void generate_timeout() {
        givenField();
        given(llmClient.complete(anyString(), anyString(), anyMap(), eq(MAX_TOKENS), any()))
                .willThrow(new LlmTimeoutException("시간 초과", null));

        assertThatThrownBy(() -> service.generate(REQUEST))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.PRACTICE_GENERATION_FAILED);
        verify(llmClient, times(1)).complete(anyString(), anyString(), anyMap(), anyInt(), any());
    }

    @Test
    @DisplayName("분야가 없으면 FIELD_NOT_FOUND")
    void generate_fieldNotFound() {
        given(fieldRepository.findById(FIELD_ID)).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.generate(REQUEST))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.FIELD_NOT_FOUND);
        verify(llmClient, never()).complete(anyString(), anyString(), anyMap(), anyInt(), any());
    }

    @Test
    @DisplayName("이미 있는 문제 제목을 LLM에 알려 준다")
    void generate_existingTitles() {
        givenField();
        given(practiceProblemRepository.findRecentTitles(eq(FIELD_ID), eq(Difficulty.INTERMEDIATE), any()))
                .willReturn(List.of("주문 중복 생성 원인 분석"));
        given(llmClient.complete(anyString(), anyString(), anyMap(), eq(MAX_TOKENS), any()))
                .willReturn(json(PracticeProblemDraftFixture.valid()));
        givenSaved("관리자 확인 대기");

        service.generate(REQUEST);

        ArgumentCaptor<String> prompt = ArgumentCaptor.forClass(String.class);
        verify(llmClient).complete(anyString(), prompt.capture(), anyMap(), eq(MAX_TOKENS), any());
        assertThat(prompt.getValue()).contains("분야: 백엔드", "예상 시간: 90분", "답안 최대 글자 수: 5000자",
                "- 주문 중복 생성 원인 분석");
    }

    private void givenField() {
        given(fieldRepository.findById(FIELD_ID)).willReturn(Optional.of(field));
    }

    private void givenSaved(String checkReason) {
        PracticeProblem saved = PracticeProblem.builder()
                .field(field).difficulty(Difficulty.INTERMEDIATE).title("t").situation("s").requirement("r")
                .intent("i").formula("f").estimatedMinutes(90).passScore(60).checkReason(checkReason).build();
        ReflectionTestUtils.setField(saved, "practiceProblemId", 10L);
        given(practiceProblemWriter.save(eq(field), eq(Difficulty.INTERMEDIATE), any(), anyList())).willReturn(saved);
    }

    private String json(PracticeProblemDraft draft) {
        return jsonMapper.writeValueAsString(PracticeProblemDraftFixture.answerOf(draft));
    }
}
