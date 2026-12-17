package com.slop.orot.domain.problem.repository;

import com.slop.orot.domain.problem.entity.Problem;
import com.slop.orot.domain.problem.entity.ProblemField;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ProblemFieldRepository extends JpaRepository<ProblemField, Long> {

    // 문제에 연결된 분야가 하나라도 있는지 확인한다 (게시 조건 확인용)
    boolean existsByProblem(Problem problem);

    // 같은 분야를 다시 저장할 때 UNIQUE 조건에 걸리지 않게 먼저 지운다.
    @Modifying(flushAutomatically = true)
    @Query("delete from ProblemField pf where pf.problem = :problem")
    void deleteAllByProblem(@Param("problem") Problem problem);

    // 문제에 연결된 분야를 분야 정보까지 한 번에 조회한다.
    @Query("select pf from ProblemField pf join fetch pf.field where pf.problem = :problem")
    List<ProblemField> findAllWithField(@Param("problem") Problem problem);

    // 여러 문제에 연결된 분야를 분야 정보까지 한 번에 조회한다. 목록에서 N+1을 막는다.
    @Query("select pf from ProblemField pf join fetch pf.field where pf.problem in :problems order by pf.problemFieldId")
    List<ProblemField> findAllWithFieldByProblems(@Param("problems") List<Problem> problems);
}
