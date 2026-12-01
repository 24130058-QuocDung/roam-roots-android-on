package com.roamroots.app.planner.data.local;

import com.roamroots.app.catalog.data.PlaceMapper;
import com.roamroots.app.catalog.domain.Place;
import com.roamroots.app.planner.domain.model.DailySchedule;
import com.roamroots.app.planner.domain.model.Itinerary;
import com.roamroots.app.planner.domain.model.ItinerarySummary;
import com.roamroots.app.planner.domain.model.Leg;
import com.roamroots.app.planner.domain.model.PlanSource;
import com.roamroots.app.planner.domain.model.ScheduleItem;
import com.roamroots.app.planner.domain.model.TimeSlot;
import com.roamroots.app.planner.domain.model.TransportMode;
import com.roamroots.app.planner.domain.model.TravelStyle;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Đổi hai chiều giữa Entity của Room và model Domain. Nơi duy nhất biết hình dạng bảng. */
// Domain lồng nhau (Lịch trình > Ngày > Điểm) còn Room là bảng phẳng (itineraries + schedule_items).
// Lớp này làm phép đổi hai chiều.
// Danh sách khu vực được lưu thành một chuỗi, các phần tử cách nhau bằng dấu phẩy.
public class ItineraryMapper {

    /**
     * Domain -> hàng bảng itineraries. Ngày lưu dạng số ngày kể từ 1/1/1970 (epoch day), enum lưu dạng
     * chữ. userId do Repository gán sau, không có ở đây.
     */
    public ItineraryEntity toEntity(Itinerary it) {
        ItineraryEntity e = new ItineraryEntity();
        e.id = it.getId();
        e.title = it.getTitle();
        // Danh sách khu thành một chuỗi.
        e.zoneIds = join(it.getZoneIds());
        // Ngày bắt đầu và kết thúc dưới dạng số nguyên.
        e.startEpochDay = it.getStartDate().toEpochDay();
        e.endEpochDay = it.getEndDate().toEpochDay();
        e.travelers = it.getTravelers();
        e.totalBudget = it.getTotalBudget();
        // Có lưu trú không.
        e.hasLodging = it.hasLodging();
        // Phong cách lưu theo tên enum.
        e.style = it.getStyle().name();
        // Nguồn tạo (AI hay thuật toán) lưu theo tên enum.
        e.source = it.getSource().name();
        e.createdAt = it.getCreatedAt();
        return e;
    }

    /**
     * Domain -> các hàng schedule_items. Duyệt từng ngày rồi từng điểm, mỗi điểm một hàng.
     */
    public List<ScheduleItemEntity> toItemEntities(Itinerary it) {
        List<ScheduleItemEntity> out = new ArrayList<>();
        for (DailySchedule day : it.getDays()) {
            for (ScheduleItem item : day.getItems()) {
                ScheduleItemEntity e = new ScheduleItemEntity();
                // Khóa ngoại tới lịch trình cha.
                e.itineraryId = it.getId();
                e.dayNumber = day.getDayNumber();
                // Thứ tự trong ngày (để khôi phục đúng trình tự).
                e.orderInDay = item.getOrderInDay();
                // Buổi trong ngày lưu bằng mã.
                e.timeSlot = item.getTimeSlot().getCode();
                // Giờ đến, tính bằng phút kể từ 0 giờ.
                e.arrivalMinutes = item.getArrivalMinutes();
                // Chỉ lưu mã địa điểm, thông tin địa điểm lấy lại từ bảng places khi đọc.
                e.placeId = item.getPlace().getId();
                // Đoạn đường từ điểm trước; điểm đầu ngày không có nên các cột leg* để null.
                Leg leg = item.getLegFromPrevious();
                if (leg != null) {
                    // Khoảng cách (mét).
                    e.legDistanceM = leg.getDistanceMeters();
                    // Thời gian di chuyển (phút).
                    e.legDurationMin = leg.getDurationMin();
                    // Chi phí di chuyển.
                    e.legCost = leg.getCost();
                    // Phương tiện (đi bộ, xe máy) lưu theo tên.
                    e.legMode = leg.getMode().name();
                }
                out.add(e);
            }
        }
        return out;
    }

    /** @param rows đã sắp theo dayNumber rồi orderInDay (truy vấn của DAO bảo đảm) */
    // Hàng bảng -> Domain. Các hàng đã được DAO sắp theo ngày rồi theo thứ tự trong ngày, nên chỉ cần
    // gom theo ngày.
    public Itinerary toDomain(ItineraryEntity head, List<ScheduleItemWithPlace> rows) {
        // Gom các điểm theo số ngày. TreeMap để ngày luôn xếp tăng dần.
        Map<Integer, List<ScheduleItem>> byDay = new TreeMap<>();
        // Mã điểm liền trước trong cùng ngày, để dựng lại điểm xuất phát của đoạn đường.
        Map<Integer, String> previousPlaceId = new TreeMap<>();
        for (ScheduleItemWithPlace row : rows) {
            ScheduleItemEntity s = row.item;
            // Địa điểm đã bị xóa khỏi danh mục: bỏ mục này thay vì làm app crash.
            if (row.place == null) {
                continue; // địa điểm không còn trong danh mục: bỏ mục thay vì crash
            }
            // Dựng địa điểm Domain từ bản ghi places.
            Place place = PlaceMapper.toDomain(row.place);
            Leg leg = null;
            // Chỉ dựng đoạn đường khi đủ cả bốn cột (đề phòng dữ liệu thiếu).
            if (s.legMode != null && s.legDistanceM != null && s.legDurationMin != null
                    && s.legCost != null) {
                // Điểm đi là điểm liền trước cùng ngày; rỗng nếu không có.
                String from = previousPlaceId.get(s.dayNumber);
                leg = new Leg(from == null ? "" : from, s.placeId, s.legDistanceM, s.legDurationMin,
                        TransportMode.fromName(s.legMode), s.legCost);
            }
            // Lấy danh sách của ngày này, tạo mới nếu là điểm đầu tiên của ngày.
            List<ScheduleItem> items = byDay.get(s.dayNumber);
            if (items == null) {
                items = new ArrayList<>();
                byDay.put(s.dayNumber, items);
            }
            // Thêm điểm vào ngày, giải mã buổi từ mã đã lưu.
            items.add(new ScheduleItem(place, s.orderInDay, TimeSlot.fromCode(s.timeSlot),
                    s.arrivalMinutes, leg));
            // Ghi nhớ điểm này làm "điểm liền trước" cho điểm kế tiếp.
            previousPlaceId.put(s.dayNumber, s.placeId);
        }
        // Đổi từng nhóm (ngày, danh sách điểm) thành DailySchedule.
        List<DailySchedule> days = new ArrayList<>();
        for (Map.Entry<Integer, List<ScheduleItem>> d : byDay.entrySet()) {
            days.add(new DailySchedule(d.getKey(), d.getValue()));
        }
        // Ghép phần đầu và các ngày; ngày dựng lại từ số nguyên, enum từ tên (giá trị lạ rơi về mặc
        // định).
        return new Itinerary(head.id, head.title, split(head.zoneIds),
                LocalDate.ofEpochDay(head.startEpochDay), LocalDate.ofEpochDay(head.endEpochDay),
                head.travelers, head.totalBudget, head.hasLodging, TravelStyle.fromName(head.style),
                PlanSource.fromName(head.source), head.createdAt, days);
    }

    /** Chỉ dựng bản tóm tắt cho danh sách (không tải các điểm) nên nhẹ hơn nhiều. */
    public ItinerarySummary toSummary(ItineraryEntity e) {
        return new ItinerarySummary(e.id, e.title, split(e.zoneIds),
                LocalDate.ofEpochDay(e.startEpochDay), LocalDate.ofEpochDay(e.endEpochDay),
                PlanSource.fromName(e.source), e.createdAt,
                e.travelers, e.totalBudget, TravelStyle.fromName(e.style));
    }

    /** Nối danh sách thành chuỗi cách nhau dấu phẩy. */
    private static String join(List<String> items) {
        StringBuilder sb = new StringBuilder();
        for (String s : items) {
            if (sb.length() > 0) {
                sb.append(',');
            }
            sb.append(s);
        }
        return sb.toString();
    }

    /** Tách chuỗi thành danh sách; null hoặc rỗng cho danh sách rỗng, bỏ phần tử rỗng. */
    private static List<String> split(String csv) {
        List<String> out = new ArrayList<>();
        if (csv != null && !csv.isEmpty()) {
            for (String s : csv.split(",")) {
                if (!s.isEmpty()) {
                    out.add(s);
                }
            }
        }
        return out;
    }
}
