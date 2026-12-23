package com.slop.orot.domain.statistics.repository;

import com.slop.orot.domain.statistics.entity.Competency;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CompetencyRepository extends JpaRepository<Competency, Long> {

    List<Competency> findAllByUser_UserId(Long userId);

    Optional<Competency> findByUser_UserIdAndField_FieldId(Long userId, Long fieldId);
}
