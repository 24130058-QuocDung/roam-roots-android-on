package com.roamroots.app.planner.presentation;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.roamroots.app.core.ui.PageHeader;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;

import com.bumptech.glide.Glide;
import com.google.android.material.snackbar.Snackbar;
import com.roamroots.app.R;
import com.roamroots.app.core.ui.DonutChartView;
import com.roamroots.app.core.ui.UiFormat;
import com.roamroots.app.core.ui.ZoneNames;
import com.roamroots.app.databinding.FragmentResultBinding;
import com.roamroots.app.planner.domain.model.BudgetBreakdown;
import com.roamroots.app.planner.domain.model.BudgetWarning;
import com.roamroots.app.planner.domain.model.DailySchedule;
import com.roamroots.app.planner.domain.model.Itinerary;
import com.roamroots.app.planner.domain.model.Leg;
import com.roamroots.app.planner.domain.model.PlanSource;
import com.roamroots.app.planner.domain.model.ScheduleItem;
import com.roamroots.app.planner.domain.model.TimeSlot;
import com.roamroots.app.planner.domain.model.TransportMode;

import java.util.ArrayList;
import java.util.List;

import dagger.hilt.android.AndroidEntryPoint;

/** Màn kết quả: ảnh bìa, chip thông tin, lịch chi tiết từng ngày, phác họa lộ trình, phân bổ chi phí. */
// Luồng chạy: nhận itineraryId qua đối số -> nhờ ViewModel tải lịch trình -> khi có kết quả thì dựng 4
// phần: đầu trang, lịch từng ngày, phác họa lộ trình ngày đang chọn, biểu đồ chi phí.
@AndroidEntryPoint
public class ResultFragment extends Fragment {

    // ViewBinding giúp truy cập View an toàn kiểu dữ liệu. Phải đặt null ở onDestroyView để không giữ
    // View đã hủy.
    private FragmentResultBinding binding;
    // ViewModel tải lịch trình và ngân sách.
    private ResultViewModel viewModel;
    // Lịch trình đang hiển thị, để đổi ngày không cần tải lại.
    private Itinerary currentItinerary;
    // Ngày đang mở (chỉ số từ 0). Giữ trong Fragment để khi dữ liệu cập nhật vẫn ở đúng ngày.
    private int selectedDayIndex = 0;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
        // Nạp layout bằng ViewBinding.
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentResultBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        // Lấy ViewModel.
        viewModel = new ViewModelProvider(this).get(ResultViewModel.class);

        // Gắn nút quay lại.
        PageHeader.setupBack(binding.getRoot());
        // Nút "Chọn lịch trình này": chỉ có khi đang xem phương án NHÁP. Bấm thì ViewModel mới lưu phương
        // án này vào DB; kết quả về qua saveEvent bên dưới.
        binding.btnChoose.setOnClickListener(v -> viewModel.onChooseClicked());
        viewModel.getSaveEvent().observe(getViewLifecycleOwner(), event -> {
            Boolean saved = event.getContentIfNotHandled();
            if (saved == null || binding == null) return;
            if (saved) {
                // Đã lưu thật: báo rồi chuyển sang tab Lịch trình để thấy chuyến vừa chọn.
                Snackbar.make(binding.getRoot(), R.string.result_chosen, Snackbar.LENGTH_SHORT).show();
                Navigation.findNavController(binding.getRoot()).navigate(R.id.action_result_to_history);
            } else {
                Toast.makeText(requireContext(), R.string.result_save_failed, Toast.LENGTH_SHORT).show();
            }
        });

        // Lấy mã lịch trình từ đối số điều hướng.
        if (getArguments() != null) {
            String itineraryId = getArguments().getString("itineraryId");
            // Có mã thì nhờ ViewModel tải (LiveData sẽ trả kết quả bên dưới).
            if (itineraryId != null) viewModel.load(itineraryId);
        }
        // Bắt đầu quan sát kết quả.
        observeViewModel();
    }

    /**
     * Phản ứng với trạng thái của ViewModel: SUCCESS thì dựng giao diện, NOT_FOUND thì báo.
     */
    private void observeViewModel() {
        viewModel.getUiState().observe(getViewLifecycleOwner(), state -> {
            // Bỏ qua nếu chưa có trạng thái hoặc View đã bị hủy.
            if (state == null || binding == null) return;
            if (state.status == ResultUiState.Status.SUCCESS && state.itinerary != null) {
                // Lưu lại để các hàm khác dùng.
                currentItinerary = state.itinerary;
                // Chỉ phương án nháp (chưa lưu) mới cần nút chọn; lịch trình đã lưu thì ẩn.
                binding.btnChoose.setVisibility(state.isDraft ? View.VISIBLE : View.GONE);
                // Đầu trang: tên, chip số ngày/người/ngân sách, ảnh bìa, cảnh báo ngân sách.
                bindHeader(state.itinerary, state.warning);
                // Lịch chi tiết từng ngày.
                bindDays(state.itinerary);
                // Biểu đồ và chú thích chi phí.
                bindCost(state.budget);
                // Phác họa đường đi của ngày đang chọn.
                showRouteForDay(selectedDayIndex);
            // Lịch trình không còn (đã bị xóa...): báo cho người dùng.
            } else if (state.status == ResultUiState.Status.NOT_FOUND) {
                Toast.makeText(requireContext(), "Không tìm thấy lịch trình này!", Toast.LENGTH_SHORT).show();
            }
        });
    }

    // ---------------------------------------------------------------- Đầu trang và chip

    /**
     * Đổ phần đầu trang. @param it lịch trình
     * @param warning cảnh báo ngân sách (NONE hoặc null là ổn)
     */
    private void bindHeader(Itinerary it, BudgetWarning warning) {
        // Tên chuyến đi.
        binding.tvItineraryTitle.setText(it.getTitle());
        // Chip số ngày/đêm.
        binding.tvChipDays.setText(UiFormat.daysNights(it.getTotalDays()));
        // Chip số người.
        binding.tvChipTravelers.setText(getString(R.string.result_travelers, it.getTravelers()));
        // Chip ngân sách rút gọn.
        binding.tvChipBudget.setText(UiFormat.moneyCompact(it.getTotalBudget()));

        // Ngân sách ổn khi không có cảnh báo.
        boolean byAi = it.getSource() == PlanSource.AI;
        binding.tvSourceBadge.setText(byAi
                ? "✨ Lịch trình do AI Gemini gợi ý"
                : "⚙️ Do thuật toán nội bộ gợi ý (AI chưa phản hồi)");

        boolean ok = warning == null || warning == BudgetWarning.NONE;
        // Nhãn trạng thái ngân sách.
        binding.tvBudgetStatusBadge.setText(warningText(warning));
        // Ổn thì nền xanh bạc hà, có cảnh báo thì nền san hô.
        binding.tvBudgetStatusBadge.setBackgroundResource(
                ok ? R.drawable.bg_rr_chip_mint : R.drawable.bg_rr_tag_coral);
        // Biểu tượng tick khi ổn, tam giác cảnh báo khi có vấn đề.
        binding.tvBudgetStatusBadge.setCompoundDrawablesRelativeWithIntrinsicBounds(
                ok ? R.drawable.ic_rr_check_circle : R.drawable.ic_rr_warning, 0, 0, 0);

        // Ảnh bìa: ảnh của điểm đầu tiên nếu có đường dẫn mạng; không thì giữ ảnh giữ chỗ.
        // Ảnh bìa lấy từ điểm đầu tiên có ảnh.
        String url = firstImageUrl(it);
        // Chỉ tải khi là địa chỉ mạng; còn lại giữ ảnh giữ chỗ.
        if (url != null && url.startsWith("http")) {
            // Bỏ lề của ảnh giữ chỗ và phóng ảnh thật phủ kín khung (CENTER_CROP).
            binding.ivCover.setVisibility(View.VISIBLE);
            binding.ivCover.setPadding(0, 0, 0, 0);
            binding.ivCover.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
            // Glide tải ảnh nền (tự cache, tự hủy theo vòng đời Fragment).
            Glide.with(this).load(url).into(binding.ivCover);
        }
    }

    /**
     * Duyệt các ngày, các điểm theo thứ tự; trả địa chỉ ảnh đầu tiên không rỗng, hoặc null nếu không
     * có.
     */
    private static String firstImageUrl(Itinerary it) {
        for (DailySchedule d : it.getDays()) {
            for (ScheduleItem s : d.getItems()) {
                String u = s.getPlace().getImageUrl();
                if (u != null && !u.isEmpty()) return u;
            }
        }
        return null;
    }

    /** Đổi loại cảnh báo thành chuỗi tài nguyên; null hoặc NONE là "ổn". */
    private int warningText(BudgetWarning w) {
        if (w == null) return R.string.warning_none;
        switch (w) {
            case TOO_LOW: return R.string.warning_too_low;
            case TRANSPORT_OVER: return R.string.warning_transport_over;
            case FOOD_OVER: return R.string.warning_food_over;
            case VISITS_OVER: return R.string.warning_visits_over;
            case NONE:
            default: return R.string.warning_none;
        }
    }

    // ---------------------------------------------------------------- Lịch chi tiết từng ngày

    /**
     * Dựng danh sách ngày dạng accordion: bấm tiêu đề ngày thì mở ngày đó, thu các ngày khác và đổi
     * phác họa lộ trình.
     */
    private void bindDays(Itinerary it) {
        // Khung chứa các hàng ngày.
        LinearLayout container = binding.containerDays;
        // Xóa hàng cũ để dựng lại khi dữ liệu đổi.
        container.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        List<DailySchedule> days = it.getDays();
        // Khung chứa các điểm dừng của từng ngày, để bật/tắt hiển thị khi bấm tiêu đề.
        final List<LinearLayout> stopContainers = new ArrayList<>();

        for (int i = 0; i < days.size(); i++) {
            // Bản sao final của chỉ số vòng lặp để lambda dùng được.
            final int index = i;
            DailySchedule day = days.get(i);
            // Hàng ngày mới từ layout item_result_day.
            View row = inflater.inflate(R.layout.item_result_day, container, false);
            TextView header = row.findViewById(R.id.tvDayHeader);
            LinearLayout stops = row.findViewById(R.id.containerStops);
            stopContainers.add(stops);

            // Tiêu đề kiểu "Ngày 1: Quận 1".
            header.setText(getString(R.string.result_day_title, day.getDayNumber(), dayTheme(day)));
            // Thêm từng điểm dừng của ngày.
            for (ScheduleItem item : day.getItems()) {
                stops.addView(buildStop(inflater, stops, item));
            }
            // Chỉ ngày đang chọn mở sẵn, các ngày khác thu gọn.
            stops.setVisibility(i == selectedDayIndex ? View.VISIBLE : View.GONE);

            // Bấm tiêu đề: ghi nhớ ngày chọn, thu các ngày khác, mở ngày này và vẽ lại phác họa lộ
            // trình.
            header.setOnClickListener(v -> {
                selectedDayIndex = index;
                for (int k = 0; k < stopContainers.size(); k++) {
                    stopContainers.get(k).setVisibility(k == index ? View.VISIBLE : View.GONE);
                }
                showRouteForDay(index);
            });
            container.addView(row);
        }
    }

    /** Chủ đề ngày: tên khu vực của điểm đầu tiên trong ngày. */
    // Chủ đề ngày = tên khu vực của điểm đầu tiên; ngày trống trả chuỗi rỗng.
    private String dayTheme(DailySchedule day) {
        if (day.getItems().isEmpty()) return "";
        return ZoneNames.of(day.getItems().get(0).getPlace().getZoneId());
    }

    /**
     * Dựng một điểm dừng: giờ đến, tên, mô tả, thời gian ở lại, phí vào cổng, và đoạn đường từ điểm
     * trước.
     */
    private View buildStop(LayoutInflater inflater, ViewGroup parent, ScheduleItem item) {
        View v = inflater.inflate(R.layout.item_result_stop, parent, false);
        TextView title = v.findViewById(R.id.tvStopTitle);
        TextView detail = v.findViewById(R.id.tvStopDetail);
        TextView desc = v.findViewById(R.id.tvStopDesc);
        TextView leg = v.findViewById(R.id.tvStopLeg);

        // Dòng tiêu đề: buổi + giờ đến + tên địa điểm.
        title.setText(getString(R.string.result_stop_title, getString(slotLabel(item.getTimeSlot())),
                UiFormat.clock(item.getArrivalMinutes()), item.getPlace().getName()));

        // Mô tả; rỗng thì ẩn hẳn dòng mô tả.
        String intro = item.getPlace().getDescription();
        desc.setVisibility(intro == null || intro.isEmpty() ? View.GONE : View.VISIBLE);
        desc.setText(intro);

        // Có phí vào cổng thì hiện số tiền, không thì ghi "Miễn phí".
        String fee = item.getPlace().getEntryFee() > 0
                ? getString(R.string.result_stop_fee, UiFormat.money(item.getPlace().getEntryFee()))
                : getString(R.string.result_stop_free);
        // Điểm ăn uống ghi "Ăn" còn lại ghi "Tham quan".
        int kind = item.getPlace().isFood() ? R.string.result_stop_eat : R.string.result_stop_visit;
        // Dòng chi tiết: thời gian ở lại + phí.
        detail.setText(getString(kind, item.getPlace().getVisitMinutes()) + " · " + fee);

        // Đoạn đường từ điểm trước; điểm đầu tiên trong ngày không có (null).
        Leg l = item.getLegFromPrevious();
        // Không có đoạn đường: ẩn dòng.
        if (l == null) {
            leg.setVisibility(View.GONE);
        } else {
            leg.setVisibility(View.VISIBLE);
            // Đi bộ hay xe máy, tùy phương tiện của đoạn.
            int mode = l.getMode() == TransportMode.WALK ? R.string.result_leg_walk : R.string.result_leg_bike;
            // Ghi khoảng cách và thời gian di chuyển.
            leg.setText(getString(mode, UiFormat.distance(l.getDistanceMeters()), l.getDurationMin()));
        }
        return v;
    }

    /** Buổi trong ngày thành chuỗi tài nguyên (sáng, trưa, chiều, tối). */
    private int slotLabel(TimeSlot slot) {
        switch (slot) {
            case NOON: return R.string.slot_noon;
            case AFTERNOON: return R.string.slot_afternoon;
            case EVENING: return R.string.slot_evening;
            case MORNING:
            default: return R.string.slot_morning;
        }
    }

    // ---------------------------------------------------------------- Lộ trình và chi phí

    /**
     * Vẽ phác họa lộ trình cho một ngày. @param dayIndex chỉ số ngày; được kẹp trong phạm vi hợp lệ
     */
    private void showRouteForDay(int dayIndex) {
        // Chưa có dữ liệu hoặc View đã hủy.
        if (currentItinerary == null || binding == null) return;
        List<DailySchedule> days = currentItinerary.getDays();
        // Lịch trình không có ngày nào.
        if (days.isEmpty()) return;
        // Kẹp chỉ số vào [0, số ngày - 1] để không vượt mảng.
        DailySchedule day = days.get(Math.min(Math.max(dayIndex, 0), days.size() - 1));
        // Tọa độ các điểm dừng theo thứ tự.
        List<double[]> points = new ArrayList<>();
        // Tên tương ứng.
        List<String> names = new ArrayList<>();
        for (ScheduleItem s : day.getItems()) {
            points.add(new double[]{s.getPlace().getLatitude(), s.getPlace().getLongitude()});
            names.add(s.getPlace().getName());
        }
        // Giao cho view vẽ.
        binding.routeSketch.setRoute(points, names);
    }

    /**
     * Dựng biểu đồ vành khuyên và chú thích chi phí. @param b bảng phân bổ chi phí; null thì bỏ qua
     */
    private void bindCost(BudgetBreakdown b) {
        if (b == null) return;
        // Tổng chi phí.
        binding.tvTotalCost.setText(UiFormat.money(b.getTotal()));

        // Bốn màu cho bốn nhóm chi phí.
        int teal = ContextCompat.getColor(requireContext(), R.color.rr_teal);
        int coral = ContextCompat.getColor(requireContext(), R.color.rr_coral);
        int tealLight = ContextCompat.getColor(requireContext(), R.color.rr_teal_light);
        int sunbeam = ContextCompat.getColor(requireContext(), R.color.rr_sunbeam);

        // Các lát của biểu đồ: tham quan và chi khác, di chuyển, ăn uống, và lưu trú nếu có.
        List<DonutChartView.Segment> segments = new ArrayList<>();
        segments.add(new DonutChartView.Segment(b.getVisitsAndExtra(), teal));
        segments.add(new DonutChartView.Segment(b.getTransport(), coral));
        segments.add(new DonutChartView.Segment(b.getFood(), tealLight));
        // Chỉ thêm lát lưu trú khi người dùng có lưu trú (> 0).
        if (b.getLodging() > 0) segments.add(new DonutChartView.Segment(b.getLodging(), sunbeam));
        // Vẽ biểu đồ.
        binding.donutCost.setSegments(segments);

        // Khung chú thích dưới biểu đồ; xóa cũ rồi dựng lại.
        LinearLayout legend = binding.legendCost;
        legend.removeAllViews();
        // Mỗi nhóm một dòng chú thích gồm màu, tên, phần trăm và số tiền.
        addLegend(legend, teal, R.string.result_legend_visits, b.getVisitsAndExtra(), b.getTotal());
        addLegend(legend, coral, R.string.result_legend_transport, b.getTransport(), b.getTotal());
        addLegend(legend, tealLight, R.string.result_legend_food, b.getFood(), b.getTotal());
        if (b.getLodging() > 0) {
            addLegend(legend, sunbeam, R.string.result_legend_lodging, b.getLodging(), b.getTotal());
        }
    }

    /**
     * Thêm một dòng chú thích. @param color màu ô vuông
     * @param nameRes tên nhóm
     * @param value số tiền nhóm
     * @param total tổng chi phí để tính phần trăm
     */
    private void addLegend(LinearLayout parent, int color, int nameRes, long value, long total) {
        // Tạo dòng chú thích từ layout.
        View row = LayoutInflater.from(requireContext()).inflate(R.layout.item_cost_legend, parent, false);
        // Tô màu ô vuông bằng màu của nhóm.
        row.findViewById(R.id.viewLegendColor).setBackgroundTintList(ColorStateList.valueOf(color));
        ((TextView) row.findViewById(R.id.tvLegendName)).setText(nameRes);
        ((TextView) row.findViewById(R.id.tvLegendValue)).setText(
                // Ghi "NN% · số tiền rút gọn".
                UiFormat.percent(value, total) + "% · " + UiFormat.moneyCompact(value));
        parent.addView(row);
    }

    // View bị hủy: bỏ binding và lịch trình để không rò rỉ bộ nhớ.
    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
        currentItinerary = null;
    }
}
