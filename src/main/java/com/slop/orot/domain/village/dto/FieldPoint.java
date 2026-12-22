package com.slop.orot.domain.village.dto;

/**
 * 분야 하나에서 받은 포인트의 합.
 */
public record FieldPoint(
        Long fieldId,
        String fieldName,
        long point
) {
}
