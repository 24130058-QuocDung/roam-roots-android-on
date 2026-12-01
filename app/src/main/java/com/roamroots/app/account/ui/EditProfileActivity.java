package com.roamroots.app.account.ui;

import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import com.roamroots.app.R;
import com.roamroots.app.account.data.User;
import com.roamroots.app.account.viewmodel.AuthResult;
import com.roamroots.app.account.viewmodel.EditProfileViewModel;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

import dagger.hilt.android.AndroidEntryPoint;

/** Sửa hồ sơ: họ tên, số điện thoại, email, thành phố và ảnh đại diện (thư viện hoặc chụp mới). */
// Luồng chạy: mở màn -> nhờ ViewModel tải hồ sơ -> điền vào các ô -> người dùng sửa (có thể đổi ảnh) ->
// bấm Lưu -> ViewModel kiểm tra và ghi DB -> đóng màn.
@AndroidEntryPoint
public class EditProfileActivity extends AppCompatActivity {
    // ViewModel lo đọc/ghi hồ sơ và chép ảnh.
    private EditProfileViewModel viewModel;
    // Ảnh đại diện đang hiển thị.
    private ImageView ivEditAvatar;
    // Ô họ tên.
    private EditText etFullName;
    // Ô số điện thoại.
    private EditText etPhone;
    // Ô email (sẽ được kiểm tra định dạng và trùng lặp khi lưu).
    private EditText etEmail;
    // Ô thành phố.
    private EditText etCity;
    // Nút Lưu thay đổi; khóa cho tới khi tải xong hồ sơ để không lưu nhầm dữ liệu rỗng.
    private View btnSubmit;

    /** Hồ sơ đang sửa; null cho tới khi tải xong. */
    private User currentUser;

    // Bộ mở thư viện ảnh (chọn tệp ảnh). Kết quả trả về là Uri của ảnh, hoặc null nếu người dùng hủy.
    private final ActivityResultLauncher<String> pickImageLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), this::handleImageUri);

    // Bộ mở camera chụp ảnh xem trước. Kết quả là Bitmap nhỏ, hoặc null nếu hủy.
    private final ActivityResultLauncher<Void> takePhotoLauncher =
            registerForActivityResult(new ActivityResultContracts.TakePicturePreview(), this::handlePhoto);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Nạp layout.
        setContentView(R.layout.activity_edit_profile);
        // Nút quay lại (có thể không có trong một số layout nên kiểm tra null).
        View back = findViewById(R.id.btnBack);
        if (back != null) back.setOnClickListener(v -> finish());

        // Tìm các View nhập liệu một lần rồi giữ vào field.
        ivEditAvatar = findViewById(R.id.ivEditAvatar);
        etFullName = findViewById(R.id.etEditFullName);
        etPhone = findViewById(R.id.etEditPhone);
        etEmail = findViewById(R.id.etEditEmail);
        etCity = findViewById(R.id.etEditCity);
        btnSubmit = findViewById(R.id.btnSubmitProfile);
        // Khóa nút Lưu cho tới khi hồ sơ tải xong.
        btnSubmit.setEnabled(false);

        // Lấy ViewModel.
        viewModel = new ViewModelProvider(this).get(EditProfileViewModel.class);
        // Thông báo nhẹ từ ViewModel (ví dụ không lưu được ảnh) hiện bằng Toast.
        viewModel.getMessage().observe(this, event -> {
            String msg = event == null ? null : event.getContentIfNotHandled();
            if (msg != null) toast(msg);
        });
        // Ảnh đã được chép xong vào bộ nhớ trong: gán đường dẫn vào currentUser (CHƯA ghi DB), hiển thị
        // ngay và nhắc người dùng bấm Lưu để áp dụng.
        viewModel.getAvatarPath().observe(this, event -> {
            String path = event == null ? null : event.getContentIfNotHandled();
            if (path != null && currentUser != null) {
                currentUser.setAvatarUrl(path);
                // Hiển thị ảnh đại diện hiện tại.
                AvatarLoader.load(this, ivEditAvatar, path);
                toast("Đã chọn ảnh đại diện. Bấm \"Lưu thay đổi\" để áp dụng.");
            }
        });
        // Kết quả bấm Lưu.
        viewModel.getSaveResult().observe(this, event -> {
            AuthResult result = event == null ? null : event.getContentIfNotHandled();
            if (result == null) return;
            switch (result.status) {
                // Đang lưu: khóa nút.
                case LOADING:
                    btnSubmit.setEnabled(false);
                    break;
                // Lưu xong: báo Toast rồi đóng màn, Hồ sơ phía sau tự cập nhật nhờ LiveData.
                case SUCCESS:
                    toast(result.message);
                    finish();
                    break;
                // Lỗi (email sai/trùng, tên rỗng...): mở lại nút để sửa và gửi lại.
                case ERROR:
                    // Hồ sơ đã sẵn sàng: cho phép bấm Lưu.
                    btnSubmit.setEnabled(true);
                    toast(result.message);
                    break;
            }
        });

        // Dùng lại hồ sơ đã tải nếu Activity bị tạo lại (xoay màn hình): tránh ghi đè chữ người dùng đang gõ.
        // Tải hồ sơ ở luồng nền; callback chạy lại ở luồng chính.
        viewModel.loadCurrentUser(user -> {
            // Callback có thể đến muộn sau khi màn đã đóng: bỏ qua để không đụng vào View đã hủy.
            if (isFinishing() || isDestroyed()) return;
            // Tài khoản không còn (hiếm gặp): báo và đóng màn.
            if (user == null) {
                toast("Không tìm thấy tài khoản. Vui lòng đăng nhập lại.");
                finish();
                return;
            }
            // Giữ đối tượng hồ sơ để sửa tại chỗ rồi gửi lại khi Lưu.
            currentUser = user;
            // Chỉ điền chữ vào ô khi mở lần đầu. Nếu màn bị tạo lại (xoay màn hình) thì Android đã tự
            // khôi phục chữ người dùng đang gõ, điền đè sẽ làm mất chữ đó.
            if (savedInstanceState == null) {
                etFullName.setText(user.getName());
                etPhone.setText(user.getPhone());
                etEmail.setText(user.getEmail());
                etCity.setText(user.getCity());
            }
            AvatarLoader.load(this, ivEditAvatar, user.getAvatarUrl());
            btnSubmit.setEnabled(true);
        });

        // Nút "Chọn ảnh": mở thư viện, lọc các tệp ảnh (image/*).
        findViewById(R.id.btnSelectAvatar).setOnClickListener(v -> pickImageLauncher.launch("image/*"));
        // Nút "Chụp ảnh": mở camera.
        findViewById(R.id.btnCapturePhoto).setOnClickListener(v -> takePhotoLauncher.launch(null));
        // Nút Lưu: gom dữ liệu từ các ô rồi gửi cho ViewModel.
        btnSubmit.setOnClickListener(v -> submitProfile());
    }

    /**
     * Xử lý ảnh chọn từ thư viện. @param uri vị trí ảnh, null nếu người dùng hủy chọn.
     */
    private void handleImageUri(Uri uri) {
        // Hủy chọn: không làm gì.
        if (uri == null) return;
        try {
            // Mở luồng đọc ảnh rồi nhờ ViewModel chép vào bộ nhớ trong của app (ở luồng nền).
            viewModel.saveAvatar(getContentResolver().openInputStream(uri));
        } catch (Exception e) {
            // Không mở được tệp (mất quyền, tệp đã bị xóa...): báo lỗi nhẹ.
            toast("Không đọc được ảnh từ thư viện");
        }
    }

    /** Xử lý ảnh vừa chụp. @param bitmap ảnh xem trước từ camera, null nếu hủy. */
    private void handlePhoto(Bitmap bitmap) {
        if (bitmap == null) return;
        // Nén Bitmap thành JPEG chất lượng 85 vào bộ nhớ tạm (try-with-resources tự đóng luồng).
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out);
            // Gửi dữ liệu JPEG cho ViewModel theo cùng đường như ảnh chọn từ thư viện.
            viewModel.saveAvatar(new ByteArrayInputStream(out.toByteArray()));
        } catch (IOException e) {
            toast("Lỗi lưu ảnh chụp");
        }
    }

    /** Đọc chữ từ các ô vào currentUser rồi nhờ ViewModel kiểm tra và lưu. */
    private void submitProfile() {
        // Hồ sơ chưa tải xong thì chưa có gì để lưu.
        if (currentUser == null) return;
        // Cập nhật từng trường. Điện thoại và thành phố được trim; tên và email để ViewModel chuẩn
        // hóa/kiểm tra.
        currentUser.setName(etFullName.getText().toString());
        currentUser.setPhone(etPhone.getText().toString().trim());
        currentUser.setEmail(etEmail.getText().toString());
        currentUser.setCity(etCity.getText().toString().trim());
        viewModel.saveProfile(currentUser);
    }

    // Hàm tiện ích hiện Toast ngắn.
    private void toast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
    }
}
