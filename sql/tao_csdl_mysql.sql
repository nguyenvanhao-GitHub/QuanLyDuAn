-- Chạy một lần bằng tài khoản quản trị của MySQL/MariaDB (ví dụ: mysql -u root -p < tao_csdl_mysql.sql)
-- Các bảng và dữ liệu ban đầu do ứng dụng tự tạo trong lần chạy đầu tiên.
CREATE DATABASE IF NOT EXISTS quanlyduan
    CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

-- Đổi mật khẩu trước khi dùng thật. Thay 'localhost' bằng '%' nếu máy khác trong mạng cần kết nối.
CREATE USER IF NOT EXISTS 'qlda'@'localhost' IDENTIFIED BY 'qlda123';
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, REFERENCES ON quanlyduan.* TO 'qlda'@'localhost';
