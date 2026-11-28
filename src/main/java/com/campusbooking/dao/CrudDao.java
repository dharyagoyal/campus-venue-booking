package com.campusbooking.dao;

import com.campusbooking.exception.DataAccessException;
import java.util.List;
import java.util.Optional;

/**
 * Generic CRUD (Create, Read, Update, Delete) contract for database DAOs.
 *
 * @param <T> the model type managed by the DAO
 */
public interface CrudDao<T> {

    T save(T entity) throws DataAccessException;

    Optional<T> findById(int id) throws DataAccessException;

    List<T> findAll() throws DataAccessException;

    boolean update(T entity) throws DataAccessException;

    boolean delete(int id) throws DataAccessException;
}
