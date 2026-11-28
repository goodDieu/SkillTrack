package com.skilltrack.dao;

import java.util.List;
import java.util.Optional;

/** Generic persistence contract. */
public interface Repository<T, ID> {
  T create(T entity);

  Optional<T> findById(ID id);

  List<T> findAll();

  T update(T entity);

  boolean delete(ID id);
}
