package com.roamroots.app.planner.data.generator;

import com.roamroots.app.catalog.domain.Place;
import com.roamroots.app.planner.domain.generator.ItineraryGenerator;
import com.roamroots.app.planner.domain.generator.PlaceScorer;
import com.roamroots.app.planner.domain.model.DraftPlan;
import com.roamroots.app.planner.domain.model.GenerationException;
import com.roamroots.app.planner.domain.model.PlanError;
import com.roamroots.app.planner.domain.model.PlanSource;
import com.roamroots.app.planner.domain.model.TravelStyle;
import com.roamroots.app.planner.domain.model.TripRequest;
import com.roamroots.app.planner.domain.policy.TravelPolicy;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Thuật toán nội bộ: luôn tạo được bản nháp hợp lệ mà KHÔNG cần mạng. Là "lõi" của Planner;
 * AI chỉ là lớp tùy chọn đặt lên trên.
 *
 * <ol>
 *   <li>Chấm điểm và xếp hạng ứng viên ({@link PlaceScorer}).</li>
 *   <li>Tách điểm tham quan và điểm ẩm thực. Tham quan chia ĐỀU các ngày (các ngày chênh nhau tối đa một điểm);
 *       ẩm thực chỉ là bữa ăn: mỗi ngày nhận số bữa cố định ({@code mealsPerDay}) ở điểm gần nhất, không có ngày toàn món ăn.
 *       Thiếu điểm tham quan cho mỗi ngày thì dùng cách chung cũ (chọn top theo điểm số).</li>
 *   <li>Gom cụm k-means theo tọa độ với k = số ngày (khởi tạo tâm theo điểm xa nhất): mỗi cụm là một
 *       ngày nên cả ngày tập trung một khu, giảm di chuyển.</li>
 *   <li>Cân bằng số điểm mỗi ngày: ngày quá dài thì chuyển bớt, ngày quá thưa thì bù thêm điểm gần đó.</li>
 *   <li>Bảo đảm mỗi ngày có điểm ẩm thực nếu dữ liệu cho phép.</li>
 * </ol>
 * Không dùng số ngẫu nhiên: cùng đầu vào luôn cho cùng kết quả (dễ test và tái lập lỗi).
 */
public class RuleBasedItineraryGenerator implements ItineraryGenerator {
    // Một độ vĩ độ dài khoảng 110,574 km (gần như hằng số).
    private static final double METERS_PER_DEG_LAT = 110_574.0;
    // Một độ kinh độ ở xích đạo dài 111,32 km; càng xa xích đạo càng ngắn (nhân với cos của vĩ độ, xem
    // Projector).
    private static final double METERS_PER_DEG_LNG_EQ = 111_320.0;

    // Chấm điểm địa điểm theo yêu cầu (phong cách, sở thích, đánh giá...).
    private final PlaceScorer scorer;
    // Tham số chính sách: số điểm mỗi ngày, số bữa ăn, bán kính bù, số vòng lặp k-means...
    private final TravelPolicy policy;

    // Nhận hai phụ thuộc.
    public RuleBasedItineraryGenerator(PlaceScorer scorer, TravelPolicy policy) {
        this.scorer = scorer;
        this.policy = policy;
    }

    // Quyết định cách chia: nếu có thể thì chia đều điểm tham quan cho các ngày và coi điểm ẩm thực là
    // bữa ăn (generateBalanced); không đủ điểm tham quan thì dùng cách chung (generateGeneral).
    @Override
    public DraftPlan generate(TripRequest request, List<Place> candidates) throws GenerationException {
        // Không có địa điểm nào để chọn: không thể lập lịch trình.
        if (candidates.isEmpty()) {
            throw new GenerationException(PlanError.NOT_ENOUGH_PLACES);
        }
        // Số ngày của chuyến đi.
        int days = request.getDays();
        // Danh sách địa điểm xếp từ điểm cao xuống thấp.
        List<Place> ranked = scorer.rank(candidates, request);

        // Điểm tham quan (không phải ẩm thực), vẫn theo thứ tự điểm số.
        List<Place> sights = new ArrayList<>();
        // Điểm ẩm thực, vẫn theo thứ tự điểm số.
        List<Place> foods = new ArrayList<>();
        for (Place p : ranked) {
            // Tách mỗi điểm vào đúng danh sách.
            (p.isFood() ? foods : sights).add(p);
        }
        // Số bữa ăn mỗi ngày.
        int meals = mealsPerDay(request);
        // Cách chính: điểm tham quan chia đều các ngày, điểm ẩm thực chỉ là bữa ăn của từng ngày. Cần ít nhất
        // một điểm tham quan mỗi ngày; thiếu (ví dụ chuyến chỉ toàn ẩm thực) thì dùng cách chung bên dưới.
        // Cần ít nhất một điểm tham quan mỗi ngày; đủ thì dùng cách chia đều.
        if (meals > 0 && sights.size() >= days) {
            return generateBalanced(days, meals, sights, foods, ranked);
        }
        // Không đủ điểm tham quan: dùng cách chung, chọn thẳng top điểm số.
        return generateGeneral(days, ranked);
    }

    // Số bữa mỗi ngày theo chính sách; phong cách ẩm thực được thêm một bữa; không vượt quá (số điểm
    // mục tiêu - 1) để mỗi ngày còn chỗ cho điểm tham quan.
    private int mealsPerDay(TripRequest request) {
        // Số bữa mặc định.
        int meals = policy.mealsPerDay;
        if (meals > 0 && request.getStyle() == TravelStyle.AM_THUC) {
            // Chuyến ẩm thực: thêm một bữa mỗi ngày.
            meals++; // chuyến ẩm thực: thêm một bữa mỗi ngày
        }
        // Kẹp trên và không để âm.
        return Math.min(meals, Math.max(0, policy.targetPlacesPerDay - 1));
    }

    /**
     * Tham quan chia đều: mỗi ngày tối đa (target - meals) điểm tham quan, các ngày chênh nhau không quá một điểm;
     * sau đó mỗi ngày nhận đúng {@code meals} điểm ẩm thực gần tâm ngày nhất (mỗi điểm dùng một lần).
     */
    // Các bước: (1) chọn các điểm tham quan tốt nhất đủ cho mọi ngày; (2) gom cụm theo vị trí, mỗi cụm
    // một ngày; (3) cân bằng số điểm mỗi cụm; (4) bù cho ngày quá ít điểm; (5) gán bữa ăn gần tâm mỗi
    // ngày.
    private DraftPlan generateBalanced(int days, int meals, List<Place> sights, List<Place> foods,
                                       List<Place> ranked) {
        // Số điểm tham quan mỗi ngày = mục tiêu số điểm - số bữa (tối thiểu 1).
        int sightsPerDay = Math.max(1, policy.targetPlacesPerDay - meals);
        // Lấy các điểm tham quan điểm cao nhất, tối đa days x sightsPerDay.
        List<Place> chosen = new ArrayList<>(sights.subList(0, Math.min(days * sightsPerDay, sights.size())));
        // Bộ chiếu tọa độ địa lý sang mét để tính khoảng cách phẳng.
        Projector proj = new Projector(chosen);
        // Gom cụm k-means: mỗi cụm là một ngày, các điểm trong cụm ở gần nhau.
        List<List<Place>> clusters = clusterByDay(chosen, days, proj);
        // Sức chứa mỗi ngày = làm tròn lên (số điểm / số ngày), để các ngày chênh nhau tối đa một điểm.
        int capacity = (chosen.size() + days - 1) / days;
        // Chuyển bớt điểm từ cụm đông sang cụm thưa.
        balanceToCapacity(clusters, capacity, proj);
        // Bù thêm điểm tham quan cho ngày còn quá ít.
        topUpSightsOnly(clusters, sights, proj);
        // Thêm điểm ẩm thực làm bữa ăn cho từng ngày.
        assignMeals(clusters, foods, meals, proj);
        // Đóng gói bản nháp, đánh dấu nguồn là thuật toán (RULE).
        return new DraftPlan(clusters, PlanSource.RULE);
    }

    /** Cách chung (không tách tham quan/ẩm thực), dùng khi không đủ điểm tham quan cho mỗi ngày. */
    // Chọn top điểm số (có giữ chỗ cho điểm ẩm thực) -> gom cụm -> cân bằng -> bù ngày thưa -> bảo đảm
    // mỗi ngày có điểm ẩm thực.
    private DraftPlan generateGeneral(int days, List<Place> ranked) {
        // Tổng số điểm cần chọn, không vượt số ứng viên có.
        int target = Math.min(days * policy.targetPlacesPerDay, ranked.size());
        // Chọn điểm: ưu tiên giữ chỗ cho điểm ẩm thực rồi lấy điểm cao nhất.
        List<Place> selected = selectTop(ranked, target, days);
        Projector proj = new Projector(selected);
        List<List<Place>> clusters = clusterByDay(selected, days, proj);
        // Chia lại cụm quá dài.
        rebalance(clusters, proj);
        // Bù thêm cho ngày quá ít điểm.
        topUpSparseDays(clusters, ranked, proj);
        // Mỗi ngày có ít nhất một chỗ ăn nếu dữ liệu cho phép.
        ensureFoodPerDay(clusters, ranked, proj);
        return new DraftPlan(clusters, PlanSource.RULE);
    }

    // ------------------------------------------------------------------ chia đều và bữa ăn

    /**
     * Cụm nào vượt {@code capacity} thì chuyển điểm xa tâm nhất sang cụm gần nhất còn chỗ; cụm rỗng thì lấy điểm
     * xa tâm nhất của cụm đông nhất. Kết quả: các ngày chênh nhau không quá một điểm tham quan.
     */
    // Giai đoạn 1: khi còn cụm vượt capacity, chuyển điểm xa tâm nhất của nó sang cụm gần nhất còn chỗ.
    // Giai đoạn 2: cụm rỗng thì lấy điểm xa tâm nhất từ cụm đông nhất. guard giới hạn 1000 vòng để chắc
    // chắn không lặp vô hạn.
    void balanceToCapacity(List<List<Place>> clusters, int capacity, Projector proj) {
        // Giai đoạn 1 (cân bằng bớt cụm đông). guard là chốt an toàn chống vòng lặp vô hạn.
        for (int guard = 0; guard < 1000; guard++) {
            // Chỉ số cụm đang vượt sức chứa (-1: không có).
            int over = -1;
            for (int c = 0; c < clusters.size(); c++) {
                // Cụm này đông quá mức cho phép.
                if (clusters.get(c).size() > capacity) {
                    over = c;
                    break;
                }
            }
            // Không còn cụm nào vượt: xong giai đoạn 1.
            if (over < 0) {
                break;
            }
            // Điểm xa tâm nhất là điểm "lạc lõng" nhất, chuyển nó đi thì cụm gọn hơn.
            Place moving = farthestFromCentroid(clusters.get(over), proj);
            // Cụm đích (-1: chưa có).
            int dest = -1;
            // Khoảng cách tới tâm cụm đích tốt nhất.
            double best = Double.MAX_VALUE;
            for (int c = 0; c < clusters.size(); c++) {
                // Bỏ cụm xuất phát và các cụm đã đầy.
                if (c == over || clusters.get(c).size() >= capacity) {
                    continue;
                }
                // Khoảng cách từ điểm tới tâm cụm; cụm rỗng coi là 0 (rất gần) để ưu tiên lấp đầy ngày
                // trống.
                double d = clusters.get(c).isEmpty() ? 0 : dist(proj.xy(moving), centroid(clusters.get(c), proj));
                if (d < best) {
                    best = d;
                    dest = c;
                }
            }
            // Không cụm nào còn chỗ: dừng.
            if (dest < 0) {
                break;
            }
            // Chuyển điểm sang cụm đích.
            clusters.get(over).remove(moving);
            clusters.get(dest).add(moving);
        }
        // Giai đoạn 2: tìm cụm rỗng để bù.
        for (int c = 0; c < clusters.size(); c++) {
            if (!clusters.get(c).isEmpty()) {
                continue;
            }
            // Cụm "cho" điểm: cụm đông nhất có hơn 1 điểm.
            int donor = -1;
            for (int d = 0; d < clusters.size(); d++) {
                // Chỉ lấy từ cụm còn hơn một điểm để không làm cụm đó rỗng.
                if (clusters.get(d).size() > 1
                        && (donor < 0 || clusters.get(d).size() > clusters.get(donor).size())) {
                    donor = d;
                }
            }
            if (donor < 0) {
                break;
            }
            Place moving = farthestFromCentroid(clusters.get(donor), proj);
            clusters.get(donor).remove(moving);
            clusters.get(c).add(moving);
        }
    }

    /** Ngày còn quá ít điểm: bù bằng điểm tham quan CHƯA chọn, gần tâm ngày nhất, trong bán kính cho phép. */
    // Với mỗi ngày còn ít hơn số điểm tham quan tối thiểu: lặp lấy điểm tham quan chưa dùng gần tâm
    // ngày nhất trong bán kính bù, tới khi đủ hoặc hết ứng viên gần.
    private void topUpSightsOnly(List<List<Place>> clusters, List<Place> sights, Projector proj) {
        // Số điểm tham quan tối thiểu mỗi ngày = tối thiểu điểm trừ số bữa (ít nhất 1).
        int minSights = Math.max(1, policy.minPlacesPerDay - policy.mealsPerDay);
        for (List<Place> day : clusters) {
            // Ngày chưa rỗng mà còn thiếu điểm.
            while (!day.isEmpty() && day.size() < minSights) {
                // Tâm của ngày (trung bình tọa độ các điểm).
                double[] centre = centroid(day, proj);
                // Ứng viên tốt nhất.
                Place best = null;
                // Khoảng cách của ứng viên tốt nhất (chỉ có nghĩa khi best khác null).
                double bestDist = 0;
                for (Place p : sights) {
                    // Điểm đã thuộc một ngày nào đó: bỏ qua.
                    if (isInAny(clusters, p)) {
                        continue;
                    }
                    // Khoảng cách từ điểm tới tâm ngày.
                    double d = dist(proj.xy(p), centre);
                    // Trong bán kính cho phép và gần hơn ứng viên hiện tại thì chọn. Giới hạn bán kính
                    // để không kéo điểm quá xa.
                    if (d <= policy.topUpRadiusMeters && (best == null || d < bestDist)) {
                        best = p;
                        bestDist = d;
                    }
                }
                // Không còn ứng viên đủ gần: dừng bù cho ngày này.
                if (best == null) {
                    break;
                }
                // Thêm điểm vào ngày.
                day.add(best);
            }
        }
    }

    /**
     * Gán điểm ẩm thực cho từng ngày theo vòng: vòng 1 cho bữa chính, vòng sau cho bữa thêm. Mỗi ngày lấy điểm chưa
     * dùng gần tâm ngày nhất. Bữa đầu tiên được phép xa tới 2 lần bán kính bù (để ngày nào cũng có chỗ ăn),
     * các bữa thêm chỉ trong bán kính bù. Thiếu điểm ẩm thực thì ngày đó ít bữa hơn, không kéo điểm quá xa.
     */
    // Gán bữa theo vòng: vòng 1 cho bữa chính (bán kính rộng gấp đôi để ngày nào cũng có chỗ ăn), các
    // vòng sau cho bữa thêm (bán kính bình thường). Điểm ẩm thực đã gán không dùng lại.
    void assignMeals(List<List<Place>> clusters, List<Place> foods, int meals, Projector proj) {
        // Các điểm ẩm thực đã gán cho một ngày nào đó.
        java.util.Set<Place> used = new java.util.HashSet<>();
        // Mỗi vòng thêm một bữa cho mỗi ngày.
        for (int round = 0; round < meals; round++) {
            // Bán kính tìm điểm ẩm thực: bữa đầu 2 lần bán kính bù, bữa thêm 1 lần.
            double radius = round == 0 ? policy.topUpRadiusMeters * 2 : policy.topUpRadiusMeters;
            for (List<Place> day : clusters) {
                // Ngày rỗng hoặc đã đủ số điểm tối đa thì bỏ qua.
                if (day.isEmpty() || day.size() >= policy.maxPlacesPerDay) {
                    continue;
                }
                double[] centre = centroid(day, proj);
                Place best = null;
                double bestDist = 0;
                // Duyệt điểm ẩm thực chưa dùng, chọn cái gần tâm ngày nhất trong bán kính.
                for (Place f : foods) {
                    // Đã gán cho ngày khác.
                    if (used.contains(f)) {
                        continue;
                    }
                    double d = dist(proj.xy(f), centre);
                    if (d <= radius && (best == null || d < bestDist)) {
                        best = f;
                        bestDist = d;
                    }
                }
                // Tìm được: ghi nhận đã dùng và thêm vào ngày. Không tìm được thì ngày đó ít bữa hơn
                // thay vì kéo điểm quá xa.
                if (best != null) {
                    used.add(best);
                    day.add(best);
                }
            }
        }
    }

    // ------------------------------------------------------------------ chọn điểm

    /** Lấy điểm cao nhất tới {@code target}; trước hết giữ chỗ cho tối đa {@code days} điểm ẩm thực. */
    // Bước 1: giữ chỗ cho tối đa "days" điểm ẩm thực điểm cao nhất (mỗi ngày ít nhất một chỗ ăn). Bước
    // 2: lấp đầy tới target bằng điểm cao nhất còn lại. LinkedHashSet vừa loại trùng vừa giữ thứ tự.
    List<Place> selectTop(List<Place> ranked, int target, int days) {
        // Tập điểm đã chọn.
        Set<Place> chosen = new LinkedHashSet<>();
        // Số chỗ giữ cho điểm ẩm thực.
        int foodQuota = Math.min(days, target);
        for (Place p : ranked) {
            if (chosen.size() >= foodQuota) {
                break;
            }
            if (p.isFood()) {
                chosen.add(p);
            }
        }
        for (Place p : ranked) {
            if (chosen.size() >= target) {
                break;
            }
            chosen.add(p);
        }
        return new ArrayList<>(chosen);
    }

    // ------------------------------------------------------------------ gom cụm k-means

    /** Gom k cụm (k = số ngày). Trả đúng k danh sách (có thể rỗng nếu ít điểm hơn k). */
    // K-means: (1) chọn k tâm ban đầu xa nhau; (2) gán mỗi điểm vào tâm gần nhất; (3) tính lại tâm bằng
    // trung bình; lặp tới khi không điểm nào đổi cụm hoặc hết số vòng tối đa. Không dùng số ngẫu nhiên
    // nên cùng đầu vào luôn cho cùng kết quả.
    List<List<Place>> clusterByDay(List<Place> places, int k, Projector proj) {
        // Kết quả: đúng k danh sách (có thể rỗng).
        List<List<Place>> out = new ArrayList<>();
        for (int i = 0; i < k; i++) {
            out.add(new ArrayList<Place>());
        }
        int n = places.size();
        // Không có điểm: trả k danh sách rỗng.
        if (n == 0) {
            return out;
        }
        // Một ngày: tất cả vào một cụm.
        if (k == 1) {
            out.get(0).addAll(places);
            return out;
        }
        // Ít điểm hơn hoặc bằng số ngày: mỗi điểm một ngày, không cần gom cụm.
        if (n <= k) {
            for (int i = 0; i < n; i++) {
                out.get(i).add(places.get(i));
            }
            return out;
        }

        // Tọa độ phẳng (mét) của từng điểm.
        double[][] pts = new double[n][];
        for (int i = 0; i < n; i++) {
            pts[i] = proj.xy(places.get(i));
        }
        // Tâm khởi tạo.
        double[][] cent = initCentroids(pts, k);
        // Điểm i đang thuộc cụm nào (-1: chưa gán).
        int[] assign = new int[n];
        // Đặt -1 để lần gán đầu tiên luôn được tính là "có thay đổi".
        java.util.Arrays.fill(assign, -1);

        // Giới hạn số vòng lặp.
        for (int iter = 0; iter < policy.kmeansMaxIterations; iter++) {
            // Có điểm nào đổi cụm trong vòng này không.
            boolean changed = false;
            for (int i = 0; i < n; i++) {
                // Cụm có tâm gần điểm nhất.
                int c = nearest(pts[i], cent);
                if (assign[i] != c) {
                    assign[i] = c;
                    changed = true;
                }
            }
            // Hội tụ: không điểm nào đổi, dừng.
            if (!changed) {
                break;
            }
            for (int c = 0; c < k; c++) {
                // Tổng x của các điểm trong cụm c.
                double sx = 0;
                double sy = 0;
                int cnt = 0;
                for (int i = 0; i < n; i++) {
                    if (assign[i] == c) {
                        sx += pts[i][0];
                        sy += pts[i][1];
                        cnt++;
                    }
                }
                // Cụm có điểm thì tâm mới là trung bình; cụm rỗng giữ tâm cũ.
                if (cnt > 0) {
                    cent[c] = new double[]{sx / cnt, sy / cnt};
                }
            }
        }
        for (int i = 0; i < n; i++) {
            // Đưa từng điểm vào danh sách của cụm đã gán.
            out.get(assign[i]).add(places.get(i));
        }
        return out;
    }

    /** Khởi tạo tâm: điểm xa trọng tâm chung nhất, rồi lần lượt điểm xa nhất so với các tâm đã chọn. */
    // Cách chọn tâm (farthest-first): tâm đầu là điểm xa trọng tâm chung nhất; mỗi tâm tiếp theo là
    // điểm có khoảng cách tới tâm gần nhất đã chọn LỚN NHẤT. Nhờ vậy các tâm rải đều và kết quả ổn
    // định.
    private static double[][] initCentroids(double[][] pts, int k) {
        int n = pts.length;
        double mx = 0;
        double my = 0;
        for (double[] p : pts) {
            mx += p[0];
            my += p[1];
        }
        // Trọng tâm chung của mọi điểm.
        double[] mean = {mx / n, my / n};
        // Danh sách k tâm.
        double[][] cent = new double[k][];
        // Chỉ số điểm xa trọng tâm nhất.
        int first = 0;
        for (int i = 1; i < n; i++) {
            if (dist(pts[i], mean) > dist(pts[first], mean)) {
                first = i;
            }
        }
        // Tâm thứ nhất (sao chép để sau này sửa tâm không đổi điểm gốc).
        cent[0] = pts[first].clone();
        // Chọn lần lượt các tâm còn lại.
        for (int c = 1; c < k; c++) {
            // Điểm xa nhất so với các tâm đã có.
            int far = 0;
            // Khoảng cách tới tâm gần nhất của điểm far; -1 để điểm đầu tiên luôn thắng.
            double farDist = -1;
            for (int i = 0; i < n; i++) {
                // Khoảng cách từ điểm i tới tâm gần nhất trong số đã chọn.
                double minD = Double.MAX_VALUE;
                for (int j = 0; j < c; j++) {
                    minD = Math.min(minD, dist(pts[i], cent[j]));
                }
                // Điểm này "xa mọi tâm" hơn điểm tốt nhất hiện tại thì cập nhật.
                if (minD > farDist) {
                    farDist = minD;
                    far = i;
                }
            }
            cent[c] = pts[far].clone();
        }
        return cent;
    }

    // ------------------------------------------------------------------ cân bằng

    /**
     * Cụm vượt maxPlacesPerDay: chuyển điểm xa tâm nhất sang cụm gần nhất còn chỗ.
     * Cụm rỗng: lấy điểm xa tâm nhất của cụm đông nhất.
     */
    // Giống balanceToCapacity nhưng ngưỡng là maxPlacesPerDay của chính sách và chọn cụm đích bằng
    // nearestClusterWithRoom.
    void rebalance(List<List<Place>> clusters, Projector proj) {
        for (int guard = 0; guard < 1000; guard++) {
            int over = -1;
            for (int c = 0; c < clusters.size(); c++) {
                if (clusters.get(c).size() > policy.maxPlacesPerDay) {
                    over = c;
                    break;
                }
            }
            if (over < 0) {
                break;
            }
            Place moving = farthestFromCentroid(clusters.get(over), proj);
            int dest = nearestClusterWithRoom(clusters, over, moving, proj);
            if (dest < 0) {
                break;
            }
            clusters.get(over).remove(moving);
            clusters.get(dest).add(moving);
        }
        for (int c = 0; c < clusters.size(); c++) {
            if (!clusters.get(c).isEmpty()) {
                continue;
            }
            int donor = -1;
            for (int d = 0; d < clusters.size(); d++) {
                if (clusters.get(d).size() > 1
                        && (donor < 0 || clusters.get(d).size() > clusters.get(donor).size())) {
                    donor = d;
                }
            }
            if (donor < 0) {
                break;
            }
            Place moving = farthestFromCentroid(clusters.get(donor), proj);
            clusters.get(donor).remove(moving);
            clusters.get(c).add(moving);
        }
    }

    /**
     * Ngày có ít hơn minPlacesPerDay điểm (thường là khu xa trung tâm, ít điểm điểm cao) được bù bằng các
     * ứng viên CHƯA chọn gần tâm ngày đó nhất. Chỉ lấy trong bán kính topUpRadiusMeters để không kéo điểm
     * quá xa cho đủ số: thà ngày ngắn còn hơn ngày chạy xuyên thành phố.
     */
    // Ngày ít điểm (thường ở khu xa trung tâm) được bù bằng ứng viên chưa chọn gần tâm ngày nhất, chỉ
    // trong bán kính cho phép: thà ngày ngắn còn hơn ngày chạy xuyên thành phố.
    void topUpSparseDays(List<List<Place>> clusters, List<Place> ranked, Projector proj) {
        for (List<Place> day : clusters) {
            if (day.isEmpty()) {
                continue;
            }
            while (day.size() < policy.minPlacesPerDay && day.size() < policy.maxPlacesPerDay) {
                double[] centre = centroid(day, proj);
                Place best = null;
                double bestDist = 0;
                for (Place p : ranked) {
                    if (isInAny(clusters, p)) {
                        continue;
                    }
                    double d = dist(proj.xy(p), centre);
                    if (d <= policy.topUpRadiusMeters && (best == null || d < bestDist)) {
                        best = p;
                        bestDist = d;
                    }
                }
                if (best == null) {
                    break;
                }
                day.add(best);
            }
        }
    }

    /** Mỗi ngày nên có ít nhất một điểm ẩm thực (nếu dữ liệu cho phép), để có chỗ ăn Trưa/Tối. */
    // Mỗi ngày chưa có điểm ẩm thực thì: cách 1 mượn một điểm ẩm thực từ ngày khác có từ 2 điểm ẩm thực
    // trở lên (chọn cái gần tâm ngày này nhất); không được thì cách 2 lấy điểm ẩm thực chưa dùng gần
    // nhất. Ngày đầy thì bỏ điểm tham quan xếp hạng thấp nhất để nhường chỗ.
    void ensureFoodPerDay(List<List<Place>> clusters, List<Place> ranked, Projector proj) {
        for (int c = 0; c < clusters.size(); c++) {
            // Ngày đang xét.
            List<Place> day = clusters.get(c);
            // Ngày rỗng hoặc đã có chỗ ăn: bỏ qua.
            if (day.isEmpty() || containsFood(day)) {
                continue;
            }
            // Tâm của ngày.
            double[] centroid = centroid(day, proj);

            // Cách 1: mượn một điểm ẩm thực từ ngày nào có từ hai điểm ẩm thực trở lên.
            // Điểm ẩm thực sẽ thêm vào ngày.
            Place borrowed = null;
            // Ngày cho mượn (-1 nếu lấy từ điểm chưa chọn).
            int from = -1;
            for (int d = 0; d < clusters.size(); d++) {
                // Chỉ mượn từ ngày khác mà sau khi cho vẫn còn ít nhất một điểm ẩm thực.
                if (d == c || countFood(clusters.get(d)) < 2) {
                    continue;
                }
                for (Place p : clusters.get(d)) {
                    if (p.isFood() && (borrowed == null
                            || dist(proj.xy(p), centroid) < dist(proj.xy(borrowed), centroid))) {
                        borrowed = p;
                        from = d;
                    }
                }
            }
            // Cách 1 không được: dùng cách 2.
            if (borrowed == null) {
                // Cách 2: lấy điểm ẩm thực chưa được chọn, gần tâm ngày này nhất.
                for (Place p : ranked) {
                    if (p.isFood() && !isInAny(clusters, p) && (borrowed == null
                            || dist(proj.xy(p), centroid) < dist(proj.xy(borrowed), centroid))) {
                        borrowed = p;
                    }
                }
            }
            // Vẫn không có điểm ẩm thực nào để thêm.
            if (borrowed == null) {
                continue; // dữ liệu không có điểm ẩm thực nào để thêm
            }
            // Nếu mượn từ ngày khác thì gỡ khỏi ngày đó.
            if (from >= 0) {
                clusters.get(from).remove(borrowed);
            }
            // Ngày đã đầy thì bỏ điểm tham quan xếp hạng thấp nhất để nhường chỗ.
            if (day.size() >= policy.maxPlacesPerDay) {
                day.remove(lowestRankedNonFood(day, ranked)); // nhường chỗ cho điểm ẩm thực
            }
            day.add(borrowed);
        }
    }

    // ------------------------------------------------------------------ tiện ích

    /** Điểm xa tâm nhất trong ngày (dùng để chuyển đi khi ngày quá đông). */
    private Place farthestFromCentroid(List<Place> day, Projector proj) {
        double[] c = centroid(day, proj);
        Place far = day.get(0);
        for (Place p : day) {
            if (dist(proj.xy(p), c) > dist(proj.xy(far), c)) {
                far = p;
            }
        }
        return far;
    }

    /**
     * Cụm gần điểm p nhất mà còn chỗ (không tính cụm exclude); cụm rỗng coi như khoảng cách 0. Trả -1
     * nếu không cụm nào còn chỗ.
     */
    private int nearestClusterWithRoom(List<List<Place>> clusters, int exclude, Place p, Projector proj) {
        int best = -1;
        double bestDist = Double.MAX_VALUE;
        for (int c = 0; c < clusters.size(); c++) {
            if (c == exclude || clusters.get(c).size() >= policy.maxPlacesPerDay) {
                continue;
            }
            double d = clusters.get(c).isEmpty() ? 0 : dist(proj.xy(p), centroid(clusters.get(c), proj));
            if (d < bestDist) {
                bestDist = d;
                best = c;
            }
        }
        return best;
    }

    /**
     * Điểm tham quan xếp hạng thấp nhất trong ngày (chỉ số lớn nhất trong ranked); không có thì lấy
     * điểm cuối.
     */
    private static Place lowestRankedNonFood(List<Place> day, List<Place> ranked) {
        Place worst = null;
        int worstIdx = -1;
        for (Place p : day) {
            if (!p.isFood() && ranked.indexOf(p) > worstIdx) {
                worst = p;
                worstIdx = ranked.indexOf(p);
            }
        }
        return worst != null ? worst : day.get(day.size() - 1);
    }

    /** Ngày có điểm ẩm thực không. */
    private static boolean containsFood(List<Place> day) {
        return countFood(day) > 0;
    }

    /** Số điểm ẩm thực trong ngày. */
    private static int countFood(List<Place> day) {
        int n = 0;
        for (Place p : day) {
            if (p.isFood()) {
                n++;
            }
        }
        return n;
    }

    /** Điểm đã thuộc một ngày nào đó chưa. */
    private static boolean isInAny(List<List<Place>> clusters, Place p) {
        for (List<Place> c : clusters) {
            if (c.contains(p)) {
                return true;
            }
        }
        return false;
    }

    /** Tâm = trung bình tọa độ x và y của các điểm trong ngày. */
    private static double[] centroid(List<Place> day, Projector proj) {
        double sx = 0;
        double sy = 0;
        for (Place p : day) {
            double[] xy = proj.xy(p);
            sx += xy[0];
            sy += xy[1];
        }
        return new double[]{sx / day.size(), sy / day.size()};
    }

    /** Chỉ số tâm gần điểm p nhất. */
    private static int nearest(double[] p, double[][] cent) {
        int best = 0;
        for (int c = 1; c < cent.length; c++) {
            if (dist(p, cent[c]) < dist(p, cent[best])) {
                best = c;
            }
        }
        return best;
    }

    /** Khoảng cách Euclid trên mặt phẳng (đơn vị mét sau khi chiếu). */
    private static double dist(double[] a, double[] b) {
        double dx = a[0] - b[0];
        double dy = a[1] - b[1];
        return Math.sqrt(dx * dx + dy * dy);
    }

    /** Chiếu kinh/vĩ độ sang mét theo vĩ độ trung bình để k-means dùng khoảng cách Euclid. */
    // Vì sao cần: kinh độ và vĩ độ có độ dài khác nhau nên không thể tính khoảng cách trực tiếp. Chiếu
    // sang mét bằng vĩ độ trung bình thì khoảng cách Euclid đủ chính xác cho thành phố nhỏ như TP.HCM.
    static final class Projector {
        // cos của vĩ độ trung bình: hệ số co ngắn kinh độ theo vĩ độ.
        private final double cosLat;

        Projector(List<Place> places) {
            double sum = 0;
            for (Place p : places) {
                sum += p.getLatitude();
            }
            // Vĩ độ trung bình; rỗng thì dùng 10,78 (TP.HCM).
            double meanLat = places.isEmpty() ? 10.78 : sum / places.size();
            this.cosLat = Math.cos(Math.toRadians(meanLat));
        }

        // Tọa độ (x, y) tính bằng mét: x = kinh độ x 111,32 km x cosLat; y = vĩ độ x 110,574 km.
        double[] xy(Place p) {
            return new double[]{p.getLongitude() * METERS_PER_DEG_LNG_EQ * cosLat,
                    p.getLatitude() * METERS_PER_DEG_LAT};
        }
    }
}
