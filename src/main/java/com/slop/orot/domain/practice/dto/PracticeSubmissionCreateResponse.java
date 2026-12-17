package com.slop.orot.domain.practice.dto;

import com.slop.orot.domain.practice.entity.PracticeSubmissionStatus;

public record PracticeSubmissionCreateResponse(Long practiceSubmissionId, PracticeSubmissionStatus status) { }
