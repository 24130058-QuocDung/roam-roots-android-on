package com.roamroots.app.planner.domain.policy;

/**
 * Toàn bộ hằng số điều chỉnh được của AI Planner. Là một đối tượng được tiêm (không phải hằng số
 * tĩnh) để: (1) unit test đổi giá trị dễ dàng, (2) sau này có thể nạp từ Remote Config hoặc đặt
 * riêng cho từng thành phố mà không sửa thuật toán.
 *
 * <p>MỌI GIÁ TRỊ MẶC ĐỊNH CHỈ LÀ GIÁ TRỊ KHỞI ĐẦU, cần hiệu chỉnh bằng đo đạc thực tế.</p>
 */
public final class TravelPolicy {
    // --- Di chuyển ---
    /** Hệ số đường vòng: đường thật dài hơn đường chim bay. */
    public final double detourFactor;
    public final double walkMaxMeters;
    public final double walkSpeedKmh;
    public final double motorbikeSpeedKmh;
    public final int parkingBufferMin;
    public final double costPerKmVnd;
    /** Số người ngồi chung một xe máy (để tính số xe cần thuê). */
    public final int personsPerMotorbike;
    /** Quãng đường ước tính một chiều từ chỗ ở tới điểm đầu/cuối ngày (chưa biết vị trí chỗ ở thật). */
    public final double lodgingTransferKm;
    /** Khoảng cách tối đa giữa hai điểm trong cùng một ngày; AI xếp xa hơn bị coi là không hợp lệ. */
    public final double maxDaySpanMeters;

    // --- Giờ trong ngày (phút kể từ 00:00) ---
    public final int dayStartMinute;
    public final int dayEndMinute;
    public final int noonStartMinute;
    public final int afternoonStartMinute;
    public final int eveningStartMinute;

    // --- Số lượng ---
    public final int maxPlacesPerDay;
    public final int targetPlacesPerDay;
    public final int minCandidatesPerDay;
    /** Số điểm ẩm thực (bữa chính) mỗi ngày; phần còn lại của targetPlacesPerDay là điểm tham quan. */
    public final int mealsPerDay;
    /** Ngày có ít điểm hơn mức này sẽ được bù thêm điểm gần đó (nếu còn ứng viên). */
    public final int minPlacesPerDay;
    /** Chỉ bù điểm trong bán kính này quanh tâm của ngày (mét), tránh kéo điểm quá xa cho đủ số. */
    public final double topUpRadiusMeters;
    public final int maxDays;
    public final int minTravelers;
    public final int maxTravelers;

    // --- Thuật toán ---
    public final int exactSearchLimit;
    public final int twoOptMaxPasses;
    public final int kmeansMaxIterations;
    public final boolean mealRuleEnabled;

    // --- AI ---
    /** Tỷ lệ tối thiểu số điểm AI trả về hợp lệ so với số điểm mục tiêu. */
    public final double minAiCoverage;
    /** Số ứng viên tối đa gửi lên AI (giữ prompt ngắn khi danh mục lớn). */
    public final int maxPromptCandidates;

    private TravelPolicy(Builder b) {
        this.detourFactor = b.detourFactor;
        this.walkMaxMeters = b.walkMaxMeters;
        this.walkSpeedKmh = b.walkSpeedKmh;
        this.motorbikeSpeedKmh = b.motorbikeSpeedKmh;
        this.parkingBufferMin = b.parkingBufferMin;
        this.costPerKmVnd = b.costPerKmVnd;
        this.personsPerMotorbike = b.personsPerMotorbike;
        this.lodgingTransferKm = b.lodgingTransferKm;
        this.maxDaySpanMeters = b.maxDaySpanMeters;
        this.dayStartMinute = b.dayStartMinute;
        this.dayEndMinute = b.dayEndMinute;
        this.noonStartMinute = b.noonStartMinute;
        this.afternoonStartMinute = b.afternoonStartMinute;
        this.eveningStartMinute = b.eveningStartMinute;
        this.maxPlacesPerDay = b.maxPlacesPerDay;
        this.targetPlacesPerDay = b.targetPlacesPerDay;
        this.minCandidatesPerDay = b.minCandidatesPerDay;
        this.mealsPerDay = b.mealsPerDay;
        this.minPlacesPerDay = b.minPlacesPerDay;
        this.topUpRadiusMeters = b.topUpRadiusMeters;
        this.maxDays = b.maxDays;
        this.minTravelers = b.minTravelers;
        this.maxTravelers = b.maxTravelers;
        this.exactSearchLimit = b.exactSearchLimit;
        this.twoOptMaxPasses = b.twoOptMaxPasses;
        this.kmeansMaxIterations = b.kmeansMaxIterations;
        this.mealRuleEnabled = b.mealRuleEnabled;
        this.minAiCoverage = b.minAiCoverage;
        this.maxPromptCandidates = b.maxPromptCandidates;
    }

    /** Số phút khả dụng trong một ngày (mặc định 08:00 đến 21:00 = 780 phút). */
    public int dayMinutes() {
        return dayEndMinute - dayStartMinute;
    }

    public static TravelPolicy defaults() {
        return new Builder().build();
    }

    public static Builder builder() {
        return new Builder();
    }

    /** Builder: chỉ đặt giá trị muốn đổi, phần còn lại giữ mặc định. */
    public static final class Builder {
        private double detourFactor = 1.4;
        private double walkMaxMeters = 1000;
        private double walkSpeedKmh = 4.5;
        private double motorbikeSpeedKmh = 20;
        private int parkingBufferMin = 5;
        private double costPerKmVnd = 5000;
        private int personsPerMotorbike = 2;
        private double lodgingTransferKm = 4.0;
        private double maxDaySpanMeters = 35_000;
        private int dayStartMinute = 8 * 60;
        private int dayEndMinute = 21 * 60;
        private int noonStartMinute = 11 * 60 + 30;
        private int afternoonStartMinute = 14 * 60;
        private int eveningStartMinute = 18 * 60;
        private int maxPlacesPerDay = 6;
        private int targetPlacesPerDay = 4;
        private int minCandidatesPerDay = 3;
        private int mealsPerDay = 1;
        private int minPlacesPerDay = 3;
        private double topUpRadiusMeters = 10_000;
        private int maxDays = 7;
        private int minTravelers = 1;
        private int maxTravelers = 20;
        private int exactSearchLimit = 8;
        private int twoOptMaxPasses = 50;
        private int kmeansMaxIterations = 10;
        private boolean mealRuleEnabled = true;
        private double minAiCoverage = 0.6;
        private int maxPromptCandidates = 60;

        public Builder detourFactor(double v) { detourFactor = v; return this; }
        public Builder walkMaxMeters(double v) { walkMaxMeters = v; return this; }
        public Builder walkSpeedKmh(double v) { walkSpeedKmh = v; return this; }
        public Builder motorbikeSpeedKmh(double v) { motorbikeSpeedKmh = v; return this; }
        public Builder parkingBufferMin(int v) { parkingBufferMin = v; return this; }
        public Builder costPerKmVnd(double v) { costPerKmVnd = v; return this; }
        public Builder personsPerMotorbike(int v) { personsPerMotorbike = v; return this; }
        public Builder lodgingTransferKm(double v) { lodgingTransferKm = v; return this; }
        public Builder maxDaySpanMeters(double v) { maxDaySpanMeters = v; return this; }
        public Builder mealsPerDay(int v) { mealsPerDay = v; return this; }
        public Builder dayStartMinute(int v) { dayStartMinute = v; return this; }
        public Builder dayEndMinute(int v) { dayEndMinute = v; return this; }
        public Builder maxPlacesPerDay(int v) { maxPlacesPerDay = v; return this; }
        public Builder targetPlacesPerDay(int v) { targetPlacesPerDay = v; return this; }
        public Builder minCandidatesPerDay(int v) { minCandidatesPerDay = v; return this; }
        public Builder minPlacesPerDay(int v) { minPlacesPerDay = v; return this; }
        public Builder topUpRadiusMeters(double v) { topUpRadiusMeters = v; return this; }
        public Builder maxDays(int v) { maxDays = v; return this; }
        public Builder exactSearchLimit(int v) { exactSearchLimit = v; return this; }
        public Builder twoOptMaxPasses(int v) { twoOptMaxPasses = v; return this; }
        public Builder mealRuleEnabled(boolean v) { mealRuleEnabled = v; return this; }
        public Builder minAiCoverage(double v) { minAiCoverage = v; return this; }
        public Builder maxPromptCandidates(int v) { maxPromptCandidates = v; return this; }

        public TravelPolicy build() { return new TravelPolicy(this); }
    }
}
