package com.slop.orot.domain.practice.repository;

import com.slop.orot.domain.practice.entity.PracticeCriteria;
import com.slop.orot.domain.practice.entity.PracticeProblem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PracticeCriteriaRepository extends JpaRepository<PracticeCriteria, Long> {

    List<PracticeCriteria> findByPracticeProblemOrderByPracticeCriteriaIdAsc(PracticeProblem practiceProblem);
}
