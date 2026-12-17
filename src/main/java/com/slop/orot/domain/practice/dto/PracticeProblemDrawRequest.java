package com.slop.orot.domain.practice.dto;

import com.slop.orot.domain.practice.entity.Difficulty;
import jakarta.validation.constraints.NotNull;

public record PracticeProblemDrawRequest (
        @NotNull(message = "분야는 필수입니다.")
        Long fieldId,

        @NotNull(message = "난이도는 필수입니다.")
        Difficulty difficulty,

        Boolean excludeSolved
        ) { }
