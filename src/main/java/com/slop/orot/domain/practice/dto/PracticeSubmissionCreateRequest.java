package com.slop.orot.domain.practice.dto;

import jakarta.validation.constraints.NotBlank;

public record PracticeSubmissionCreateRequest (
        @NotBlank(message = "답안은 필수입니다.")
        String content
        ) { }
