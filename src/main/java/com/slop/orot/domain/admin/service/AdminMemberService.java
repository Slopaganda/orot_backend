package com.slop.orot.domain.admin.service;

import com.slop.orot.domain.admin.dto.AdminMemberListRequest;
import com.slop.orot.domain.admin.dto.AdminMemberListResponse;
import com.slop.orot.domain.admin.dto.AdminMemberResponse;
import com.slop.orot.domain.member.entity.Member;
import com.slop.orot.domain.member.entity.MemberStatus;
import com.slop.orot.domain.member.entity.Role;
import com.slop.orot.domain.member.repository.MemberRepository;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 관리자의 회원 관리 기능
 * 접근 권한은 SecurityConfig가 /api/admin/**를 ADMIN에게만 열어 막는다.
 */
@Service
@RequiredArgsConstructor
public class AdminMemberService {

    private static final int DEFAULT_PAGE_SIZE = 20;

    private final MemberRepository memberRepository;

    /**
     * 회원 목록을 가입 시각 최신순으로 돌려준다. 관리자 계정은 포함하지 않는다.
     * 상태를 지정하지 않으면 탈퇴 계정은 포함하지 않는다.
     *
     * @param request 조회 조건
     * @return 회원 목록과 페이지 정보
     * @throws BusinessException INVALID_INPUT: 관리자 유형을 요청했을 때
     */
    @Transactional(readOnly = true)
    public AdminMemberListResponse getMembers(AdminMemberListRequest request) {
        int page = request.page() == null ? 1 : request.page();
        int size = request.size() == null ? DEFAULT_PAGE_SIZE : request.size();

        // DB는 페이지를 0부터 세므로 1을 뺀다. 가입 시각이 같으면 ID로 순서를 고정한다.
        Pageable pageable = PageRequest.of(page - 1, size,
                Sort.by(Sort.Direction.DESC, "createdAt", "memberId"));

        Page<Member> members = search(request, pageable);

        return new AdminMemberListResponse(
                members.map(AdminMemberResponse::from).getContent(),
                page,
                size,
                members.getTotalElements(),
                members.getTotalPages());
    }

    /**
     * 조회 조건을 DB 검색 값으로 바꿔 조회한다.
     *
     * @param request  조회 조건
     * @param pageable 페이지와 정렬
     * @return 조건에 맞는 회원. 검색어에 숫자가 아닌 글자가 있으면 빈 결과
     * @throws BusinessException INVALID_INPUT: 관리자 유형을 요청했을 때
     */
    private Page<Member> search(AdminMemberListRequest request, Pageable pageable) {
        if (request.role() == Role.ADMIN) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }

        String word = request.keyword() == null
                ? ""
                : request.keyword().strip().replaceFirst("^#", "");

        // 회원 ID는 숫자뿐이다. %, _ 같은 LIKE 특수문자도 여기서 걸러진다.
        if (!word.matches("\\d*")) {
            return new PageImpl<>(List.of(), pageable, 0);
        }

        List<Role> roles = request.role() == null
                ? List.of(Role.USER, Role.COMPANY)
                : List.of(request.role());
        // 탈퇴 계정은 상태를 INACTIVE로 지정했을 때만 보여 준다.
        List<MemberStatus> statuses = request.status() == null
                ? List.of(MemberStatus.ACTIVE, MemberStatus.SUSPENDED)
                : List.of(request.status());

        return memberRepository.search(roles, statuses, "%" + word + "%", pageable);
    }
}