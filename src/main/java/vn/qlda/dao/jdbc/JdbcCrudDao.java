package vn.qlda.dao.jdbc;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

import vn.qlda.dao.CrudDao;
import vn.qlda.db.Database;
import vn.qlda.model.BaseEntity;

/**
 * Cài đặt sẵn các thao tác CRUD theo mẫu Template Method: lớp con chỉ cho biết câu SELECT gốc,
 * tên bảng và cách chuyển dòng kết quả thành đối tượng.
 */
abstract class JdbcCrudDao<T extends BaseEntity> extends JdbcSupport implements CrudDao<T> {

    protected JdbcCrudDao(Database database) {
        super(database);
    }

    /** Tên bảng, là hằng số trong mã nguồn. */
    protected abstract String table();

    /** Câu SELECT gốc với bí danh bảng chính là {@code t}. */
    protected abstract String baseSelect();

    protected abstract String defaultOrder();

    protected abstract T map(ResultSet rs) throws SQLException;

    protected abstract long doInsert(T entity);

    @Override
    public Optional<T> findById(long id) {
        return queryOne(baseSelect() + " WHERE t.id = ?", this::map, id);
    }

    @Override
    public List<T> findAll() {
        return query(baseSelect() + " ORDER BY " + defaultOrder(), this::map);
    }

    @Override
    public T insert(T entity) {
        entity.setId(doInsert(entity));
        return entity;
    }

    @Override
    public void delete(long id) {
        execute("DELETE FROM " + table() + " WHERE id = ?", id);
    }
}
