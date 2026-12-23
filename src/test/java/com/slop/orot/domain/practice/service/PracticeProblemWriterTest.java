package com.slop.orot.domain.practice.service;

import com.slop.orot.domain.field.entity.Field;
import com.slop.orot.domain.practice.dto.PracticeProblemDraft;
import com.slop.orot.domain.practice.entity.Difficulty;
import com.slop.orot.domain.practice.entity.PracticeProblem;
import com.slop.orot.domain.practice.entity.PracticeProblemStatus;
import com.slop.orot.domain.practice.repository.PracticeCriteriaRepository;
import com.slop.orot.domain.practice.repository.PracticeProblemRepository;
import com.slop.orot.domain.practice.support.PracticeProblemDraftFixture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.AdditionalAnswers.returnsFirstArg;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;

@ExtendWith(MockitoExtension.class)
class PracticeProblemWriterTest {

    @Mock
    private PracticeProblemRepository practiceProblemRepository;
    @Mock
    private PracticeCriteriaRepository practiceCriteriaRepository;
    @InjectMocks
    private PracticeProblemWriter practiceProblemWriter;

    @Test
    @DisplayName("예상 시간은 LLM이 쓴 값이 아니라 난이도로 정해 저장한다")
    void save_estimatedMinutesFromDifficulty() {
        Field field = Field.builder().fieldName("백엔드").build();
        PracticeProblemDraft valid = PracticeProblemDraftFixture.valid();
        PracticeProblemDraft oneMinute = new PracticeProblemDraft(valid.title(), valid.situation(), valid.requirement(),
                valid.clues(), valid.formulas(), 1, valid.passScore(), valid.criteria());
        given(practiceProblemRepository.save(any(PracticeProblem.class))).will(returnsFirstArg());

        assertThat(practiceProblemWriter.save(field, Difficulty.BEGINNER, oneMinute, List.of()).getEstimatedMinutes()).isEqualTo(60);
        assertThat(practiceProblemWriter.save(field, Difficulty.INTERMEDIATE, oneMinute, List.of()).getEstimatedMinutes()).isEqualTo(90);
        assertThat(practiceProblemWriter.save(field, Difficulty.ADVANCED, oneMinute, List.of()).getEstimatedMinutes()).isEqualTo(120);
    }

    @Test
    @DisplayName("검수에 걸린 것이 없어도 공개하지 않고 관리자 확인을 기다리는 상태로 저장한다")
    void save_waitsForAdminWhenReviewPassed() {
        Field field = Field.builder().fieldName("백엔드").build();
        given(practiceProblemRepository.save(any(PracticeProblem.class))).will(returnsFirstArg());

        PracticeProblem saved = practiceProblemWriter.save(
                field, Difficulty.BEGINNER, PracticeProblemDraftFixture.valid(), List.of());

        assertThat(saved.getStatus()).isEqualTo(PracticeProblemStatus.NEEDS_CHECK);
        assertThat(saved.getCheckReason()).contains("아직 관리자가 확인하지 않았습니다");
    }

    @Test
    @DisplayName("검수에 걸리면 걸린 이유를 모두 남긴다")
    void save_keepsCheckReasons() {
        Field field = Field.builder().fieldName("백엔드").build();
        given(practiceProblemRepository.save(any(PracticeProblem.class))).will(returnsFirstArg());

        PracticeProblem saved = practiceProblemWriter.save(
                field, Difficulty.BEGINNER, PracticeProblemDraftFixture.valid(), List.of("이유 1", "이유 2"));

        assertThat(saved.getStatus()).isEqualTo(PracticeProblemStatus.NEEDS_CHECK);
        assertThat(saved.getCheckReason()).isEqualTo("이유 1\n이유 2");
    }
}
