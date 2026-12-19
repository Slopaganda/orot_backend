package com.slop.orot.domain.problem.dto.user;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

/**
 * 참여자용 문제 목록 조회 조건. 모두 선택이고, 보내지 않은 값은 기본값을 쓴다.
 * 제한시간이 없으면 공개 문제, 있으면 비공개 문제다. 페이지 번호는 0부터 시작한다.
 */
public record ProblemListRequest(
        // 제목, 기업명, 태그에서 찾는다
        @Size(max = 50, message = "검색어는 50자 이하여야 합니다.")
        String keyword,

        // 분야 하나만 고른다. 없으면 전체
        @Size(max = 30, message = "분야 이름은 30자 이하여야 합니다.")
        String field,

        // 공개 문제 포함 여부. 기본값 true
        Boolean includePublic,

        // 비공개 문제 포함 여부. 기본값 true
        Boolean includePrivate,

        // true면 담은 문제만 본다. 기본값 false
        Boolean bookmarkedOnly,

        // 정렬 기준. 기본값 DEADLINE
        ProblemSort sort,

        @Min(value = 0, message = "페이지 번호는 0 이상이어야 합니다.")
        Integer page,

        @Min(value = 1, message = "페이지 크기는 1 이상이어야 합니다.")
        @Max(value = 20, message = "페이지 크기는 20 이하여야 합니다.")
        Integer size
) {
}
