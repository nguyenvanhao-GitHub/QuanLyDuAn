# Hệ thống quản lý dự án

Ứng dụng Java Swing: lập kế hoạch, phân công công việc, theo dõi tiến độ và báo cáo.
Kiến trúc MVC kết hợp DAO, truy cập dữ liệu bằng JDBC, có sao lưu ra tệp, tác vụ nền đa luồng
và máy chủ Socket TCP để nhiều người dùng nhận thông báo, tin nhắn ngay lập tức.

## Chạy nhanh

Cần **JDK 17 trở lên**. Không cần cài cơ sở dữ liệu.

- Windows: bấm đúp `chay.bat`
- Linux, macOS: `./chay.sh`
- Hoặc: `java -jar QuanLyDuAn.jar`

Nên giải nén vào thư mục có đường dẫn không dấu, ví dụ `D:\QuanLyDuAn`, vì Java trên một số máy Windows
không mở được tệp nằm trong đường dẫn có dấu tiếng Việt.

Lần chạy đầu tiên, ứng dụng tự tạo thư mục `config`, `data`, `logs` và nạp dữ liệu mẫu.

| Tài khoản | Mật khẩu    | Vai trò        |
|-----------|-------------|----------------|
| `admin`   | `admin123`  | Quản trị viên  |
| `quanly`  | `quanly123` | Quản lý dự án  |
| `an`, `binh`, `chi`, `dung` | `123456` | Thành viên |

Hãy đổi các mật khẩu này nếu dùng thật. Để bỏ dữ liệu mẫu: đặt `db.seed.demo=false` trong
`config/app.properties` rồi xóa thư mục `data`.

## Trình diễn Socket trên một máy

Mở ứng dụng hai lần. Đăng nhập `quanly` ở cửa sổ thứ nhất, `dung` ở cửa sổ thứ hai.

1. Ở cửa sổ `dung`, vào **Công việc**, chọn "Lập trình trang sản phẩm", báo tiến độ 100%.
2. Cửa sổ `quanly` nhận thông báo chờ duyệt và bảng công việc tự cập nhật.
3. Cả hai vào **Trao đổi** và nhắn tin cho nhau.
4. Đóng cửa sổ đang giữ máy chủ: cửa sổ còn lại tự mở máy chủ thay thế rồi kết nối lại.

## Mở bằng IDE

NetBeans, IntelliJ IDEA, Eclipse: mở thư mục này như một dự án Maven (tệp `pom.xml`). Lớp chạy: `vn.qlda.App`.
Không dùng Maven thì chạy `bien-dich.bat` (hoặc `bien-dich.sh`) để biên dịch lại, `kiem-thu.bat`
(hoặc `kiem-thu.sh`) để chạy 44 bài kiểm thử. Sau khi chạy kiểm thử, có thể đo tài nguyên bằng lệnh
(trên Linux, macOS thay dấu `;` bằng `:`):

```
java -cp "build/test;QuanLyDuAn.jar;lib/*;lib-test/*" vn.qlda.net.ResourceBenchmark
```

## Dùng MySQL hoặc MariaDB

1. Chạy `sql/tao_csdl_mysql.sql` bằng tài khoản quản trị của MySQL (XAMPP: dán vào phpMyAdmin, thẻ SQL).
2. Trong `config/app.properties`, thay ba dòng `db.url`, `db.user`, `db.password` theo mẫu có sẵn trong tệp.
3. Chạy lại ứng dụng. Các bảng được tạo tự động.

## Dùng nhiều máy trong mạng nội bộ

1. Cài MySQL ở một máy, cho phép các máy khác kết nối (xem ghi chú trong tệp SQL).
2. Trên **mọi** máy, đặt `db.url` trỏ tới máy cài MySQL và `server.host` là địa chỉ IP của máy đó.
3. Trên máy đó, chạy `java -jar QuanLyDuAn.jar --server`, mở cổng 5599 trong tường lửa.
4. Các máy khác chạy ứng dụng như bình thường.

Kết nối Socket chưa được mã hóa, chỉ nên dùng trong mạng nội bộ tin cậy.

## Cấu trúc mã nguồn

```
src/main/java/vn/qlda
├── App, AppContext   khởi động, nối các thành phần
├── model             thực thể và số liệu báo cáo
├── view              cửa sổ, màn hình, hộp thoại, biểu đồ tự vẽ
├── controller        nhận thao tác từ view, gọi service ở luồng nền
├── service           quy tắc nghiệp vụ, phân quyền, tính lịch
├── dao, dao/jdbc     giao diện DAO và cài đặt bằng JDBC
├── db                bể kết nối, quản lý giao dịch
├── io                tệp sao lưu, xuất CSV và HTML, nhập CSV
├── net               máy chủ, máy trạm và giao thức TCP
├── concurrent        thực thi nền, tác vụ định kỳ
├── event             trục sự kiện (Observer)
└── exception, config, util
```

## Sự cố thường gặp

- **Không mở được ứng dụng**: chạy `java -version`, phải từ 17 trở lên; kiểm tra đường dẫn thư mục không có dấu.
- **Báo lỗi cơ sở dữ liệu lúc khởi động**: kiểm tra ba dòng `db.*` trong `config/app.properties`.
- **"Đang kết nối lại..."**: cổng 5599 bị chương trình khác dùng; đổi `server.port`.
- **Lỗi khác**: xem tệp trong thư mục `logs`.

Giấy phép của các thư viện: xem `THU-VIEN.md`.
