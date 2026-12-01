package com.roamroots.app.planner.domain.route;

import com.roamroots.app.catalog.domain.Place;
import com.roamroots.app.planner.domain.model.DailySchedule;
import com.roamroots.app.planner.domain.model.DraftPlan;
import com.roamroots.app.planner.domain.model.Leg;
import com.roamroots.app.planner.domain.model.ScheduleItem;
import com.roamroots.app.planner.domain.model.TimeSlot;
import com.roamroots.app.planner.domain.model.TransportMode;
import com.roamroots.app.planner.domain.policy.TravelPolicy;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Quyết định THỨ TỰ ĐI trong từng ngày, tính chặng, giờ đến và buổi. Dù địa điểm do AI hay do luật
 * chọn, mọi con số về đường đi đều đến từ lớp này, vì mô hình ngôn ngữ không đáng tin khi tính
 * đường ngắn nhất.
 *
 * <p>Thuật toán: đường đi MỞ (không cần quay về điểm đầu, điểm đầu tự do).
 * n ≤ {@code exactSearchLimit}: duyệt hoán vị có cắt nhánh, cho kết quả tối ưu chính xác.
 * n lớn hơn: nearest-neighbor chọn điểm xuất phát tốt nhất, rồi 2-opt cải thiện.</p>
 */
// Đầu vào: bản nháp (danh sách địa điểm theo từng ngày). Đầu ra: lịch từng ngày với thứ tự đi tối ưu,
// đoạn đường (đi bộ hay xe máy), giờ đến và buổi.
// Ta dùng thuật toán tự viết thay vì hỏi AI vì bài toán "đường đi ngắn nhất qua n điểm" (người bán hàng
// rong, TSP) cần tính toán chính xác.
public class RouteOptimizer {
    // Tính khoảng cách giữa hai địa điểm (mét). Tách riêng để test dễ.
    private final DistanceCalculator calculator;
    // Các tham số chính sách: tốc độ đi bộ/xe máy, giờ bắt đầu ngày, số điểm tối đa mỗi ngày, ngưỡng đi
    // bộ...
    private final TravelPolicy policy;

    // Nhận hai phụ thuộc.
    public RouteOptimizer(DistanceCalculator calculator, TravelPolicy policy) {
        this.calculator = calculator;
        this.policy = policy;
    }

    /** Lập lịch cho mọi ngày của bản nháp. Ngày i của bản nháp thành dayNumber i + 1. */
    // Quy trình: (1) với mỗi ngày: tối ưu thứ tự và cắt bớt điểm nếu ngày quá dài; (2) các điểm bị cắt
    // được thử đưa sang ngày khác còn chỗ và ở gần; (3) đóng gói thành DailySchedule đánh số từ 1.
    public List<DailySchedule> optimize(DraftPlan draft) {
        // Số ngày của bản nháp.
        int n = draft.getDays().size();
        // Bản sao danh sách điểm của từng ngày để không sửa vào bản nháp gốc.
        List<List<Place>> dayPlaces = new ArrayList<>();
        for (List<Place> d : draft.getDays()) {
            dayPlaces.add(new ArrayList<>(d));
        }
        // Lịch đã xếp của từng ngày (kết quả trung gian).
        List<List<ScheduleItem>> items = new ArrayList<>();
        // Các điểm bị cắt vì ngày quá dài.
        List<Place> dropped = new ArrayList<>();
        // Với mỗi điểm bị cắt, ngày mà nó bị cắt ra (song song với dropped).
        List<Integer> droppedFrom = new ArrayList<>();
        // Vòng 1: xếp lịch từng ngày.
        for (int d = 0; d < n; d++) {
            List<Place> places = dayPlaces.get(d);
            // Ngày không có điểm nào: để lịch rỗng.
            if (places.isEmpty()) {
                items.add(Collections.<ScheduleItem>emptyList());
                continue;
            }
            List<Place> cut = new ArrayList<>();
            // Xếp lịch một ngày; các điểm không vừa được thêm vào danh sách cut.
            items.add(scheduleDay(places, cut));
            // Ghi nhận điểm bị cắt cùng ngày xuất phát.
            for (Place c : cut) {
                dropped.add(c);
                droppedFrom.add(d);
            }
        }
        // Điểm bị cắt vì ngày quá dài: thử đưa sang ngày khác còn chỗ thay vì biến mất.
        // Vòng 2: cứu các điểm bị cắt. Thay vì để biến mất, thử xếp vào ngày khác.
        for (int i = 0; i < dropped.size(); i++) {
            Place p = dropped.get(i);
            // Chọn ngày đích: ngày gần điểm đó nhất và còn chỗ; -1 nếu không ngày nào hợp.
            int target = bestDayFor(p, items, droppedFrom.get(i));
            if (target < 0) {
                continue;
            }
            // Danh sách thử = các điểm hiện có của ngày đích + điểm cần cứu.
            List<Place> trial = new ArrayList<>();
            for (ScheduleItem it : items.get(target)) {
                trial.add(it.getPlace());
            }
            trial.add(p);
            List<Place> cut = new ArrayList<>();
            // Xếp lại cả ngày với điểm mới.
            List<ScheduleItem> rescheduled = scheduleDay(trial, cut);
            // Chỉ chấp nhận nếu cả ngày vẫn vừa (không có điểm nào lại bị cắt); không thì bỏ điểm đó.
            if (cut.isEmpty()) {
                items.set(target, rescheduled);
            }
        }
        // Vòng 3: đóng gói kết quả.
        List<DailySchedule> result = new ArrayList<>();
        for (int d = 0; d < n; d++) {
            result.add(new DailySchedule(d + 1, items.get(d)));
        }
        return result;
    }

    /**
     * Ngày gần điểm {@code p} nhất (theo điểm gần nhất trong ngày) còn dưới số điểm tối đa; -1 nếu không có.
     * Không xét ngày {@code excludeDay} (ngày điểm vừa bị cắt ra, vì ở đó đã không vừa).
     */
    // Tìm ngày đích tốt nhất cho một điểm: khoảng cách từ điểm tới điểm GẦN NHẤT trong ngày đó, loại
    // ngày xuất phát, ngày trống và ngày đã đủ số điểm tối đa; xa hơn ngưỡng topUpRadiusMeters thì
    // không nhận.
    private int bestDayFor(Place p, List<List<ScheduleItem>> items, int excludeDay) {
        // Chỉ số ngày tốt nhất (-1 là chưa có).
        int best = -1;
        // Khoảng cách nhỏ nhất đã gặp.
        double bestDist = Double.MAX_VALUE;
        for (int d = 0; d < items.size(); d++) {
            List<ScheduleItem> day = items.get(d);
            // Bỏ qua ngày không hợp lệ.
            if (d == excludeDay || day.isEmpty() || day.size() >= policy.maxPlacesPerDay) {
                continue;
            }
            for (ScheduleItem it : day) {
                // Khoảng cách từ điểm cần xếp tới từng điểm trong ngày.
                double m = calculator.meters(it.getPlace(), p);
                if (m < bestDist) {
                    bestDist = m;
                    best = d;
                }
            }
        }
        // Chỉ nhận nếu đủ gần; không thì -1.
        return bestDist <= policy.topUpRadiusMeters ? best : -1;
    }

    // ------------------------------------------------------------------ một ngày

    // Xếp lịch một ngày. Các bước: dựng ma trận khoảng cách -> chọn thuật toán theo số điểm (ít thì tìm
    // chính xác, nhiều thì xấp xỉ) -> sắp lại địa điểm theo thứ tự đó -> áp luật bữa ăn nếu bật -> cắt
    // bớt cho vừa thời gian ngày. @param droppedOut nhận các điểm bị cắt
    private List<ScheduleItem> scheduleDay(List<Place> places, List<Place> droppedOut) {
        // matrix[i][j] = khoảng cách giữa điểm i và j.
        double[][] matrix = buildMatrix(places);
        // n nhỏ: duyệt hoán vị cắt nhánh cho kết quả tối ưu thật sự. n lớn: nearest-neighbor rồi 2-opt
        // cho kết quả tốt trong thời gian chấp nhận được (duyệt hoán vị là n! nên không dùng cho n
        // lớn).
        int[] order = places.size() <= policy.exactSearchLimit
                ? bestOrderExact(matrix)
                : twoOpt(nearestNeighbor(matrix), matrix);
        // Sắp lại địa điểm theo thứ tự đã tìm (order chứa chỉ số).
        List<Place> ordered = new ArrayList<>();
        for (int idx : order) {
            ordered.add(places.get(idx));
        }
        // Luật bữa ăn: đặt các điểm ẩm thực vào giờ hợp lý.
        if (policy.mealRuleEnabled) {
            ordered = applyMealRule(ordered);
        }
        // Cắt bớt điểm nếu ngày không đủ thời gian.
        return fitToDay(ordered, droppedOut);
    }

    // ------------------------------------------------------------------ ma trận và thứ tự

    /** Ma trận khoảng cách đối xứng; chỉ tính nửa trên. O(n²). */
    // Chỉ tính nửa trên rồi lấy đối xứng vì khoảng cách A-B bằng B-A; giảm một nửa số phép tính.
    public double[][] buildMatrix(List<Place> places) {
        int n = places.size();
        // Ma trận n x n, đường chéo bằng 0.
        double[][] m = new double[n][n];
        for (int i = 0; i < n; i++) {
            for (int j = i + 1; j < n; j++) {
                double d = calculator.meters(places.get(i), places.get(j));
                m[i][j] = d;
                m[j][i] = d;
            }
        }
        return m;
    }

    /** Thứ tự tối ưu chính xác (đường đi mở) bằng duyệt hoán vị có cắt nhánh. Dùng khi n nhỏ. */
    // Thử mọi thứ tự bằng đệ quy; nhánh nào đã dài hơn kết quả tốt nhất thì bỏ (cắt nhánh) nên nhanh
    // hơn nhiều so với duyệt hết n!.
    public int[] bestOrderExact(double[][] m) {
        int n = m.length;
        // Kết quả tốt nhất; khởi đầu là thứ tự 0,1,2,... làm mốc.
        int[] best = identity(n);
        // Với 2 điểm trở xuống thứ tự nào cũng như nhau.
        if (n <= 2) {
            return best;
        }
        // Độ dài tốt nhất hiện tại. Dùng mảng một phần tử để hàm đệ quy cập nhật được giá trị (Java
        // truyền số theo giá trị).
        double[] bestLen = {pathLength(best, m)};
        // Thứ tự đang thử.
        int[] current = new int[n];
        // Điểm nào đã dùng trong thứ tự đang thử.
        boolean[] used = new boolean[n];
        // Đường đi mở nên điểm xuất phát tự do: thử từng điểm làm điểm đầu.
        for (int start = 0; start < n; start++) {
            current[0] = start;
            used[start] = true;
            // Đệ quy xếp các vị trí còn lại.
            search(1, 0.0, current, used, m, best, bestLen);
            used[start] = false;
        }
        return best;
    }

    // Đệ quy: depth là số điểm đã xếp, length là độ dài tích lũy.
    private void search(int depth, double length, int[] current, boolean[] used,
                        double[][] m, int[] best, double[] bestLen) {
        // Cắt nhánh: nửa đường đã không ngắn hơn kỷ lục thì chắc chắn kết quả cuối cũng không.
        if (length >= bestLen[0]) {
            return; // cắt nhánh: đã không tốt hơn kết quả tốt nhất
        }
        int n = m.length;
        // Đã xếp đủ n điểm và ngắn hơn kỷ lục: ghi nhận.
        if (depth == n) {
            bestLen[0] = length;
            System.arraycopy(current, 0, best, 0, n);
            return;
        }
        // Thử từng điểm chưa dùng làm điểm kế tiếp.
        for (int j = 0; j < n; j++) {
            if (!used[j]) {
                // Đánh dấu rồi đệ quy; sau đó bỏ đánh dấu (quay lui) để thử khả năng khác.
                used[j] = true;
                current[depth] = j;
                search(depth + 1, length + m[current[depth - 1]][j], current, used, m, best, bestLen);
                used[j] = false;
            }
        }
    }

    /** Nearest-neighbor, thử mọi điểm xuất phát và giữ đường ngắn nhất. O(n³). */
    // Tham lam: từ điểm xuất phát luôn đi tới điểm gần nhất chưa thăm. Thử mọi điểm xuất phát và giữ
    // đường ngắn nhất.
    public int[] nearestNeighbor(double[][] m) {
        int n = m.length;
        int[] best = identity(n);
        // Độ dài ngắn nhất tìm được.
        double bestLen = Double.MAX_VALUE;
        // Thử từng điểm làm điểm đầu.
        for (int start = 0; start < n; start++) {
            int[] order = new int[n];
            boolean[] used = new boolean[n];
            order[0] = start;
            used[start] = true;
            for (int k = 1; k < n; k++) {
                // Điểm vừa đi.
                int prev = order[k - 1];
                // Điểm gần nhất chưa thăm (-1 là chưa chọn).
                int next = -1;
                for (int j = 0; j < n; j++) {
                    // Chưa thăm và gần hơn ứng viên hiện tại thì chọn.
                    if (!used[j] && (next < 0 || m[prev][j] < m[prev][next])) {
                        next = j;
                    }
                }
                order[k] = next;
                used[next] = true;
            }
            // Độ dài đường đi vừa dựng; ngắn hơn kỷ lục thì giữ.
            double len = pathLength(order, m);
            if (len < bestLen) {
                bestLen = len;
                best = order;
            }
        }
        return best;
    }

    /** 2-opt cho đường đi mở: đảo một đoạn nếu làm giảm tổng độ dài, tối đa N lượt. */
    // Cải thiện đường đi sẵn có: thử đảo ngược mọi đoạn [i..j], đảo nào làm tổng giảm thì giữ; lặp tới
    // khi không cải thiện được hoặc quá số lượt tối đa.
    public int[] twoOpt(int[] initial, double[][] m) {
        int n = initial.length;
        // Làm việc trên bản sao.
        int[] order = initial.clone();
        // Còn cải thiện được ở lượt vừa rồi không.
        boolean improved = true;
        // Đếm số lượt để chặn vòng lặp quá dài.
        int pass = 0;
        while (improved && pass++ < policy.twoOptMaxPasses) {
            improved = false;
            for (int i = 0; i < n - 1; i++) {
                for (int j = i + 1; j < n; j++) {
                    // Đảo đoạn làm tổng giảm (độ giảm phải lớn hơn một số rất nhỏ để tránh sai số số
                    // thực khiến lặp mãi).
                    if (reversalDelta(order, m, i, j) < -1e-9) {
                        reverse(order, i, j);
                        improved = true;
                    }
                }
            }
        }
        return order;
    }

    /** Thay đổi tổng độ dài nếu đảo đoạn [i..j]: cạnh mới trừ cạnh cũ ở hai đầu đoạn. */
    // Chỉ tính phần thay đổi ở hai đầu đoạn (cạnh mới trừ cạnh cũ), không cần tính lại cả đường: O(1)
    // thay vì O(n).
    private static double reversalDelta(int[] o, double[][] m, int i, int j) {
        int n = o.length;
        double delta = 0;
        if (i > 0) {
            delta += m[o[i - 1]][o[j]] - m[o[i - 1]][o[i]];
        }
        if (j < n - 1) {
            delta += m[o[i]][o[j + 1]] - m[o[j]][o[j + 1]];
        }
        return delta;
    }

    /** Đảo ngược đoạn [i..j] tại chỗ bằng cách hoán đổi hai đầu rồi thu hẹp vào giữa. */
    private static void reverse(int[] o, int i, int j) {
        while (i < j) {
            int t = o[i];
            o[i] = o[j];
            o[j] = t;
            i++;
            j--;
        }
    }

    /** Tổng độ dài đường đi mở theo thứ tự đã cho. */
    // Tổng độ dài các cạnh liên tiếp (đường đi mở, không cộng cạnh quay về).
    public static double pathLength(int[] order, double[][] m) {
        double sum = 0;
        for (int k = 1; k < order.length; k++) {
            sum += m[order[k - 1]][order[k]];
        }
        return sum;
    }

    /** Mảng 0,1,...,n-1 (thứ tự gốc). */
    private static int[] identity(int n) {
        int[] a = new int[n];
        for (int i = 0; i < n; i++) {
            a[i] = i;
        }
        return a;
    }

    // ------------------------------------------------------------------ chặng, giờ, buổi

    /** Các chặng giữa các điểm liên tiếp theo thứ tự (n - 1 chặng). */
    // n điểm có n-1 đoạn đường giữa các điểm liên tiếp.
    public List<Leg> buildLegs(List<Place> ordered) {
        List<Leg> legs = new ArrayList<>();
        for (int k = 1; k < ordered.size(); k++) {
            legs.add(makeLeg(ordered.get(k - 1), ordered.get(k)));
        }
        return legs;
    }

    // Chọn phương tiện: quãng ngắn (không quá walkMaxMeters) đi bộ, miễn phí; xa hơn đi xe máy, thời
    // gian cộng thêm thời gian gửi xe, chi phí tính theo km.
    private Leg makeLeg(Place from, Place to) {
        double meters = calculator.meters(from, to);
        // Đổi sang km để tính thời gian và chi phí.
        double km = meters / 1000.0;
        if (meters <= policy.walkMaxMeters) {
            // Thời gian đi bộ = quãng đường / vận tốc, đổi giờ ra phút.
            int minutes = (int) Math.round(km / policy.walkSpeedKmh * 60);
            return new Leg(from.getId(), to.getId(), meters, minutes, TransportMode.WALK, 0);
        }
        // Thời gian xe máy + thời gian đỗ xe.
        int minutes = (int) Math.round(km / policy.motorbikeSpeedKmh * 60) + policy.parkingBufferMin;
        return new Leg(from.getId(), to.getId(), meters, minutes, TransportMode.MOTORBIKE,
                km * policy.costPerKmVnd);
    }

    /** Dựng các ScheduleItem: giờ đến, buổi và chặng từ điểm trước. Ngày bắt đầu lúc dayStartMinute. */
    // Điểm đầu đến lúc giờ bắt đầu ngày. Các điểm sau: giờ đến = giờ đến điểm trước + thời gian ở lại
    // điểm trước + thời gian di chuyển.
    public List<ScheduleItem> buildItems(List<Place> ordered) {
        List<Leg> legs = buildLegs(ordered);
        List<ScheduleItem> items = new ArrayList<>();
        // Giờ đến hiện tại, tính bằng phút kể từ 0 giờ.
        int arrival = policy.dayStartMinute;
        for (int k = 0; k < ordered.size(); k++) {
            // Điểm đầu không có đoạn đường tới.
            Leg leg = null;
            if (k > 0) {
                leg = legs.get(k - 1);
                // Cộng thời gian ở lại điểm trước và thời gian di chuyển.
                arrival = arrival + ordered.get(k - 1).getVisitMinutes() + leg.getDurationMin();
            }
            // Thứ tự trong ngày bắt đầu từ 1; buổi tính từ giờ đến.
            items.add(new ScheduleItem(ordered.get(k), k + 1,
                    TimeSlot.fromMinuteOfDay(arrival, policy), arrival, leg));
        }
        return items;
    }

    /**
     * Xếp bữa ăn (tùy chọn): giữ nguyên thứ tự tham quan đã tối ưu quãng đường, rồi chèn từng điểm ẩm thực vào vị trí
     * có giờ đến gần giờ ăn mục tiêu nhất (bữa đầu quanh 12:00, bữa thứ hai quanh 18:30...). Hòa thì chọn vị trí
     * ít phát sinh quãng đường hơn. Nhờ vậy không có bữa ăn nào bị xếp vào buổi sáng, kể cả khi ngày có nhiều điểm
     * ẩm thực. Ngày chỉ toàn ẩm thực (không có điểm tham quan) thì giữ nguyên thứ tự.
     */
    // Mục đích: bữa ăn phải rơi vào giờ ăn (trưa, tối) chứ không vào buổi sáng. Cách làm: giữ thứ tự
    // tham quan đã tối ưu, rồi chèn từng điểm ẩm thực vào vị trí có giờ đến gần giờ ăn mục tiêu nhất;
    // hòa thì chọn vị trí ít tốn đường hơn.
    List<Place> applyMealRule(List<Place> ordered) {
        // Danh sách tham quan (không phải ẩm thực), sẽ được chèn dần các điểm ẩm thực.
        List<Place> cur = new ArrayList<>();
        // Các điểm ẩm thực tách riêng.
        List<Place> foods = new ArrayList<>();
        for (Place p : ordered) {
            // Phân loại từng điểm vào hai danh sách.
            (p.isFood() ? foods : cur).add(p);
        }
        // Không có điểm ẩm thực, hoặc ngày chỉ toàn ẩm thực: giữ nguyên thứ tự.
        if (foods.isEmpty() || cur.isEmpty()) {
            return new ArrayList<>(ordered);
        }
        // Giờ ăn mục tiêu (phút): bữa 1 quanh giữa trưa, bữa 2 quanh tối, bữa 3 chiều muộn; điểm ẩm
        // thực thứ tư trở đi dùng mục tiêu cuối.
        int[] targets = {policy.noonStartMinute + 30, policy.eveningStartMinute + 30,
                policy.afternoonStartMinute + 90};
        for (int i = 0; i < foods.size(); i++) {
            // Mục tiêu của bữa thứ i.
            int target = targets[Math.min(i, targets.length - 1)];
            Place food = foods.get(i);
            // Vị trí chèn tốt nhất (mặc định cuối ngày).
            int bestPos = cur.size();
            // Độ lệch giờ nhỏ nhất so với mục tiêu.
            int bestGap = Integer.MAX_VALUE;
            // Tổng quãng đường nhỏ nhất, để phá hòa.
            double bestMeters = Double.MAX_VALUE;
            // Thử chèn vào mọi vị trí có thể.
            for (int pos = 0; pos <= cur.size(); pos++) {
                // Danh sách thử: chèn điểm ẩm thực vào vị trí pos.
                List<Place> trial = new ArrayList<>(cur);
                trial.add(pos, food);
                // Giờ đến điểm ẩm thực nếu chèn ở vị trí này.
                int arrival = buildItems(trial).get(pos).getArrivalMinutes();
                // Độ lệch so với giờ ăn mục tiêu.
                int gap = Math.abs(arrival - target);
                // Tổng quãng đường nếu chèn ở đây.
                double meters = totalMeters(trial);
                // Ưu tiên lệch giờ ít hơn; bằng nhau thì ưu tiên đường ngắn hơn.
                if (gap < bestGap || (gap == bestGap && meters < bestMeters)) {
                    bestGap = gap;
                    bestMeters = meters;
                    bestPos = pos;
                }
            }
            // Chèn thật vào vị trí tốt nhất.
            cur.add(bestPos, food);
        }
        return cur;
    }

    /** Tổng quãng đường theo thứ tự đã cho. */
    private double totalMeters(List<Place> ordered) {
        double sum = 0;
        for (int k = 1; k < ordered.size(); k++) {
            sum += calculator.meters(ordered.get(k - 1), ordered.get(k));
        }
        return sum;
    }

    /**
     * Kiểm tra khả thi: tổng (tham quan + di chuyển) không được vượt thời gian khả dụng của ngày. Vượt thì bỏ
     * điểm tham quan cuối ngày (giữ bữa ăn; chỉ bỏ điểm ẩm thực khi không còn điểm tham quan nào để bỏ) cho đến khi
     * vừa, luôn giữ lại ít nhất một điểm. Điểm bị bỏ được ghi vào {@code droppedOut} để xếp sang ngày khác.
     */
    // Vòng lặp: dựng lịch; nếu vừa thì trả về; không thì bỏ một điểm rồi thử lại. Ưu tiên bỏ điểm tham
    // quan cuối ngày (giữ bữa ăn), chỉ bỏ điểm ẩm thực khi hết điểm tham quan; luôn giữ ít nhất 1 điểm.
    List<ScheduleItem> fitToDay(List<Place> ordered, List<Place> droppedOut) {
        // Danh sách đang thử, sẽ bị bớt dần.
        List<Place> cur = new ArrayList<>(ordered);
        // Lặp tới khi lịch vừa hoặc chỉ còn một điểm.
        while (true) {
            List<ScheduleItem> items = buildItems(cur);
            // Điều kiện dừng: chỉ còn một điểm, hoặc tổng thời gian (tham quan + di chuyển) không vượt
            // thời gian khả dụng của ngày.
            if (cur.size() <= 1 || new DailySchedule(1, items).getTotalMinutes() <= policy.dayMinutes()) {
                return items;
            }
            // Điểm sẽ bỏ; mặc định là điểm cuối.
            int remove = cur.size() - 1;
            // Duyệt từ cuối lên tìm điểm tham quan đầu tiên (không phải ẩm thực) để bỏ.
            for (int k = cur.size() - 1; k >= 0; k--) {
                if (!cur.get(k).isFood()) {
                    remove = k;
                    break;
                }
            }
            // Bỏ điểm đó và ghi vào danh sách điểm bị cắt để xếp sang ngày khác.
            droppedOut.add(cur.remove(remove));
        }
    }

    // Bản tiện lợi khi không cần biết điểm nào bị bỏ (dùng cho test).
    List<ScheduleItem> fitToDay(List<Place> ordered) {
        return fitToDay(ordered, new ArrayList<Place>());
    }
}
