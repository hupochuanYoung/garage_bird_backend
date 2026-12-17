package com.tothemoon.repository;

import com.tothemoon.entity.GarageEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

/**
 * Garage is the tenant root itself, so a plain id lookup is the tenant lookup.
 */
public interface GarageRepository extends JpaRepository<GarageEntity, Long> {

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select g from GarageEntity g where g.id = :id")
  Optional<GarageEntity> findForUpdate(@Param("id") Long id);
}
