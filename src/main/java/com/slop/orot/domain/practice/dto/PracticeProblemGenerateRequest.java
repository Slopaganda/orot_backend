package com.slop.orot.domain.practice.dto;

import com.slop.orot.domain.practice.entity.Difficulty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record PracticeProblemGenerateRequest(
        @NotNull(message = "분야는 필수입니다.")
        Long fieldId,

        @NotNull(message = "난이도는 필수입니다.")
        Difficulty difficulty,

        // 선택. 비워 두면 LLM이 분야와 난이도에 맞는 주제를 고른다
        @Size(max = 200, message = "주제는 200자 이하로 입력해 주세요.")
        String topic
) { }
