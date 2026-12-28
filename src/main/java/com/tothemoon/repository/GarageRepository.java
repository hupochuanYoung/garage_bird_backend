package com.tothemoon.repository;

import com.tothemoon.entity.GarageEntity;
import com.tothemoon.util.Preconditions;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface GarageRepository extends JpaRepository<GarageEntity, Long> {

  @Query(value = "select set_config('garage.actor', :actor, true)", nativeQuery = true)
  String bindAuditActor(@Param("actor") String actor);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select g from GarageEntity g where g.id = :id")
  Optional<GarageEntity> findForUpdate(@Param("id") Long id);

  default GarageEntity getOrThrow(Long id) {
    return findById(id).orElseThrow(Preconditions::missing);
  }

  /**
   * Serialises concurrent writers of one garage; answers 404 when the garage does not exist.
   */
  default GarageEntity lockOrThrow(Long id) {
    return findForUpdate(id).orElseThrow(Preconditions::missing);
  }
}
