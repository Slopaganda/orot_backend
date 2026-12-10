package com.slop.orot.domain.evaluation.repository;

import com.slop.orot.domain.evaluation.entity.Evaluation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface EvaluationRepository extends JpaRepository<Evaluation, Long> {
    // 풀이에 해당하는 평가 정보
    Optional<Evaluation> findBySubmissionSubmissionId(Long submissionId);

    // 풀이에 해당하는 평가들을 한번에 가져와서 매핑(N+1 방지용)
    List<Evaluation> findBySubmissionSubmissionIdIn(Collection<Long> submissionIds);

}
