package vn.qlda.dao;

import java.util.List;
import java.util.Optional;

import vn.qlda.model.BaseEntity;

/** Các thao tác cơ bản mà DAO nào cũng có. */
public interface CrudDao<T extends BaseEntity> {

    Optional<T> findById(long id);

    List<T> findAll();

    /** Thêm bản ghi và gán khóa chính vừa sinh vào {@code entity}. */
    T insert(T entity);

    void update(T entity);

    void delete(long id);
}
