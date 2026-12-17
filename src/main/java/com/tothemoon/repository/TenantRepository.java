package com.tothemoon.repository;

import com.tothemoon.util.Preconditions;
import org.springframework.data.repository.NoRepositoryBean;
import org.springframework.data.repository.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Base for tenant-scoped repositories. Extends the bare Repository marker (not JpaRepository) so that
 * unscoped findById / findAll / deleteById are not available by construction.
 */
@NoRepositoryBean
public interface TenantRepository<E> extends Repository<E, Long> {

  <S extends E> S save(S entity);

  <S extends E> S saveAndFlush(S entity);

  void flush();

  void delete(E entity);

  void deleteAll(Iterable<? extends E> entities);

  Optional<E> findByGarageIdAndId(Long garageId, Long id);

  boolean existsByGarageIdAndId(Long garageId, Long id);

  boolean existsByGarageId(Long garageId);

  List<E> findAllByGarageIdOrderByIdAsc(Long garageId);

  /**
   * Same as {@link #findByGarageIdAndId} but answers 404 when the row is missing or belongs to another garage.
   */
  default E getOrThrow(Long garageId, Long id) {
    return findByGarageIdAndId(garageId, id).orElseThrow(Preconditions::missing);
  }

  default void deleteAndFlush(E entity) {
    delete(entity);
    flush();
  }

  default void deleteAllAndFlush(Iterable<? extends E> entities) {
    deleteAll(entities);
    flush();
  }
}
