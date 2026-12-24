package vn.qlda.dao;

import java.time.LocalDateTime;
import java.util.Optional;

/** Truy cập bảng {@code sessions}. Chỉ lưu giá trị băm của mã phiên. */
public interface SessionDao {

    void insert(String tokenHash, long userId, LocalDateTime expiresAt);

    Optional<Long> findUserId(String tokenHash, LocalDateTime now);

    void delete(String tokenHash);

    void deleteExpired(LocalDateTime now);
}
