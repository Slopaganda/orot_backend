package com.slop.orot.domain.statistics.repository;

import java.time.LocalDateTime;

public record CompanyEvaluationData(
        Long evaluationId, Long problemId, Long fieldId, Boolean passed, LocalDateTime submittedAt
) { }
