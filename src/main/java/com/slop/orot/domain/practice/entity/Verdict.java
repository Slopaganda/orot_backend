package com.slop.orot.domain.practice.entity;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.math.BigDecimal;

@Getter
@RequiredArgsConstructor
public enum Verdict {
    MET(new BigDecimal("1")),
    PARTIAL(new BigDecimal("0.5")),
    NONE(BigDecimal.ZERO);

    private final BigDecimal factor;
}
