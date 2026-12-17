package com.slop.orot.domain.practice.dto;

import java.util.List;

public record PracticeConditionCheckResponse(int no, String condition, boolean met, List<String> evidence) { }
