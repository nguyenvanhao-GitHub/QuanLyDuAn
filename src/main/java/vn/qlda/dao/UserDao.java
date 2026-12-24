package vn.qlda.dao;

import java.util.Optional;

import vn.qlda.model.User;

/** Truy cập bảng {@code users}. */
public interface UserDao extends CrudDao<User> {

    Optional<User> findByUsername(String username);

    void updatePassword(long userId, String passwordHash);

    int countActiveAdmins();
}
