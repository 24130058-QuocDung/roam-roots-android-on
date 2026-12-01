package com.roamroots.app.account.data;

import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

import java.io.Serializable;

/**
 * Thực thể lưu trữ thông tin hồ sơ người dùng cục bộ trong cơ sở dữ liệu Room (chức năng 6, 7).
 * Quá trình xác thực mật khẩu được quản lý bởi Firebase Authentication; bảng này giữ lại
 * khóa chính dạng số nguyên (userId) để liên kết dữ liệu offline với các bảng khác.
 */
// Entity Room ánh xạ tới bảng "users".
// Tạo index UNIQUE trên "email" và "firebaseUid" để đảm bảo không có hai hồ sơ nào trùng email hoặc UID Firebase.
// Implements Serializable để cho phép truyền đối tượng User giữa các màn hình qua Intent.
@Entity(
        tableName = "users",
        indices = {
                @Index(value = "email", unique = true),
                @Index(value = "firebaseUid", unique = true)
        }
)
public class User implements Serializable {
    // Khóa chính tự tăng (bắt đầu từ 1). Các bảng stamps, badges, itineraries tham chiếu cột này
    // để tách biệt dữ liệu theo từng tài khoản cục bộ mà không cần đổi kiểu khóa ngoại sang chuỗi.
    @PrimaryKey(autoGenerate = true)
    private int userId;

    // Mã định danh duy nhất (UID) do Firebase Authentication cấp cho tài khoản, dùng để ánh xạ
    // tài khoản đám mây với hồ sơ cục bộ trên thiết bị.
    private String firebaseUid;

    // Họ tên hiển thị của người dùng.
    private String name;

    // Địa chỉ email đăng nhập (đã được chuẩn hóa về chữ thường).
    private String email;

    // Giữ lại cột này ở dạng chuỗi rỗng để tương thích cấu trúc dữ liệu cũ;
    // ứng dụng không còn lưu bản băm mật khẩu cục bộ vì đã chuyển sang Firebase Authentication.
    private String passwordHash;

    // Trạng thái tài khoản cục bộ (ví dụ: "ACTIVE" mới cho phép truy cập ứng dụng).
    private String status;

    // Số điện thoại liên hệ của người dùng.
    private String phone;

    // Thành phố sinh sống hiện tại.
    private String city;

    /** Đường dẫn tuyệt đối tới tệp ảnh đại diện lưu trong bộ nhớ trong của ứng dụng; rỗng nếu chưa chọn. */
    private String avatarUrl;

    // Danh hiệu du lịch hiển thị trên trang Hồ sơ cá nhân.
    private String travelTitle;

    /**
     * Khởi tạo hồ sơ người dùng mới với các thông tin cơ bản và thiết lập giá trị mặc định
     * cho hồ sơ (thành phố TP. Hồ Chí Minh, danh hiệu "Nhà thám hiểm Sài Gòn", điện thoại và ảnh để trống).
     */
    public User(String name, String email, String passwordHash, String status) {
        this.name = name;
        this.email = email;
        this.passwordHash = passwordHash;
        this.status = status;
        this.phone = "";
        this.city = "TP. Hồ Chí Minh";
        this.avatarUrl = "";
        this.travelTitle = "Nhà thám hiểm Sài Gòn";
    }

    // --- Các phương thức Getter và Setter phục vụ Room và giao diện ---

    public int getUserId() { return userId; }
    public void setUserId(int userId) { this.userId = userId; }

    public String getFirebaseUid() { return firebaseUid; }
    public void setFirebaseUid(String firebaseUid) { this.firebaseUid = firebaseUid; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }

    public String getAvatarUrl() { return avatarUrl; }
    public void setAvatarUrl(String avatarUrl) { this.avatarUrl = avatarUrl; }

    public String getTravelTitle() { return travelTitle; }
    public void setTravelTitle(String travelTitle) { this.travelTitle = travelTitle; }
}