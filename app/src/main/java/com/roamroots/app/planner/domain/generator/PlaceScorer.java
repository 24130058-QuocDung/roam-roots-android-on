package com.roamroots.app.planner.domain.generator;

import com.roamroots.app.catalog.domain.Interest;
import com.roamroots.app.catalog.domain.Place;
import com.roamroots.app.planner.domain.model.TripRequest;
import com.roamroots.app.planner.domain.policy.BudgetPolicy;

import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.ArrayList;

/**
 * Chấm điểm một địa điểm theo yêu cầu: score = wMatch × match + wRating × rating/5 + wAfford × afford.
 * Dùng chung cho thuật toán nội bộ và để rút gọn danh sách ứng viên gửi lên AI.
 *
 * <p>Trọng số truyền qua constructor nên đổi/thử trọng số khác không cần sửa công thức.
 * Giá trị mặc định (0,5 / 0,3 / 0,2) là giá trị khởi đầu.</p>
 */
public class PlaceScorer {
    /** Điểm đánh giá giả định cho địa điểm mới chưa có rating, để không bị phạt oan. */
    static final double NEUTRAL_RATING = 3.5;

    private final double wMatch;
    private final double wRating;
    private final double wAfford;
    private final BudgetPolicy budgetPolicy;

    public PlaceScorer(BudgetPolicy budgetPolicy) {
        this(0.5, 0.3, 0.2, budgetPolicy);
    }

    public PlaceScorer(double wMatch, double wRating, double wAfford, BudgetPolicy budgetPolicy) {
        this.wMatch = wMatch;
        this.wRating = wRating;
        this.wAfford = wAfford;
        this.budgetPolicy = budgetPolicy;
    }

    public double score(Place place, TripRequest request) {
        double match = matchRatio(place, request);
        double rating = (place.getRating() > 0 ? place.getRating() : NEUTRAL_RATING) / 5.0;
        int allowed = budgetPolicy.allowedPriceLevel(request.getBudgetPerPersonPerDay());
        double afford = place.getPriceLevel() <= allowed ? 1.0 : 0.5;
        return wMatch * match + wRating * rating + wAfford * afford;
    }

    /** Tỷ lệ sở thích trùng; bằng 1 nếu người dùng không chọn sở thích nào. */
    private static double matchRatio(Place place, TripRequest request) {
        if (request.getInterests().isEmpty()) {
            return 1.0;
        }
        int hits = 0;
        for (Interest i : request.getInterests()) {
            if (i.matches(place)) {
                hits++;
            }
        }
        return (double) hits / request.getInterests().size();
    }

    /** Sắp giảm dần theo điểm; hòa thì theo id để kết quả ổn định (dễ test, dễ tái lập lỗi). */
    public List<Place> rank(List<Place> places, final TripRequest request) {
        List<Place> sorted = new ArrayList<>(places);
        final java.util.Map<String, Double> cache = new java.util.HashMap<>();
        for (Place p : sorted) {
            cache.put(p.getId(), score(p, request));
        }
        Collections.sort(sorted, new Comparator<Place>() {
            @Override
            public int compare(Place a, Place b) {
                int c = Double.compare(cache.get(b.getId()), cache.get(a.getId()));
                return c != 0 ? c : a.getId().compareTo(b.getId());
            }
        });
        return sorted;
    }
}
