package com.slop.orot.domain.submission.repository;

import com.slop.orot.domain.submission.entity.SubmissionFile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SubmissionFileRepository extends JpaRepository<SubmissionFile, Long> {

    // 첨부 목록 찾기
    List<SubmissionFile> findBySubmissionSubmissionId(Long submissionId);

    // [MATCH-002] 첨부 순번(첨부1, 첨부2)이 조회할 때마다 바뀌지 않게 올린 순서로 읽는다.
    List<SubmissionFile> findBySubmissionSubmissionIdOrderBySubmissionFileIdAsc(Long submissionId);

    // 개수 최대 검증
    long countBySubmissionSubmissionId(Long submissionId);

    // 경로의 풀이 ID와 파일이 실제로 짝을 이루는지 확인
    Optional<SubmissionFile> findBySubmissionFileIdAndSubmissionSubmissionId(Long submissionFileId, Long submissionId);


}
