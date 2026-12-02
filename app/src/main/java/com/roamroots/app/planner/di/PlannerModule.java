package com.roamroots.app.planner.di;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import com.google.gson.Gson;
import com.roamroots.app.account.data.SessionManager;
import com.roamroots.app.catalog.data.AssetCatalogSource;
import com.roamroots.app.catalog.data.CatalogSource;
import com.roamroots.app.catalog.data.CatalogSync;
import com.roamroots.app.catalog.data.RoomInterestRepository;
import com.roamroots.app.catalog.data.RoomPlaceRepository;
import com.roamroots.app.catalog.domain.CandidatePolicy;
import com.roamroots.app.catalog.domain.InterestRepository;
import com.roamroots.app.catalog.domain.PlaceRepository;
import com.roamroots.app.core.AppExecutors;
import com.roamroots.app.db.AppDatabase;
import com.roamroots.app.planner.data.generator.DraftPlanParser;
import com.roamroots.app.planner.data.generator.DraftPlanValidator;
import com.roamroots.app.planner.data.generator.FallbackItineraryGenerator;
import com.roamroots.app.planner.data.generator.GeminiItineraryGenerator;
import com.roamroots.app.planner.data.generator.PromptBuilder;
import com.roamroots.app.planner.data.generator.RuleBasedItineraryGenerator;
import com.roamroots.app.planner.data.llm.FirebaseAiLlmClient;
import com.roamroots.app.planner.data.llm.LlmClient;
import com.roamroots.app.planner.data.local.ItineraryMapper;
import com.roamroots.app.planner.data.local.ItineraryRepositoryImpl;
import com.roamroots.app.planner.data.route.HaversineDistanceCalculator;
import com.roamroots.app.planner.domain.generator.ItineraryGenerator;
import com.roamroots.app.planner.domain.generator.PlaceScorer;
import com.roamroots.app.planner.domain.model.PlanError;
import com.roamroots.app.planner.domain.policy.BudgetPolicy;
import com.roamroots.app.planner.domain.policy.TravelPolicy;
import com.roamroots.app.planner.domain.repository.ItineraryRepository;
import com.roamroots.app.planner.domain.route.DistanceCalculator;
import com.roamroots.app.planner.domain.route.RouteOptimizer;
import com.roamroots.app.planner.domain.usecase.BudgetReconciler;
import com.roamroots.app.planner.domain.usecase.PlanTripUseCase;
import com.roamroots.app.planner.domain.usecase.PredictBudgetUseCase;
import com.roamroots.app.planner.domain.validation.TripRequestValidator;

import java.time.Clock;
import java.time.ZoneId;
import java.util.Arrays;

import javax.inject.Singleton;

import dagger.Module;
import dagger.Provides;
import dagger.hilt.InstallIn;
import dagger.hilt.android.qualifiers.ApplicationContext;
import dagger.hilt.components.SingletonComponent;

/**
 * Nơi DUY NHẤT nối các lớp lại với nhau. Muốn đổi cách làm, đổi đúng một dòng ở đây:
 * <ul>
 *   <li>Đổi nhà cung cấp AI: viết một LlmClient khác rồi sửa {@link #llmClient()}.</li>
 *   <li>Thêm cách sinh lịch mới: viết ItineraryGenerator rồi bọc vào {@link #itineraryGenerator}.</li>
 *   <li>Đổi cách đo khoảng cách: viết DistanceCalculator khác.</li>
 *   <li>Thêm nguồn danh mục từ xa: viết CatalogSource khác rồi gọi CatalogSync.sync() với nó.</li>
 * </ul>
 * Các Provider dùng chung (AppDatabase, AppExecutors, Clock, Gson) nên chuyển sang CoreModule khi
 * các chức năng khác hợp nhất.
 */
@Module
@InstallIn(SingletonComponent.class)
public class PlannerModule {
    /** Tên model Gemini. Đặt một chỗ để đổi nhanh khi model cũ ngừng hỗ trợ: PHẢI kiểm tra lại. */
    // Tên model AI dùng cho Planner.
    // Thử theo thứ tự: model đầu không dùng được thì chuyển sang model sau.
    static final String[] GEMINI_MODELS = {"gemini-2.0-flash", "gemini-1.5-flash"};
    // Chờ AI tối đa 40 giây; quá thì tính là TIMEOUT và chuyển sang thuật toán dự phòng.
    static final long GEMINI_TIMEOUT_MS = 40_000L;
    // Tên thành phố dùng làm tiêu đề lịch trình.
    static final String CITY_LABEL = "TP.HCM";
    // Nhãn nhịp độ của các phương án (nối vào tiêu đề để người dùng phân biệt khi chọn).
    static final String MAIN_OPTION_LABEL = "Vừa phải";
    static final String RELAXED_OPTION_LABEL = "Thong thả";
    static final String PACKED_OPTION_LABEL = "Khám phá nhiều";
    // Số điểm mỗi ngày của hai phương án thay thế (phương án chính theo TravelPolicy, mặc định 4).
    static final int RELAXED_PLACES_PER_DAY = 3;
    static final int PACKED_PLACES_PER_DAY = 5;
    // Đường dẫn tệp danh mục địa điểm trong assets.
    static final String CATALOG_ASSET = "catalog/places_hcm.json";
    // Nhãn nhật ký.
    private static final String TAG = "Planner";

    // ------------------------------------------------------------------ hạ tầng dùng chung

    // Một cơ sở dữ liệu Room duy nhất cho cả app (@Singleton nghĩa là Hilt chỉ tạo một lần).
    @Provides @Singleton
    static AppDatabase appDatabase(@ApplicationContext Context context) {
        return AppDatabase.create(context);
    }

    // Các luồng dùng chung: io() cho việc nặng, postToMain() để về luồng giao diện.
    @Provides @Singleton
    static AppExecutors appExecutors() {
        return AppExecutors.create();
    }

    // Đồng hồ theo múi giờ Việt Nam; tách ra để test thay bằng đồng hồ cố định.
    @Provides @Singleton
    static Clock clock() {
        return Clock.system(ZoneId.of("Asia/Ho_Chi_Minh"));
    }

    // Bộ đọc/ghi JSON dùng chung.
    @Provides @Singleton
    static Gson gson() {
        return new Gson();
    }

    // Tham số chính sách di chuyển/lịch trình (tốc độ, số điểm mỗi ngày...).
    @Provides @Singleton
    static TravelPolicy travelPolicy() {
        return TravelPolicy.defaults();
    }

    // Tham số chính sách ngân sách (tỉ lệ các hạng mục...).
    @Provides @Singleton
    static BudgetPolicy budgetPolicy() {
        return BudgetPolicy.defaults();
    }

    // ------------------------------------------------------------------ danh mục địa điểm

    // Nguồn ứng viên địa điểm: truy vấn Room kèm luật chọn CandidatePolicy.
    @Provides @Singleton
    static PlaceRepository placeRepository(AppDatabase db) {
        return new RoomPlaceRepository(db.placeDao(), new CandidatePolicy());
    }

    // Nguồn danh sách sở thích.
    @Provides @Singleton
    static InterestRepository interestRepository(AppDatabase db) {
        return new RoomInterestRepository(db.interestDao());
    }

    // Nguồn danh mục: tệp JSON trong assets. Đổi sang nguồn từ xa chỉ cần cung cấp CatalogSource khác.
    @Provides @Singleton
    static CatalogSource catalogSource(@ApplicationContext Context context, Gson gson) {
        return new AssetCatalogSource(context, CATALOG_ASSET, gson);
    }

    // Bộ đồng bộ danh mục vào Room; dùng SharedPreferences nhớ phiên bản dữ liệu đã nạp để không nạp
    // lại thừa.
    @Provides @Singleton
    static CatalogSync catalogSync(AppDatabase db, @ApplicationContext Context context, Clock clock) {
        SharedPreferences prefs = context.getSharedPreferences("catalog_prefs", Context.MODE_PRIVATE);
        return new CatalogSync(db, db.placeDao(), db.interestDao(), prefs, clock);
    }

    // ------------------------------------------------------------------ AI Planner

    // Kho lịch trình; userId lấy từ SessionManager mỗi lần gọi (session::getUserId) nên luôn đúng tài
    // khoản đang đăng nhập.
    @Provides @Singleton
    static ItineraryRepository itineraryRepository(AppDatabase db, SessionManager session) {
        return new ItineraryRepositoryImpl(db.itineraryDao(), new ItineraryMapper(), session::getUserId);
    }

    // Đo khoảng cách bằng công thức Haversine.
    @Provides @Singleton
    static DistanceCalculator distanceCalculator(TravelPolicy policy) {
        return new HaversineDistanceCalculator(policy);
    }

    // Không @Singleton: không giữ trạng thái nên tạo mới mỗi lần cũng được.
    @Provides
    static RouteOptimizer routeOptimizer(DistanceCalculator calculator, TravelPolicy policy) {
        return new RouteOptimizer(calculator, policy);
    }

    // Bộ chấm điểm địa điểm theo yêu cầu.
    @Provides @Singleton
    static PlaceScorer placeScorer(BudgetPolicy budgetPolicy) {
        return new PlaceScorer(budgetPolicy);
    }

    // Client gọi AI qua Firebase AI Logic. Đổi nhà cung cấp AI chỉ sửa dòng này.
    @Provides @Singleton
    static LlmClient llmClient() {
        return new FirebaseAiLlmClient(GEMINI_MODELS, GEMINI_TIMEOUT_MS);
    }

    /** AI trước, thuật toán nội bộ làm dự phòng; lỗi AI chỉ được ghi log, không chặn người dùng. */
    // Chuỗi dự phòng: thử AI trước; nếu AI lỗi (mạng, hết hạn mức, JSON sai...) thì tự chuyển sang
    // thuật toán nội bộ để người dùng vẫn nhận được lịch trình. Lỗi AI chỉ ghi log.
    @Provides @Singleton
    static ItineraryGenerator itineraryGenerator(LlmClient client, Gson gson, PlaceScorer scorer,
                                                 TravelPolicy policy) {
        // Bộ sinh bằng AI: gồm client, bộ dựng prompt, bộ đọc JSON, bộ kiểm chứng đầu ra.
        GeminiItineraryGenerator ai = new GeminiItineraryGenerator(client, new PromptBuilder(policy),
                new DraftPlanParser(gson), new DraftPlanValidator(policy), scorer, policy);
        // Bộ sinh bằng thuật toán (k-means, cân bằng ngày), chạy không cần mạng.
        RuleBasedItineraryGenerator rule = new RuleBasedItineraryGenerator(scorer, policy);
        // Ghép hai bộ sinh; Listener được gọi khi AI thất bại để ghi log.
        return new FallbackItineraryGenerator(ai, rule, new FallbackItineraryGenerator.Listener() {
            @Override
            public void onPrimaryFailed(PlanError reason, Throwable cause) {
                Log.w(TAG, "AI lỗi (" + reason + "), chuyển sang thuật toán nội bộ", cause);
            }
        });
    }

    // Bộ kiểm tra form.
    @Provides
    static TripRequestValidator tripRequestValidator(TravelPolicy policy, BudgetPolicy budgetPolicy,
                                                     Clock clock) {
        return new TripRequestValidator(policy, budgetPolicy, clock);
    }
    static final String AI_OPTION_LABEL = "AI gợi ý";
    static final String RULE_OPTION_LABEL = "Thuật toán";
    // Use case tạo các phương án lịch trình NHÁP (không lưu). Phương án chính do AI (dự phòng thuật toán)
    // tạo; hai phương án thay thế do thuật toán nội bộ tạo với nhịp độ khác nên chạy tức thì và không tốn
    // thêm hạn mức AI. Muốn AI tạo cả ba: dùng cùng `generator` cho các Alternative (chậm hơn, tốn hạn
    // mức hơn). Lịch trình chỉ được lưu ở ResultViewModel khi người dùng chọn.
    @Provides
    static PlanTripUseCase planTripUseCase(PlaceRepository places, ItineraryGenerator generator,
                                           PlaceScorer scorer, RouteOptimizer optimizer,
                                           TravelPolicy policy, Clock clock) {
        RuleBasedItineraryGenerator relaxed = new RuleBasedItineraryGenerator(scorer,
                TravelPolicy.builder().targetPlacesPerDay(RELAXED_PLACES_PER_DAY).build());
        RuleBasedItineraryGenerator packed = new RuleBasedItineraryGenerator(scorer,
                TravelPolicy.builder().targetPlacesPerDay(PACKED_PLACES_PER_DAY).build());

        return new PlanTripUseCase(places, generator, MAIN_OPTION_LABEL,
                Arrays.asList(
                        new PlanTripUseCase.Alternative(RELAXED_OPTION_LABEL, relaxed),
                        new PlanTripUseCase.Alternative(PACKED_OPTION_LABEL, packed)),
                optimizer, policy, CITY_LABEL, clock);
    }

    // Tính phân bổ ngân sách.
    @Provides
    static PredictBudgetUseCase predictBudgetUseCase(BudgetPolicy budgetPolicy) {
        return new PredictBudgetUseCase(budgetPolicy);
    }

    // So sánh ngân sách với lịch trình thực tế để ra cảnh báo.
    @Provides
    static BudgetReconciler budgetReconciler(TravelPolicy travelPolicy, BudgetPolicy budgetPolicy) {
        return new BudgetReconciler(travelPolicy, budgetPolicy);
    }
}
