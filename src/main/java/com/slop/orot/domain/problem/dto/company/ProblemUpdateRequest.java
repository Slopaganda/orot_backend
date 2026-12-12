package com.slop.orot.domain.problem.dto.company;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.Set;

/**
 * 문제 수정 요청. 제목만 필수이고 나머지는 게시 전에 채우면 된다.
 * 보낸 값으로 모든 항목(태그·분야 포함)을 덮어쓰므로, 비워서 보낸 항목은 비워진다.
 */
public record ProblemUpdateRequest(
        @NotBlank(message = "제목은 필수 입력입니다.")
        @Size(max = 200, message = "제목은 200자 이하여야 합니다.")
        String title,

        String situation,

        String requirement,

        String criteria,

        @Future(message = "마감일은 현재 시각 이후여야 합니다.")
        LocalDateTime deadlineAt,

        @Positive(message = "풀이 제한 시간은 0보다 커야 합니다.")
        Integer timeLimitMinutes,

        @Size(max = 10, message = "태그는 최대 10개까지 입력할 수 있습니다.")
        Set<@NotBlank(message = "태그는 비워 둘 수 없습니다.")
            @Size(max = 30, message = "태그는 30자 이하여야 합니다.") String> tags,

        // 분야 이름(백엔드, 프론트엔드, 데이터, AI, DevOps, 보안)
        Set<@NotBlank(message = "분야 이름은 비워 둘 수 없습니다.") String> fieldNames
) {

    // 태그와 분야를 보내지 않으면 빈 목록으로 본다
    public ProblemUpdateRequest {
        tags = tags == null ? Set.of() : tags;
        fieldNames = fieldNames == null ? Set.of() : fieldNames;
    }
}
