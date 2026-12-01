package com.roamroots.app.planner.presentation;

import android.Manifest;
import android.content.pm.PackageManager;
import android.location.Location;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.content.ContextCompat;
import androidx.core.util.Pair;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.material.datepicker.CalendarConstraints;
import com.google.android.material.datepicker.DateValidatorPointForward;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.roamroots.app.R;
import com.roamroots.app.databinding.FragmentPlannerBinding;
import com.roamroots.app.planner.domain.model.FormInput;
import com.roamroots.app.planner.domain.model.TravelStyle;

import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

import dagger.hilt.android.AndroidEntryPoint;

import com.roamroots.app.MainActivity;
import com.roamroots.app.mascot.presentation.MascotOverlay;

// Màn nhập yêu cầu chuyến đi. Người dùng chọn 5 thứ (khu vực, ngày, số người, ngân sách, phong cách)
// bằng hộp thoại; bấm "Tạo lịch trình" thì dữ liệu được gom vào FormInput và giao cho PlannerViewModel
// kiểm tra + tạo lịch trình.
// Khi xong, các phương án NHÁP hiện ở "Các lựa chọn lịch trình" bên dưới; người dùng bấm một thẻ để xem
// trước và chỉ khi chọn ở màn kết quả thì lịch trình mới được lưu.
@AndroidEntryPoint
@SuppressWarnings("SpellCheckingInspection")
public class PlannerFragment extends Fragment {

    // ---- Danh sách lựa chọn cho các dropdown ----
    // Id khu vực PHẢI trùng zoneId trong assets/catalog/places_hcm.json.
    // Mã bốn khu vực cố định, dùng gửi cho nghiệp vụ.
    private static final String[] ZONE_IDS = {"trung-tam", "cho-lon", "binh-thanh", "thu-duc"};
    // Tên hiển thị của từng khu, cùng thứ tự với ZONE_IDS.
    private static final String[] ZONE_LABELS = {
            "Trung tâm (Quận 1, Quận 3)", "Chợ Lớn (Quận 5, Quận 6)", "Bình Thạnh",
            "Thủ Đức (Quận 2, Quận 9)"};
    // Tọa độ tâm gần đúng của từng khu, dùng để đoán khu gần vị trí người dùng nhất.
    // Thứ tự phải khớp ZONE_IDS. Thay bằng tâm polygon thật khi có zones_hcm.geojson.
    // Vĩ độ tâm của từng khu (cùng thứ tự ZONE_IDS).
    private static final double[] ZONE_LAT = {10.7769, 10.7500, 10.8100, 10.8231};
    // Kinh độ tâm của từng khu.
    private static final double[] ZONE_LNG = {106.7009, 106.6600, 106.7090, 106.7800};
    // Xa khu gần nhất hơn mức này coi như người dùng đang ở ngoài TP.HCM (mét).
    // Ngưỡng 25 km: xa mọi khu hơn mức này thì coi như ở ngoài TP.HCM.
    private static final float MAX_DISTANCE_TO_ZONE_M = 25_000f;

    // Các lựa chọn số người trong hộp thoại.
    private static final int[] TRAVELER_OPTIONS = {1, 2, 3, 4, 5, 6, 8, 10};

    // Các mức ngân sách (VNĐ) trong hộp thoại: từ 500 nghìn đến 10 triệu.
    private static final long[] BUDGET_OPTIONS = {
            500_000L, 1_000_000L, 2_000_000L, 3_000_000L, 5_000_000L, 10_000_000L};

    // Các phong cách chuyến đi; cùng thứ tự với STYLE_LABELS.
    private static final TravelStyle[] STYLE_OPTIONS = {
            TravelStyle.TIET_KIEM, TravelStyle.CAN_BANG, TravelStyle.AM_THUC, TravelStyle.NGHI_DUONG};
    // Tên hiển thị của từng phong cách.
    private static final String[] STYLE_LABELS = {
            "Tiết kiệm", "Cân bằng", "Văn hóa – Ẩm thực", "Nghỉ dưỡng"};

    // ---- Giá trị đang chọn ----
    // ViewBinding; đặt null ở onDestroyView.
    private FragmentPlannerBinding binding;
    // ViewModel xử lý nghiệp vụ tạo lịch trình.
    private PlannerViewModel viewModel;
    // Ngày đi (mili giây UTC từ bộ chọn ngày); null = chưa chọn.
    private Long startEpochMilli = null;
    // Ngày về; null = chưa chọn.
    private Long endEpochMilli = null;
    // Khu nào đang được chọn (song song với ZONE_IDS). Mặc định chọn khu trung tâm.
    private final boolean[] zoneChecked = {true, false, false, false}; // mặc định: Khu trung tâm
    // Số người, mặc định 2.
    private int travelers = 2;
    // Ngân sách, mặc định 2 triệu.
    private long budget = 2_000_000L;
    // Phong cách, mặc định cân bằng.
    private TravelStyle style = TravelStyle.CAN_BANG;
    // Adapter của các thẻ phương án bên dưới form.
    private ItineraryCardAdapter suggestionAdapter;
    // true nếu khu đang chọn do app tự xác định bằng GPS (để hiện chữ "Vị trí hiện tại: ...").
    private boolean zoneFromGps = false;
    // Client lấy vị trí hiện tại.
    private FusedLocationProviderClient locationClient;

    // Xin quyền vị trí cho nút "Vị trí hiện tại". Được cấp thì xác định khu, bị từ chối thì báo và để
    // người dùng chọn tay.
    private final ActivityResultLauncher<String[]> locationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> {
                boolean granted = Boolean.TRUE.equals(result.get(Manifest.permission.ACCESS_FINE_LOCATION))
                        || Boolean.TRUE.equals(result.get(Manifest.permission.ACCESS_COARSE_LOCATION));
                if (granted) {
                    detectCurrentZone();
                } else {
                    toast("Chưa được cấp quyền vị trí. Bạn hãy chọn khu vực thủ công nhé.");
                }
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentPlannerBinding.inflate(inflater, container, false);
        // Trả về View gốc của layout.
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        // Lấy ViewModel.
        viewModel = new ViewModelProvider(this).get(PlannerViewModel.class);
        // Khởi tạo client vị trí.
        locationClient = LocationServices.getFusedLocationProviderClient(requireActivity());

        // Dựng phần "Các lựa chọn lịch trình".
        setupSuggestions(view);
        // Điền biểu tượng và nhãn cố định của 5 hàng.
        bindStaticRows();
        // Hiện giá trị mặc định của từng hàng.
        refreshAllValues();
        // Gắn sự kiện bấm.
        setupInputListeners();
        // Quan sát trạng thái và sự kiện điều hướng từ ViewModel.
        observeViewModel(view);
    }

    // ---- "Các lựa chọn lịch trình": các phương án NHÁP vừa tạo (chưa lưu) ----

    /**
     * Hiện các phương án nháp; bấm thẻ thì mở màn kết quả ở chế độ xem trước.
     */
    private void setupSuggestions(View view) {
        // Thẻ phương án nháp (savedList = false); bấm thì gửi mã nháp sang màn kết quả.
        suggestionAdapter = new ItineraryCardAdapter(0, false, item -> {
            Bundle args = new Bundle();
            args.putString("itineraryId", item.getId());
            Navigation.findNavController(view).navigate(R.id.action_planner_to_result, args);
        });
        // Gắn adapter vào danh sách.
        binding.rvSuggestions.setAdapter(suggestionAdapter);
        // Nháp đổi (tạo mới, hoặc đã chọn xong và bị xóa) thì cập nhật.
        viewModel.getDraftCards().observe(getViewLifecycleOwner(), cards -> {
            if (cards == null || binding == null) return;
            // Chưa có phương án nào thì hiện dòng thông báo thay vì danh sách.
            boolean empty = cards.isEmpty();
            binding.tvSuggestionsEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
            binding.rvSuggestions.setVisibility(empty ? View.GONE : View.VISIBLE);
            suggestionAdapter.submit(cards);
        });
    }

    // ---- Nhãn + icon cố định của 5 hàng ----

    /**
     * Điền biểu tượng và nhãn cho 5 hàng (chỉ làm một lần).
     */
    private void bindStaticRows() {
        bindRow(binding.inputZone.ivIcon, binding.inputZone.tvLabel,
                R.drawable.ic_rr_pin_teal, "Khu vực");
        bindRow(binding.inputDates.ivIcon, binding.inputDates.tvLabel,
                R.drawable.ic_rr_calendar, "Ngày đi – Ngày về");
        bindRow(binding.inputTravelers.ivIcon, binding.inputTravelers.tvLabel,
                R.drawable.ic_rr_people, "Số người");
        bindRow(binding.inputBudget.ivIcon, binding.inputBudget.tvLabel,
                R.drawable.ic_rr_wallet, "Ngân sách");
        bindRow(binding.inputStyle.ivIcon, binding.inputStyle.tvLabel,
                R.drawable.ic_rr_star_teal, "Phong cách");
    }

    /**
     * @param icon    ImageView biểu tượng
     * @param label   TextView nhãn
     * @param iconRes mã tài nguyên biểu tượng
     * @param text    chữ nhãn
     */
    private void bindRow(ImageView icon, TextView label, int iconRes, String text) {
        icon.setImageResource(iconRes);
        label.setText(text);
    }

    // ---- Cập nhật chữ giá trị hiển thị ----

    /**
     * Cập nhật chữ giá trị ở cả 5 hàng theo trạng thái hiện tại.
     */
    private void refreshAllValues() {
        refreshZoneValue();
        refreshDateValue();
        binding.inputTravelers.tvValue.setText(travelers + " người");
        binding.inputBudget.tvValue.setText(formatMoney(budget));
        binding.inputStyle.tvValue.setText(styleLabel(style));
    }

    /**
     * Hiện tên các khu đang chọn; không chọn khu nào thì nhắc "Chọn khu vực"; nếu do GPS thì thêm tiền
     * tố.
     */
    private void refreshZoneValue() {
        // Gom tên các khu đã tích.
        List<String> names = new ArrayList<>();
        for (int i = 0; i < ZONE_LABELS.length; i++) {
            if (zoneChecked[i]) names.add(ZONE_LABELS[i]);
        }
        // Chưa chọn thì hiện lời nhắc, ngược lại nối các tên bằng dấu phẩy.
        String text = names.isEmpty() ? "Chọn khu vực" : join(names);
        // Khu do GPS xác định thì ghi rõ nguồn để người dùng biết.
        if (zoneFromGps && !names.isEmpty()) text = "Vị trí hiện tại: " + text;
        binding.inputZone.tvValue.setText(text);
    }

    /**
     * Hiện "dd/MM/yyyy – dd/MM/yyyy" hoặc "Chọn ngày" nếu chưa chọn.
     */
    private void refreshDateValue() {
        if (startEpochMilli == null || endEpochMilli == null) {
            binding.inputDates.tvValue.setText("Chọn ngày");
            return;
        }
        // Định dạng ngày theo ngôn ngữ máy.
        SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
        // Đặt UTC vì bộ chọn ngày trả mốc nửa đêm UTC; dùng múi giờ máy sẽ bị lệch sang ngày hôm trước
        // ở nơi múi giờ âm.
        sdf.setTimeZone(TimeZone.getTimeZone("UTC")); // MaterialDatePicker trả mốc UTC
        binding.inputDates.tvValue.setText(
                sdf.format(new Date(startEpochMilli)) + " – " + sdf.format(new Date(endEpochMilli)));
    }

    // ---- Gắn sự kiện bấm ----

    /**
     * Gắn sự kiện: bấm mỗi hàng thì mở hộp thoại tương ứng; nút tạo gọi ViewModel; nút hủy dừng việc
     * đang chạy.
     */
    private void setupInputListeners() {
        binding.inputZone.getRoot().setOnClickListener(v -> showZoneDialog());
        binding.inputDates.getRoot().setOnClickListener(v -> showDateRangePicker());
        binding.inputTravelers.getRoot().setOnClickListener(v -> showTravelersDialog());
        binding.inputBudget.getRoot().setOnClickListener(v -> showBudgetDialog());
        binding.inputStyle.getRoot().setOnClickListener(v -> showStyleDialog());

        // Bấm tạo: gom dữ liệu form (collectFormInput) rồi giao cho ViewModel kiểm tra và tạo.
        binding.btnGenerate.setOnClickListener(v -> viewModel.onGenerateClicked(collectFormInput()));
        binding.btnCancelLoading.setOnClickListener(v -> viewModel.cancel());
    }

    /**
     * Khu vực: chọn tay (nhiều khu) hoặc bấm "Vị trí hiện tại" để app tự xác định.
     */
    // Bước: sao chép trạng thái hiện tại vào mảng tạm. Người dùng tích chọn trên mảng tạm; chỉ khi bấm
    // "Xong" mới ghi vào zoneChecked, bấm "Hủy" thì không thay đổi gì.
    private void showZoneDialog() {
        // Mảng tạm chứa lựa chọn trong lúc hộp thoại mở.
        final boolean[] temp = zoneChecked.clone();
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Bạn muốn đi khu nào?")
                .setMultiChoiceItems(ZONE_LABELS, temp, (d, which, isChecked) -> temp[which] = isChecked)
                .setPositiveButton("Xong", (d, w) -> {
                    // Có tích ít nhất một khu không.
                    boolean any = false;
                    for (boolean b : temp) any |= b;
                    // Không tích khu nào: báo lỗi và thoát, lựa chọn cũ của màn hình không bị thay đổi
                    // (hộp thoại vẫn đóng).
                    if (!any) {
                        toast("Hãy chọn ít nhất một khu vực");
                        return;
                    }
                    // Xác nhận: ghi lựa chọn mới vào trạng thái thật.
                    System.arraycopy(temp, 0, zoneChecked, 0, temp.length);
                    // Người dùng chọn tay nên không còn là khu do GPS.
                    zoneFromGps = false;
                    refreshZoneValue();
                })
                // Nút giữa: tự xác định khu từ vị trí hiện tại.
                .setNeutralButton("📍 Vị trí hiện tại", (d, w) -> requestLocationAndDetect())
                .setNegativeButton("Hủy", null)
                .show();
    }

    /**
     * Có ít nhất một quyền vị trí (chính xác hoặc xấp xỉ).
     */
    private boolean hasLocationPermission() {
        return ContextCompat.checkSelfPermission(requireContext(),
                Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                || ContextCompat.checkSelfPermission(requireContext(),
                Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    /**
     * Có quyền rồi thì xác định khu ngay, chưa có thì xin quyền (kết quả xử lý ở
     * locationPermissionLauncher).
     */
    private void requestLocationAndDetect() {
        if (hasLocationPermission()) {
            detectCurrentZone();
        } else {
            locationPermissionLauncher.launch(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION});
        }
    }

    /**
     * Lấy vị trí hiện tại, đổi thành khu gần nhất. Lỗi thì giữ lựa chọn cũ và báo người dùng.
     */
    // Quy trình: lấy vị trí hiện tại (cân bằng giữa pin và độ chính xác) -> tìm khu có tâm gần nhất ->
    // chọn khu đó.
    @SuppressWarnings("MissingPermission")
    private void detectCurrentZone() {
        // Không có quyền thì không gọi (tránh SecurityException).
        if (!hasLocationPermission()) return;
        // Báo người dùng chờ vì việc này mất vài giây.
        toast("Đang xác định vị trí của bạn...");
        // Truy vấn bất đồng bộ.
        locationClient.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, null)
                .addOnSuccessListener(location -> {
                    // Màn hình đã đóng trước khi có kết quả.
                    if (binding == null) return; // màn hình đã đóng
                    // Không lấy được vị trí (GPS tắt...): hướng dẫn chọn tay.
                    if (location == null) {
                        toast("Không lấy được vị trí. Hãy bật GPS hoặc chọn khu vực thủ công.");
                        return;
                    }
                    // Có vị trí: tìm khu gần nhất.
                    applyDetectedLocation(location);
                })
                // Lỗi hệ thống khi lấy vị trí: báo tương tự.
                .addOnFailureListener(e -> {
                    if (binding != null) {
                        toast("Không lấy được vị trí. Hãy bật GPS hoặc chọn khu vực thủ công.");
                    }
                });
    }

    /**
     * Chọn khu có tâm gần vị trí người dùng nhất; xa quá 25 km thì coi như ngoài TP.HCM và không đổi
     * lựa chọn.
     */
    private void applyDetectedLocation(Location location) {
        // Chỉ số khu gần nhất.
        int nearest = 0;
        // Khoảng cách nhỏ nhất đã gặp, bắt đầu bằng giá trị lớn nhất để khu đầu tiên luôn nhỏ hơn.
        float best = Float.MAX_VALUE;
        // Mảng nhận kết quả của distanceBetween (khoảng cách mét ở phần tử 0).
        float[] result = new float[1];
        for (int i = 0; i < ZONE_IDS.length; i++) {
            // Tính khoảng cách từ người dùng tới tâm khu i.
            Location.distanceBetween(location.getLatitude(), location.getLongitude(),
                    ZONE_LAT[i], ZONE_LNG[i], result);
            // Gần hơn khu tốt nhất hiện tại thì cập nhật.
            if (result[0] < best) {
                best = result[0];
                nearest = i;
            }
        }
        // Quá xa mọi khu: nhắc người dùng chọn tay, không đổi gì.
        if (best > MAX_DISTANCE_TO_ZONE_M) {
            toast("Có vẻ bạn đang ở ngoài TP.HCM. Hãy chọn khu vực bạn muốn đến.");
            return;
        }
        // Chỉ khu gần nhất được tích, các khu khác bỏ.
        for (int i = 0; i < zoneChecked.length; i++) zoneChecked[i] = (i == nearest);
        // Ghi nhận khu do GPS để hiện tiền tố.
        zoneFromGps = true;
        refreshZoneValue();
    }

    /**
     * Hiện Toast ngắn, chỉ khi Fragment còn gắn vào Activity (callback có thể đến muộn).
     */
    private void toast(String msg) {
        if (isAdded()) Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show();
    }

    /**
     * Ngày: mở lịch chọn khoảng ngày, không cho chọn ngày trong quá khứ.
     */
    // Mở lịch chọn khoảng ngày, chặn mọi ngày trước hôm nay.
    private void showDateRangePicker() {
        // Hôm nay theo mốc UTC (cùng hệ quy chiếu với bộ chọn ngày).
        long todayUtc = MaterialDatePicker.todayInUtcMilliseconds();
        // Ràng buộc: chỉ cho chọn từ hôm nay trở đi.
        CalendarConstraints constraints = new CalendarConstraints.Builder()
                .setValidator(DateValidatorPointForward.from(todayUtc))
                .build();

        // Bộ chọn khoảng ngày; kết quả là cặp (ngày đi, ngày về).
        MaterialDatePicker.Builder<Pair<Long, Long>> builder = MaterialDatePicker.Builder.dateRangePicker()
                .setTitleText("Chọn ngày đi và ngày về")
                .setCalendarConstraints(constraints);
        // Đã chọn trước đó thì mở lại với lựa chọn cũ được tô sẵn.
        if (startEpochMilli != null && endEpochMilli != null) {
            builder.setSelection(new Pair<>(startEpochMilli, endEpochMilli));
        }

        MaterialDatePicker<Pair<Long, Long>> picker = builder.build();
        // Bấm OK: lưu hai mốc và cập nhật chữ hiển thị.
        picker.addOnPositiveButtonClickListener(selection -> {
            startEpochMilli = selection.first;
            endEpochMilli = selection.second;
            refreshDateValue();
        });
        // Hiện bộ chọn (dùng childFragmentManager vì thuộc Fragment này).
        picker.show(getChildFragmentManager(), "DATE_PICKER");
    }

    // Hộp thoại chọn số người: tạo danh sách chữ, đánh dấu sẵn lựa chọn hiện tại, chọn xong thì cập
    // nhật và đóng ngay.
    private void showTravelersDialog() {
        String[] items = new String[TRAVELER_OPTIONS.length];
        // Chỉ số mục đang được chọn để tô sẵn.
        int checked = 0;
        for (int i = 0; i < TRAVELER_OPTIONS.length; i++) {
            items[i] = TRAVELER_OPTIONS[i] + " người";
            if (TRAVELER_OPTIONS[i] == travelers) checked = i;
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Số người")
                .setSingleChoiceItems(items, checked, (d, which) -> {
                    travelers = TRAVELER_OPTIONS[which];
                    binding.inputTravelers.tvValue.setText(travelers + " người");
                    d.dismiss();
                })
                .show();
    }

    // Hộp thoại chọn ngân sách, cùng cách làm với số người.
    private void showBudgetDialog() {
        String[] items = new String[BUDGET_OPTIONS.length];
        int checked = 0;
        for (int i = 0; i < BUDGET_OPTIONS.length; i++) {
            items[i] = formatMoney(BUDGET_OPTIONS[i]);
            if (BUDGET_OPTIONS[i] == budget) checked = i;
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Ngân sách")
                .setSingleChoiceItems(items, checked, (d, which) -> {
                    budget = BUDGET_OPTIONS[which];
                    binding.inputBudget.tvValue.setText(formatMoney(budget));
                    d.dismiss();
                })
                .show();
    }

    // Hộp thoại chọn phong cách.
    private void showStyleDialog() {
        int checked = 0;
        for (int i = 0; i < STYLE_OPTIONS.length; i++) {
            if (STYLE_OPTIONS[i] == style) checked = i;
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Phong cách")
                .setSingleChoiceItems(STYLE_LABELS, checked, (d, which) -> {
                    style = STYLE_OPTIONS[which];
                    binding.inputStyle.tvValue.setText(styleLabel(style));
                    d.dismiss();
                })
                .show();
    }

    // ---- Gom dữ liệu form ----

    /**
     * Gom lựa chọn hiện tại thành FormInput để ViewModel kiểm tra. Danh sách sở thích để rỗng và mặc
     * định có tính lưu trú (true).
     */
    private FormInput collectFormInput() {
        // Các mã khu đã tích.
        List<String> zones = new ArrayList<>();
        for (int i = 0; i < ZONE_IDS.length; i++) {
            if (zoneChecked[i]) zones.add(ZONE_IDS[i]);
        }
        // Thứ tự tham số: khu, ngày đi, ngày về, số người, ngân sách, sở thích, phong cách, có lưu trú.
        return new FormInput(
                zones,
                startEpochMilli,
                endEpochMilli,
                travelers,
                budget,
                Collections.emptySet(),
                style,
                true
        );
    }

    // ---- Tiện ích ----

    /**
     * Phong cách -> chữ hiển thị; không thấy thì dùng tên enum.
     */
    private static String styleLabel(TravelStyle s) {
        for (int i = 0; i < STYLE_OPTIONS.length; i++) {
            if (STYLE_OPTIONS[i] == s) return STYLE_LABELS[i];
        }
        return s.name();
    }

    /**
     * Định dạng số tiền kiểu Việt Nam (dấu chấm ngăn nghìn) kèm đơn vị VND.
     */
    private static String formatMoney(long vnd) {
        return NumberFormat.getInstance(new Locale("vi", "VN")).format(vnd) + " VND";
    }

    /**
     * Nối các phần tử bằng ", ".
     */
    private static String join(List<String> parts) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.size(); i++) {
            if (i > 0) sb.append(", ");
            sb.append(parts.get(i));
        }
        return sb.toString();
    }

    // ---- Quan sát ViewModel ----

    /**
     * Phản ứng với trạng thái: LOADING khóa nút và hiện vòng quay; INVALID/ERROR báo lỗi và mở lại nút;
     * IDLE là trạng thái bình thường. Cũng nhận sự kiện một lần "đã tạo xong" để cuộn tới danh sách.
     */
    private void observeViewModel(View view) {
        viewModel.getUiState().observe(getViewLifecycleOwner(), state -> {
            if (state == null) return;
            MascotOverlay meo = getMascotOverlay();
            switch (state.status) {
                // Đang tạo lịch trình: khóa nút, hiện vòng quay và nút hủy.
                case LOADING:
                    binding.btnGenerate.setEnabled(false);
                    binding.progressBar.setVisibility(View.VISIBLE);
                    binding.btnCancelLoading.setVisibility(View.VISIBLE);
                    if (meo != null) {
                        meo.show("talk", "Đợi Méo sắp xếp lịch trình thật xịn cho bạn nha…", 2800L);
                    }
                    break;
                // Form sai: mở lại nút, ẩn vòng quay, nhắc kiểm tra lại.
                case INVALID:
                    binding.btnGenerate.setEnabled(true);
                    binding.progressBar.setVisibility(View.GONE);
                    binding.btnCancelLoading.setVisibility(View.GONE);
                    Toast.makeText(requireContext(), "Vui lòng kiểm tra lại thông tin nhập!",
                            Toast.LENGTH_SHORT).show();
                    if (meo != null) {
                        meo.show("error", "Bạn chưa chọn ngày đi – ngày về kìa, chọn giúp Méo nha!");
                    }
                    Toast.makeText(requireContext(), "Vui lòng kiểm tra lại thông tin nhập!",
                            Toast.LENGTH_SHORT).show();
                    break;
                // Tạo thất bại (AI lỗi, hết dữ liệu...): mở lại nút, hiện mã lỗi.
                case ERROR:
                    binding.btnGenerate.setEnabled(true);
                    binding.progressBar.setVisibility(View.GONE);
                    binding.btnCancelLoading.setVisibility(View.GONE);
                    if (meo != null) {
                        meo.show("error", "Có chút trục trặc khi tạo lịch trình, bạn thử lại nhé!");
                    }
                    Toast.makeText(requireContext(), "Lỗi: " + state.planError,
                            Toast.LENGTH_LONG).show();
                    break;
                // Bình thường: nút bật, ẩn vòng quay.
                case IDLE:
                default:
                    binding.btnGenerate.setEnabled(true);
                    binding.progressBar.setVisibility(View.GONE);
                    binding.btnCancelLoading.setVisibility(View.GONE);
                    break;
            }
        });

        // Sự kiện "đã tạo xong các phương án". Bọc Event để chỉ chạy một lần (không cuộn lại khi quay về
        // màn hình). KHÔNG tự mở màn kết quả: người dùng xem danh sách rồi tự chọn phương án để xem.
        viewModel.getOptionsReadyEvent().observe(getViewLifecycleOwner(), event -> {
            Integer count = event.getContentIfNotHandled();
            if (count != null && binding != null) {
                // Danh sách phương án nằm cuối trang: cuộn xuống để người dùng thấy ngay.
                binding.scrollPlanner.post(() -> {
                    if (binding != null) binding.scrollPlanner.fullScroll(View.FOCUS_DOWN);
                });
            }
        });
    }

    // Gỡ adapter khỏi RecyclerView rồi bỏ binding để không rò rỉ bộ nhớ.
    @Override
    public void onDestroyView() {
        binding.rvSuggestions.setAdapter(null);
        super.onDestroyView();
        binding = null;
    }


    private MascotOverlay getMascotOverlay() {
        if (getActivity() instanceof MainActivity) {
            return ((MainActivity) getActivity()).getMascotOverlay();
        }
        return null;
    }
}
