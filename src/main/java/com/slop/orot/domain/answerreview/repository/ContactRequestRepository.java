package com.slop.orot.domain.answerreview.repository;

import com.slop.orot.domain.answerreview.entity.ContactRequest;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ContactRequestRepository extends JpaRepository<ContactRequest, Long> {

    // [MATCH-003] 이 기업이 이 풀이에 한 연락처 요청
    Optional<ContactRequest> findByCompanyCompanyIdAndSubmissionSubmissionId(Long companyId, Long submissionId);

    // [MATCH-001] 통과 답안 목록의 연락처 태그. 풀이 ID로 한 번에 읽어 N+1을 막는다.
    List<ContactRequest> findByCompanyCompanyIdAndSubmissionSubmissionIdIn(Long companyId,
                                                                           Collection<Long> submissionIds);
}
