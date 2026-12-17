package com.slop.orot.domain.practice.dto;

import com.slop.orot.domain.practice.entity.CriteriaType;

public record PracticeCriteriaResponse(Long practiceCriteriaId, CriteriaType itemType, String item, Integer maxScore) { }
