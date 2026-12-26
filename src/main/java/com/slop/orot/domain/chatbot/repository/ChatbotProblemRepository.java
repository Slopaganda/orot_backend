package com.slop.orot.domain.chatbot.repository;

import com.slop.orot.domain.problem.entity.Problem;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Limit;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

// 챗봇이 소개할 수 있는 문제만 읽는다. 자동 마감이 1분마다 돌아서 상태와 마감 시각을 함께 본다.
public interface ChatbotProblemRepository extends Repository<Problem, Long> {

    @Query("select p from Problem p join fetch p.company where p.status = 'OPEN' and p.deadlineAt > :now")
    List<Problem> findAllOpen(@Param("now") LocalDateTime now);

    @Query("""
            select p from Problem p join fetch p.company
            where p.problemId in :problemIds and p.status = 'OPEN' and p.deadlineAt > :now
            """)
    List<Problem> findOpenByIds(@Param("problemIds") Collection<Long> problemIds, @Param("now") LocalDateTime now);

    @Query("""
            select p from Problem p join fetch p.company
            where p.status = 'OPEN' and p.deadlineAt > :now
              and exists (select pf from ProblemField pf
                          where pf.problem = p and pf.field.fieldName = :fieldName)
            order by p.problemId desc
            """)
    List<Problem> findOpenByField(@Param("fieldName") String fieldName, @Param("now") LocalDateTime now, Limit limit);
}
