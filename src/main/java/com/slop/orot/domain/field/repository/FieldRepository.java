package com.slop.orot.domain.field.repository;

import com.slop.orot.domain.field.entity.Field;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface FieldRepository extends JpaRepository<Field, Long> {
    List<Field> findByFieldNameIn(Collection<String> fieldNames);
}
