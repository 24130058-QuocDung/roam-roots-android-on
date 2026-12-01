package com.roamroots.app.account.domain;

import android.util.Patterns;

import com.google.android.gms.tasks.Tasks;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.AuthResult;
import com.google.firebase.auth.EmailAuthProvider;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserProfileChangeRequest;
import com.roamroots.app.account.data.User;
import com.roamroots.app.account.data.UserDao;
import com.roamroots.app.db.AppDatabase;

import java.util.Locale;
import java.util.concurrent.ExecutionException;

import javax.inject.Inject;
import javax.inject.Singleton;

/**
 * Nghiệp vụ tài khoản (đăng ký, đăng nhập, đổi mật khẩu, khôi phục mật khẩu, đăng xuất)
 * kết hợp Firebase Authentication và lưu trữ hồ sơ cục bộ trong Room.
 *
 * <p>LƯU Ý QUAN TRỌNG: Mọi phương thức gọi mạng/DB trong lớp này đều dùng {@code Tasks.await(...)}
 * để đồng bộ hóa kết quả bất đồng bộ của Firebase, do đó BẮT BUỘC phải gọi ở luồng nền
 * (ví dụ qua {@code AppExecutors.io()}), không bao giờ gọi trực tiếp trên luồng giao diện (Main Thread).</p>
 *
 * <p>Các lỗi nghiệp vụ và lỗi từ Firebase đều được chuyển đổi thành {@link IllegalArgumentException}
 * kèm thông điệp tiếng Việt để tầng ViewModel/UI hiển thị trực tiếp cho người dùng.</p>
 */
@Singleton
public class AuthService {
    // Độ dài mật khẩu tối thiểu (khớp với quy định của Firebase Authentication); dùng chung cho
    // cả luồng đăng ký và đổi mật khẩu.
    public static final int MIN_PASSWORD_LENGTH = 6;

    // DAO thao tác với bảng users trong Room (lưu hồ sơ cục bộ gắn với userId số nguyên).
    private final UserDao userDao;
    // Đối tượng trung tâm của Firebase Authentication để xác thực người dùng trên đám mây.
    private final FirebaseAuth firebaseAuth;

    // Hilt khởi tạo singleton này và tiêm AppDatabase để lấy UserDao.
    @Inject
    public AuthService(AppDatabase db) {
        this.userDao = db.userDao();
        this.firebaseAuth = FirebaseAuth.getInstance();
    }

    /**
     * Chuẩn hóa địa chỉ email: cắt khoảng trắng hai đầu và chuyển toàn bộ về chữ thường
     * (dùng {@link Locale#ROOT} để tránh lỗi chuyển đổi ký tự ở một số ngôn ngữ hệ thống).
     * Trả về chuỗi rỗng nếu đầu vào là {@code null}.
     */
    public static String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    /**
     * Đăng ký tài khoản mới trên Firebase Authentication và tạo bản ghi hồ sơ tương ứng trong Room.
     *
     * <p>Luồng thực hiện: kiểm tra hợp lệ đầu vào -> tạo tài khoản trên Firebase -> cập nhật tên
     * hiển thị (displayName) lên Firebase -> lưu/cập nhật hồ sơ vào bảng {@code users} của Room
     * -> đăng xuất khỏi Firebase để người dùng chủ động đăng nhập lại ở màn Login.</p>
     */
    public void register(String name, String email, String password) {
        // Cắt khoảng trắng thừa của họ tên và chuẩn hóa email trước khi kiểm tra.
        String cleanName = name == null ? "" : name.trim();
        String cleanEmail = normalizeEmail(email);

        // Kiểm tra dữ liệu đầu vào cơ bản trước khi gửi yêu cầu lên mạng.
        if (cleanName.isEmpty()) {
            throw new IllegalArgumentException("Vui lòng nhập họ tên.");
        }
        if (!Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
            throw new IllegalArgumentException("Email không đúng định dạng.");
        }
        if (password == null || password.length() < MIN_PASSWORD_LENGTH) {
            throw new IllegalArgumentException("Mật khẩu tối thiểu " + MIN_PASSWORD_LENGTH + " ký tự.");
        }

        try {
            // 1. Tạo tài khoản mới trên Firebase Authentication (chờ đồng bộ trên luồng nền).
            AuthResult authResult = Tasks.await(
                    firebaseAuth.createUserWithEmailAndPassword(cleanEmail, password)
            );
            FirebaseUser fbUser = authResult.getUser();
            if (fbUser == null) {
                throw new IllegalArgumentException("Đăng ký thất bại. Vui lòng thử lại.");
            }

            // 2. Cập nhật tên hiển thị (displayName) lên hồ sơ Firebase để đồng bộ khi đăng nhập ở máy khác.
            UserProfileChangeRequest profileUpdates = new UserProfileChangeRequest.Builder()
                    .setDisplayName(cleanName)
                    .build();
            Tasks.await(fbUser.updateProfile(profileUpdates));

            // 3. Lưu hoặc cập nhật hồ sơ cục bộ trong Room (không lưu mật khẩu vì Firebase đã quản lý).
            User localUser = userDao.findByEmail(cleanEmail);
            if (localUser == null) {
                localUser = new User(cleanName, cleanEmail, "", "ACTIVE");
                localUser.setFirebaseUid(fbUser.getUid());
                if (userDao.insert(localUser) <= 0) {
                    throw new IllegalArgumentException("Lưu hồ sơ cục bộ thất bại.");
                }
            } else {
                // Trường hợp email đã từng tồn tại cục bộ từ trước: gắn thêm firebaseUid và cập nhật tên.
                localUser.setFirebaseUid(fbUser.getUid());
                localUser.setName(cleanName);
                userDao.update(localUser);
            }

            // 4. Đăng xuất phiên tạm vừa tạo sau khi đăng ký để giữ đúng luồng chuyển về màn Login của app.
            firebaseAuth.signOut();
        } catch (ExecutionException e) {
            // Bóc tách nguyên nhân gốc (cause) từ Task của Firebase và chuyển thành thông báo tiếng Việt.
            throw mapFirebaseException(e.getCause(), "Đăng ký thất bại. Vui lòng thử lại.");
        } catch (InterruptedException e) {
            // Khôi phục cờ ngắt của luồng nếu tác vụ bị hủy giữa chừng.
            Thread.currentThread().interrupt();
            throw new IllegalArgumentException("Thao tác bị gián đoạn.");
        }
    }

    /**
     * Đăng nhập bằng email và mật khẩu qua Firebase Authentication, đồng thời ánh xạ sang hồ sơ
     * cục bộ ({@link User}) trong Room để lấy {@code userId} dạng số nguyên.
     *
     * @return đối tượng {@link User} cục bộ đã được xác thực và đồng bộ {@code firebaseUid}.
     */
    public User login(String email, String password) {
        String cleanEmail = normalizeEmail(email);
        if (cleanEmail.isEmpty() || password == null || password.isEmpty()) {
            throw new IllegalArgumentException("Vui lòng nhập đầy đủ email và mật khẩu.");
        }

        try {
            // 1. Xác thực email và mật khẩu trên máy chủ Firebase.
            AuthResult authResult = Tasks.await(
                    firebaseAuth.signInWithEmailAndPassword(cleanEmail, password)
            );
            FirebaseUser fbUser = authResult.getUser();
            if (fbUser == null) {
                throw new IllegalArgumentException("Đăng nhập thất bại. Vui lòng thử lại.");
            }

            // 2. Tra cứu hồ sơ cục bộ trong Room: ưu tiên theo firebaseUid, nếu chưa có thì tìm theo email.
            User localUser = userDao.findByFirebaseUid(fbUser.getUid());
            if (localUser == null) {
                localUser = userDao.findByEmail(cleanEmail);
            }

            if (localUser == null) {
                // Trường hợp người dùng đăng nhập trên thiết bị mới (Room chưa có dữ liệu tài khoản này):
                // tự động khởi tạo bản ghi hồ sơ cục bộ từ thông tin Firebase để cấp userId số nguyên.
                String displayName = fbUser.getDisplayName();
                if (displayName == null || displayName.trim().isEmpty()) {
                    // Dự phòng nếu tài khoản trên Firebase chưa có displayName: lấy phần tên trước dấu '@'.
                    displayName = cleanEmail.substring(0, cleanEmail.indexOf('@'));
                }
                localUser = new User(displayName, cleanEmail, "", "ACTIVE");
                localUser.setFirebaseUid(fbUser.getUid());
                long newId = userDao.insert(localUser);
                localUser.setUserId((int) newId);
            } else {
                // Kiểm tra trạng thái hoạt động của tài khoản cục bộ trước khi cho phép vào ứng dụng.
                if (!"ACTIVE".equals(localUser.getStatus())) {
                    firebaseAuth.signOut();
                    throw new IllegalArgumentException("Tài khoản đã bị khóa hoặc chưa kích hoạt.");
                }
                // Bổ sung hoặc cập nhật firebaseUid nếu bản ghi cũ trong Room chưa liên kết UID.
                if (localUser.getFirebaseUid() == null || !localUser.getFirebaseUid().equals(fbUser.getUid())) {
                    localUser.setFirebaseUid(fbUser.getUid());
                    userDao.update(localUser);
                }
            }
            return localUser;
        } catch (ExecutionException e) {
            throw mapFirebaseException(e.getCause(), "Email hoặc mật khẩu không chính xác.");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalArgumentException("Thao tác bị gián đoạn.");
        }
    }

    /**
     * Kiểm tra phiên đăng nhập hiện tại còn hợp lệ hay không: yêu cầu hồ sơ phải tồn tại
     * trong Room VÀ phiên {@link FirebaseAuth} trên thiết bị vẫn còn người dùng đăng nhập.
     * GỌI Ở LUỒNG NỀN.
     */
    public boolean userExists(int userId) {
        return userDao.findById(userId) != null && firebaseAuth.getCurrentUser() != null;
    }

    /**
     * Đổi mật khẩu tài khoản hiện tại trên Firebase Authentication.
     * Firebase yêu cầu xác thực lại (re-authenticate) bằng mật khẩu cũ trước khi cho phép đổi
     * mật khẩu mới nhằm tránh trường hợp người lạ cầm máy đổi trộm.
     */
    public void changePassword(int userId, String currentPassword, String newPassword) {
        User localUser = userDao.findById(userId);
        FirebaseUser fbUser = firebaseAuth.getCurrentUser();
        if (localUser == null || fbUser == null || fbUser.getEmail() == null) {
            throw new IllegalArgumentException("Phiên đăng nhập hết hạn. Vui lòng đăng nhập lại.");
        }

        try {
            // Bước 1: Tạo chứng chỉ từ email hiện tại + mật khẩu cũ và yêu cầu Firebase xác thực lại.
            AuthCredential credential = EmailAuthProvider.getCredential(fbUser.getEmail(), currentPassword);
            Tasks.await(fbUser.reauthenticate(credential));

            // Bước 2: Sau khi xác thực lại thành công, tiến hành cập nhật mật khẩu mới trên Firebase.
            Tasks.await(fbUser.updatePassword(newPassword));
        } catch (ExecutionException e) {
            Throwable cause = e.getCause();
            // Bắt riêng lỗi sai mật khẩu hiện tại để trả về thông báo rõ ràng hơn thông báo đăng nhập chung.
            if (cause instanceof FirebaseAuthException) {
                String code = ((FirebaseAuthException) cause).getErrorCode();
                if ("ERROR_WRONG_PASSWORD".equals(code) || "ERROR_INVALID_CREDENTIAL".equals(code)) {
                    throw new IllegalArgumentException("Mật khẩu hiện tại không chính xác!");
                }
            }
            throw mapFirebaseException(cause, "Không thể đổi mật khẩu. Vui lòng thử lại.");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalArgumentException("Thao tác bị gián đoạn.");
        }
    }

    /**
     * Gửi email chứa liên kết đặt lại mật khẩu thông qua dịch vụ của Firebase Authentication.
     * GỌI Ở LUỒNG NỀN.
     */
    public void sendPasswordResetEmail(String email) {
        String cleanEmail = normalizeEmail(email);
        if (!Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
            throw new IllegalArgumentException("Vui lòng nhập email hợp lệ để khôi phục mật khẩu.");
        }
        try {
            Tasks.await(firebaseAuth.sendPasswordResetEmail(cleanEmail));
        } catch (ExecutionException e) {
            throw mapFirebaseException(e.getCause(), "Không thể gửi email đặt lại mật khẩu.");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalArgumentException("Thao tác bị gián đoạn.");
        }
    }

    /**
     * Đăng xuất khỏi phiên Firebase Authentication hiện tại trên thiết bị.
     */
    public void signOut() {
        firebaseAuth.signOut();
    }

    /**
     * Chuyển đổi các ngoại lệ kỹ thuật của Firebase ({@link FirebaseNetworkException},
     * {@link FirebaseAuthException}) sang {@link IllegalArgumentException} với thông báo tiếng Việt
     * dễ hiểu cho người dùng cuối.
     */
    private IllegalArgumentException mapFirebaseException(Throwable cause, String fallbackMsg) {
        if (cause instanceof FirebaseNetworkException) {
            return new IllegalArgumentException("Không có kết nối mạng. Vui lòng kiểm tra Internet.");
        }
        if (cause instanceof FirebaseAuthException) {
            String code = ((FirebaseAuthException) cause).getErrorCode();
            switch (code) {
                case "ERROR_EMAIL_ALREADY_IN_USE":
                    return new IllegalArgumentException("Email đã tồn tại. Vui lòng sử dụng email khác.");
                case "ERROR_WEAK_PASSWORD":
                    return new IllegalArgumentException("Mật khẩu quá yếu (tối thiểu 6 ký tự).");
                case "ERROR_INVALID_EMAIL":
                    return new IllegalArgumentException("Email không đúng định dạng.");
                case "ERROR_USER_NOT_FOUND":
                case "ERROR_WRONG_PASSWORD":
                case "ERROR_INVALID_CREDENTIAL":
                    // Gộp chung thông báo để tránh kẻ xấu dò tìm email nào đã đăng ký trong hệ thống.
                    return new IllegalArgumentException("Email hoặc mật khẩu không chính xác.");
                case "ERROR_USER_DISABLED":
                    return new IllegalArgumentException("Tài khoản đã bị vô hiệu hóa.");
                case "ERROR_TOO_MANY_REQUESTS":
                    return new IllegalArgumentException("Thao tác quá nhiều lần. Vui lòng thử lại sau ít phút.");
            }
        }
        return new IllegalArgumentException(fallbackMsg);
    }
}