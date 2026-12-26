package com.slop.orot.domain.admin.dto;

import com.slop.orot.domain.member.entity.MemberStatus;
import com.slop.orot.domain.member.entity.Role;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

/**
 * 관리자의 회원 목록 조회 조건. 모두 선택이며 페이지 번호는 1부터 시작한다.
 *
 * @param role    USER 또는 COMPANY
 * @param status  계정 상태
 * @param keyword 이메일 또는 회원 ID의 일부. 앞에 #을 붙여도 된다
 * @param page    페이지 번호, 기본값 1
 * @param size    페이지 크기, 기본값 20
 */
public record AdminMemberListRequest(
        Role role,
        MemberStatus status,

        @Size(max = 100, message = "검색어는 100자 이내로 입력해 주세요.")
        String keyword,

        @Min(value = 1, message = "페이지 번호는 1 이상이어야 합니다.")
        @Max(value = 100000, message = "페이지 번호가 너무 큽니다.")
        Integer page,

        @Min(value = 1, message = "페이지 크기는 1 이상이어야 합니다.")
        @Max(value = 20, message = "페이지 크기는 20 이하여야 합니다.")
        Integer size
) {
}