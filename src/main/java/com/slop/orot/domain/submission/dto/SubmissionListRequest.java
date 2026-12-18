package com.slop.orot.domain.submission.dto;

import com.slop.orot.domain.submission.entity.SubmissionStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import java.util.List;

// [SUB-003] 내 풀이 목록 쿼리. 페이지는 연습 목록과 같이 0부터 시작한다.
// status는 여러 개를 줄 수 있다(status=PASSED,FAILED 또는 status=PASSED&status=FAILED). 비우면 전체.
public record SubmissionListRequest(
        Long problemId,

        List<SubmissionStatus> status,

        @Min(value = 0, message = "페이지 번호는 0 이상이어야 합니다.")
        Integer page,

        @Min(value = 1, message = "페이지 크기는 1 이상이어야 합니다.")
        @Max(value = 100, message = "페이지 크기는 100 이하여야 합니다.")
        Integer size
) {
}
