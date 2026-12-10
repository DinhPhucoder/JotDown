package com.jotdown.api.repository;

import com.jotdown.api.entity.Label;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface LabelRepository extends JpaRepository<Label, Long> {
    List<Label> findByUserId(Long userId);
    @Query(value = "SELECT EXISTS (SELECT 1 FROM labels WHERE user_id = :userId AND mysql_unicode_eq(name, :name))", nativeQuery = true)
    boolean existsByNameAndUserId(String name, Long userId);
    @Query(value = "SELECT * FROM labels WHERE user_id = :userId AND mysql_unicode_eq(name, :name)", nativeQuery = true)
    java.util.Optional<Label> findByUserIdAndName(Long userId, String name);
}

