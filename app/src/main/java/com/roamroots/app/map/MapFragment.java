package com.roamroots.app.map;

import android.Manifest;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.roamroots.app.R;
import com.roamroots.app.catalog.data.PlaceEntity;
import com.roamroots.app.core.ui.ZoneNames;

import org.osmdroid.bonuspack.clustering.RadiusMarkerClusterer;
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase;
import org.osmdroid.util.BoundingBox;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.util.MapTileIndex;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;
import org.osmdroid.views.overlay.Polygon;
import org.osmdroid.views.overlay.infowindow.MarkerInfoWindow;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * Tab "Khám phá" (chức năng 1): bản đồ TP.HCM, ranh giới khu vực, marker địa điểm (từ Room), tìm kiếm,
 * lọc theo khu vực, khoảng cách và dẫn đường sang Google Maps.
 */
@AndroidEntryPoint
public class MapFragment extends Fragment {
    // Điểm giữa TP.HCM (gần Chợ Bến Thành): nơi đặt camera khi chưa có vị trí người dùng.
    private static final GeoPoint DEFAULT_HCM = new GeoPoint(10.776, 106.700);
    /** Khung TP.HCM: bắc, đông, nam, tây. */
    // Giới hạn kéo bản đồ; đồng thời dùng để kiểm tra vị trí người dùng có nằm trong TP.HCM không.
    private static final BoundingBox HCM_BOUNDS = new BoundingBox(11.16, 107.05, 10.35, 106.35);
    // Bốn màu tô nhạt (alpha 45/255) cho các khu vực, dùng xoay vòng theo thứ tự.
    private static final int[] ZONE_FILL = {
            Color.argb(45, 14, 116, 103), Color.argb(45, 255, 138, 61),
            Color.argb(45, 255, 92, 77), Color.argb(45, 255, 184, 0)};
    // Màu viền khu vực bình thường (xanh teal).
    private static final int OUTLINE = Color.argb(160, 14, 116, 103);
    // Màu viền khu vực đang được chọn (san hô) để nổi bật.
    private static final int OUTLINE_SELECTED = Color.parseColor("#FF5C4D");

    // ViewModel giữ danh sách địa điểm đã lọc.
    private MapViewModel viewModel;
    // Thành phần bản đồ osmdroid.
    private MapView map;
    // Thẻ nhỏ hiện tên khu và số địa điểm khi bấm vào một khu.
    private View zoneInfoCard;
    // Tên khu vực đang chọn.
    private TextView tvZoneName;
    // Số địa điểm trong khu đang chọn.
    private TextView tvZoneCount;
    // Tiêu đề của BottomSheet danh sách (tất cả hoặc theo khu).
    private TextView tvSheetTitle;
    // Dòng "không có kết quả" khi lọc ra danh sách trống.
    private TextView tvEmpty;
    // Điều khiển bảng danh sách kéo từ dưới lên.
    private BottomSheetBehavior<LinearLayout> sheet;
    // Adapter của danh sách trong BottomSheet.
    private PlaceListAdapter adapter;
    // Gom các marker gần nhau thành cụm khi thu nhỏ bản đồ để khỏi chồng chéo và giật.
    private RadiusMarkerClusterer clusterer;
    // Client lấy vị trí cuối cùng của thiết bị (Google Play services).
    private FusedLocationProviderClient fusedClient;

    // Tra ngược: đa giác vẽ trên bản đồ -> dữ liệu khu vực (mã khu, các điểm) để biết người dùng vừa
    // bấm khu nào.
    private final Map<Polygon, ZoneShape> polygons = new HashMap<>();
    // Tra marker theo mã địa điểm để mở bong bóng thông tin khi bấm dòng trong danh sách.
    private final Map<String, Marker> markersById = new HashMap<>();
    // Khu đang được tô sáng; null nếu chưa chọn khu nào.
    private Polygon selectedPolygon;
    // Chấm vị trí người dùng; tạo lười khi có vị trí.
    private Marker userMarker;
    // Điểm gốc để tính khoảng cách trong danh sách: mặc định tâm TP.HCM, đổi thành vị trí thật khi lấy
    // được.
    private GeoPoint origin = DEFAULT_HCM;

    // Xin quyền vị trí. Có ít nhất một trong hai quyền (chính xác hoặc xấp xỉ) là đủ.
    private final ActivityResultLauncher<String[]> permissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> {
                // Người dùng cấp ít nhất một quyền?
                boolean granted = Boolean.TRUE.equals(result.get(Manifest.permission.ACCESS_FINE_LOCATION))
                        || Boolean.TRUE.equals(result.get(Manifest.permission.ACCESS_COARSE_LOCATION));
                if (granted) {
                    // Được cấp quyền: lấy vị trí.
                    fetchLocation();
                } else {
                    // Bị từ chối quyền: bản đồ vẫn dùng bình thường ở tâm TP.HCM.
                    moveTo(DEFAULT_HCM); // từ chối quyền: bản đồ vẫn dùng bình thường
                }
            });

    // Truyền layout fragment_map cho lớp cha.
    public MapFragment() {
        super(R.layout.fragment_map);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        // Lấy ViewModel.
        viewModel = new ViewModelProvider(this).get(MapViewModel.class);
        // Khởi tạo client vị trí.
        fusedClient = LocationServices.getFusedLocationProviderClient(requireActivity());

        // Tìm các View một lần rồi giữ vào field.
        map = view.findViewById(R.id.map);
        zoneInfoCard = view.findViewById(R.id.zone_info_card);
        tvZoneName = view.findViewById(R.id.tv_zone_name);
        tvZoneCount = view.findViewById(R.id.tv_zone_count);
        tvSheetTitle = view.findViewById(R.id.tv_sheet_title);
        tvEmpty = view.findViewById(R.id.tv_empty);
        // Lấy bộ điều khiển hành vi kéo của BottomSheet.
        sheet = BottomSheetBehavior.from(view.findViewById(R.id.bottom_sheet));

        // Danh sách địa điểm trong BottomSheet.
        RecyclerView rv = view.findViewById(R.id.rv_places);
        rv.setLayoutManager(new LinearLayoutManager(requireContext()));
        // Tạo adapter kèm hai hành động: bấm dòng thì tập trung vào địa điểm, bấm "Chỉ đường" thì mở
        // ứng dụng bản đồ ngoài.
        adapter = new PlaceListAdapter(new PlaceListAdapter.Listener() {
            @Override
            public void onPlaceClick(PlaceEntity place) {
                focusPlace(place);
            }

            @Override
            public void onDirectionsClick(PlaceEntity place) {
                // Mở Google Maps dẫn đường tới tọa độ địa điểm.
                ExternalAppLauncher.navigateTo(requireContext(), place.latitude, place.longitude);
            }
        }, origin.getLatitude(), origin.getLongitude());
        rv.setAdapter(adapter);

        // Cấu hình bản đồ (nguồn tile, giới hạn, zoom).
        setupMap();
        // Vẽ ranh giới các khu vực từ tệp GeoJSON.
        loadZones();

        // Nút "Khám phá khu này": lọc danh sách theo khu đang chọn.
        view.findViewById(R.id.btn_explore_zone).setOnClickListener(v -> exploreSelectedZone());
        // Nút bỏ lọc khu vực.
        view.findViewById(R.id.btn_reset_filter).setOnClickListener(v -> clearZoneFilter());

        // Ô tìm kiếm.
        EditText search = view.findViewById(R.id.et_search);
        // Mỗi lần gõ chữ thì cập nhật từ khóa ở ViewModel; danh sách tự lọc lại. Chỉ cần
        // afterTextChanged, hai hàm còn lại bắt buộc phải có nhưng để trống.
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }

            @Override
            public void afterTextChanged(Editable s) {
                viewModel.setQuery(s.toString());
            }
        });

        // Danh sách đã lọc đổi thì vẽ lại marker và danh sách.
        viewModel.getVisiblePlaces().observe(getViewLifecycleOwner(), this::showPlaces);
        // Danh sách đầy đủ đổi (đồng bộ danh mục) thì cập nhật số địa điểm của khu đang chọn.
        viewModel.getAllPlaces().observe(getViewLifecycleOwner(), all -> updateZoneCount());

        // Cuối cùng: kiểm tra và xin quyền vị trí.
        checkLocationPermission();
    }

    // ------------------------------------------------------------------ bản đồ

    // Cấu hình bản đồ:
    private void setupMap() {
        // Esri World Street Map: chạy ngay, không cần API key hay thanh toán.
        // Nguồn ảnh nền (tile): mỗi ô 256 px, zoom 0 đến 19, ghép URL theo kiểu {z}/{y}/{x} của Esri.
        map.setTileSource(new OnlineTileSourceBase("EsriStreet", 0, 19, 256, ".jpg",
                new String[]{"https://server.arcgisonline.com/ArcGIS/rest/services/World_Street_Map/MapServer/tile/"}) {
            // Ghép địa chỉ ảnh cho ô có chỉ số index (Esri dùng thứ tự zoom/y/x, khác OSM là zoom/x/y).
            @Override
            public String getTileURLString(long index) {
                return getBaseUrl() + MapTileIndex.getZoom(index) + "/"
                        + MapTileIndex.getY(index) + "/" + MapTileIndex.getX(index);
            }
        });
        // Cho phép chụm hai ngón để phóng to/thu nhỏ.
        map.setMultiTouchControls(true);
        // Không cho kéo bản đồ ra ngoài TP.HCM.
        map.setScrollableAreaLimitDouble(HCM_BOUNDS);
        // Không cho thu nhỏ quá mức (nhìn thấy cả thế giới).
        map.setMinZoomLevel(10.0);
        // Mức zoom ban đầu: nhìn rõ khu trung tâm.
        map.getController().setZoom(14.0);
        // Đặt tâm ban đầu.
        map.getController().setCenter(DEFAULT_HCM);

        // Tạo bộ gom marker và thêm vào bản đồ như một lớp phủ (overlay).
        clusterer = new RadiusMarkerClusterer(requireContext());
        map.getOverlays().add(clusterer);
    }

    /**
     * Đọc ranh giới khu vực và vẽ thành các đa giác bấm được. Lỗi đọc tệp chỉ báo Toast, bản đồ vẫn
     * dùng được.
     */
    private void loadZones() {
        try {
            // Danh sách hình khu vực từ assets/zones_hcm.geojson.
            List<ZoneShape> shapes = ZoneGeoJson.load(requireContext(), "zones_hcm.geojson");
            // Chỉ số để chọn màu tô xoay vòng.
            int index = 0;
            for (ZoneShape shape : shapes) {
                // Tạo một đa giác cho mỗi mảnh khu vực.
                Polygon polygon = new Polygon(map);
                // Gán các đỉnh của vòng ngoài.
                polygon.setPoints(shape.ring);
                // Màu tô nhạt, xoay vòng theo chỉ số.
                polygon.getFillPaint().setColor(ZONE_FILL[index % ZONE_FILL.length]);
                // Viền xanh, dày 3 px.
                polygon.getOutlinePaint().setColor(OUTLINE);
                polygon.getOutlinePaint().setStrokeWidth(3f);
                // Tắt bong bóng thông tin mặc định; app dùng thẻ riêng zoneInfoCard.
                polygon.setInfoWindow(null);
                // Bấm vào đa giác: chọn khu đó. Trả true để báo đã xử lý, không chuyển sự kiện xuống
                // lớp bên dưới.
                polygon.setOnClickListener((p, mapView, pos) -> {
                    selectPolygon(p);
                    return true;
                });
                // Chèn trước clusterer để marker luôn nằm trên; khu nhỏ (khai báo sau) nằm trên khu lớn.
                // Chèn ở vị trí đầu danh sách overlay (sau các đa giác đã thêm) để các marker luôn vẽ
                // phía trên đa giác.
                map.getOverlays().add(polygons.size(), polygon);
                // Ghi nhớ đa giác này thuộc khu nào.
                polygons.put(polygon, shape);
                index++;
            }
            // Vẽ lại bản đồ sau khi thêm toàn bộ đa giác.
            map.invalidate();
        } catch (Exception e) {
            // Lỗi đọc/phân tích GeoJSON: báo cho người dùng nhưng không dừng app.
            Toast.makeText(requireContext(), "Không đọc được ranh giới khu vực", Toast.LENGTH_LONG).show();
        }
    }

    /** Chọn một khu: tô nổi bật viền, hiện thẻ thông tin tên khu và số địa điểm. */
    private void selectPolygon(Polygon polygon) {
        // Trả khu đang chọn trước đó về kiểu bình thường.
        resetHighlight();
        // Ghi nhớ khu mới được chọn.
        selectedPolygon = polygon;
        // Đổi sang viền nổi bật (màu san hô, dày 7 px).
        polygon.getOutlinePaint().setColor(OUTLINE_SELECTED);
        polygon.getOutlinePaint().setStrokeWidth(7f);
        // Lấy dữ liệu khu từ đa giác vừa bấm.
        ZoneShape shape = polygons.get(polygon);
        // Ghi tên khu (ZoneNames đổi mã khu thành tên tiếng Việt).
        tvZoneName.setText(ZoneNames.of(shape.zoneId));
        // Đếm số địa điểm trong khu.
        updateZoneCount();
        zoneInfoCard.setVisibility(View.VISIBLE);
        // Đưa thẻ lên trên cùng để không bị bản đồ che.
        zoneInfoCard.bringToFront();
        map.invalidate();
    }

    /** Bỏ tô sáng khu đang chọn (nếu có). */
    private void resetHighlight() {
        if (selectedPolygon != null) {
            selectedPolygon.getOutlinePaint().setColor(OUTLINE);
            selectedPolygon.getOutlinePaint().setStrokeWidth(3f);
            selectedPolygon = null;
            map.invalidate();
        }
    }

    /**
     * Bấm "Khám phá khu này": lọc danh sách theo khu, phóng bản đồ vừa khung khu, mở rộng BottomSheet.
     */
    private void exploreSelectedZone() {
        // Chưa chọn khu nào: không có gì để đếm.
        if (selectedPolygon == null) return;
        ZoneShape shape = polygons.get(selectedPolygon);
        // Báo ViewModel lọc theo khu; danh sách và marker tự cập nhật.
        viewModel.selectZone(shape.zoneId);
        // Phóng bản đồ để vừa khít khu vực, lề 80 px, có hoạt ảnh.
        map.zoomToBoundingBox(BoundingBox.fromGeoPoints(shape.ring), true, 80);
        // Kéo danh sách lên hết cỡ để người dùng xem các địa điểm của khu.
        sheet.setState(BottomSheetBehavior.STATE_EXPANDED);
    }

    /** Bỏ lọc: bỏ tô sáng, ẩn thẻ khu, trở về hiển thị mọi địa điểm. */
    private void clearZoneFilter() {
        resetHighlight();
        zoneInfoCard.setVisibility(View.GONE);
        viewModel.selectZone(null);
    }

    /** Tính lại số địa điểm của khu đang chọn rồi ghi lên thẻ. */
    private void updateZoneCount() {
        if (selectedPolygon == null) return;
        List<PlaceEntity> all = viewModel.getAllPlaces().getValue();
        if (all == null) return;
        // Mã khu đang chọn.
        String id = polygons.get(selectedPolygon).zoneId;
        // Biến đếm số địa điểm thuộc khu.
        int n = 0;
        // Duyệt mọi địa điểm, đếm những cái cùng mã khu.
        for (PlaceEntity p : all) if (id.equals(p.zoneId)) n++;
        tvZoneCount.setText(getString(R.string.map_zone_count, n));
    }

    // ------------------------------------------------------------------ địa điểm

    /**
     * Vẽ lại toàn bộ marker và danh sách theo kết quả lọc mới. @param places danh sách đã lọc; null
     * nghĩa là chưa có dữ liệu
     */
    private void showPlaces(@Nullable List<PlaceEntity> places) {
        if (places == null) return;
        // Xóa marker cũ trước khi vẽ lại.
        clusterer.getItems().clear();
        // Xóa bảng tra cũ.
        markersById.clear();
        for (PlaceEntity p : places) {
            // Mỗi địa điểm một marker:
            Marker m = new Marker(map);
            // Đặt tọa độ.
            m.setPosition(new GeoPoint(p.latitude, p.longitude));
            // Tên hiện trên bong bóng thông tin.
            m.setTitle(p.name);
            // Mô tả ngắn dưới tên.
            m.setSnippet(p.description);
            // Biểu tượng ghim tùy chỉnh.
            m.setIcon(ContextCompat.getDrawable(requireContext(), R.drawable.ic_map_pin));
            // Mũi nhọn của ghim (đáy giữa) chính là điểm chỉ tọa độ.
            m.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
            // Dùng layout bong bóng tùy chỉnh custom_info_window.
            m.setInfoWindow(new MarkerInfoWindow(R.layout.custom_info_window, map));
            // Thêm vào bộ gom marker.
            clusterer.add(m);
            // Ghi nhớ marker theo mã địa điểm.
            markersById.put(p.id, m);
        }
        // Bắt bộ gom tính lại các cụm.
        clusterer.invalidate();
        map.invalidate();
        // Cập nhật danh sách ở BottomSheet.
        adapter.submit(places);

        // Khu đang lọc (null = tất cả) để chọn đúng tiêu đề.
        String zone = viewModel.getZoneId().getValue();
        // Tiêu đề: "Tất cả (N)" hoặc "Tên khu (N)".
        tvSheetTitle.setText(zone == null
                ? getString(R.string.map_sheet_all, places.size())
                : getString(R.string.map_sheet_zone, ZoneNames.of(zone), places.size()));
        // Danh sách trống thì hiện dòng thông báo.
        tvEmpty.setVisibility(places.isEmpty() ? View.VISIBLE : View.GONE);
    }

    /**
     * Bấm một dòng: thu BottomSheet xuống, bay tới địa điểm, phóng gần và mở bong bóng thông tin.
     * @param place địa điểm được bấm
     */
    private void focusPlace(PlaceEntity place) {
        // Thu nhỏ danh sách để nhìn thấy bản đồ.
        sheet.setState(BottomSheetBehavior.STATE_COLLAPSED);
        // Bay tới tọa độ địa điểm (có hoạt ảnh).
        map.getController().animateTo(new GeoPoint(place.latitude, place.longitude));
        // Zoom cấp đường phố.
        map.getController().setZoom(17.0);
        // Tìm marker tương ứng của địa điểm.
        Marker m = markersById.get(place.id);
        // Marker có thể không có (bị lọc khỏi bản đồ): kiểm tra null rồi mở bong bóng.
        if (m != null) m.showInfoWindow();
    }

    // ------------------------------------------------------------------ vị trí hiện tại

    /**
     * Kiểm tra quyền vị trí: đã có thì lấy vị trí ngay, chưa có thì hiện hộp thoại xin quyền.
     */
    private void checkLocationPermission() {
        // Có quyền vị trí chính xác (GPS)?
        boolean fine = ContextCompat.checkSelfPermission(requireContext(),
                Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
        // Có quyền vị trí xấp xỉ (mạng)?
        boolean coarse = ContextCompat.checkSelfPermission(requireContext(),
                Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
        if (fine || coarse) {
            fetchLocation();
        } else {
            // Xin cả hai quyền; Android sẽ cho người dùng chọn mức chính xác.
            permissionLauncher.launch(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION});
        }
    }

    /**
     * Lấy vị trí cuối cùng của thiết bị (nhanh, không bật GPS mới). Chỉ dùng nếu nằm trong TP.HCM.
     */
    private void fetchLocation() {
        try {
            // Truy vấn bất đồng bộ; callback chạy khi có kết quả.
            fusedClient.getLastLocation().addOnSuccessListener(location -> {
                // Callback có thể đến muộn sau khi người dùng đã rời màn: kiểm tra để không crash.
                if (!isAdded() || map == null) return;
                // Vị trí ngoài TP.HCM (ví dụ máy ảo đặt ở nước ngoài): giữ camera ở trung tâm thành phố.
                // Có vị trí và nằm trong khung TP.HCM thì dùng; nếu không (máy ảo đặt ở nước ngoài) giữ
                // camera ở trung tâm.
                if (location != null && HCM_BOUNDS.contains(location.getLatitude(), location.getLongitude())) {
                    // Cập nhật điểm gốc tính khoảng cách.
                    origin = new GeoPoint(location.getLatitude(), location.getLongitude());
                    // Hiện chấm "Bạn đang ở đây".
                    showUserMarker(origin);
                    // Cho danh sách tính lại khoảng cách theo vị trí thật.
                    adapter.setOrigin(origin.getLatitude(), origin.getLongitude());
                    // Đưa camera tới vị trí người dùng.
                    moveTo(origin);
                } else {
                    moveTo(DEFAULT_HCM);
                }
            });
        // Quyền bị thu hồi giữa chừng: quay về tâm thành phố thay vì crash.
        } catch (SecurityException e) {
            moveTo(DEFAULT_HCM);
        }
    }

    /** Hiện hoặc cập nhật chấm vị trí người dùng. @param point tọa độ hiện tại */
    private void showUserMarker(GeoPoint point) {
        // Lần đầu: tạo marker và thêm vào bản đồ; các lần sau chỉ đổi vị trí.
        if (userMarker == null) {
            userMarker = new Marker(map);
            userMarker.setIcon(ContextCompat.getDrawable(requireContext(), R.drawable.ic_rr_pin_teal));
            userMarker.setTitle(getString(R.string.map_you_are_here));
            userMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
            map.getOverlays().add(userMarker);
        }
        userMarker.setPosition(point);
        map.invalidate();
    }

    /** Bay camera tới một điểm với mức zoom 14.5. @param target điểm đích */
    private void moveTo(GeoPoint target) {
        map.getController().animateTo(target);
        map.getController().setZoom(14.5);
    }

    // ------------------------------------------------------------------ vòng đời MapView

    // Khi Fragment hiện lại: báo MapView tiếp tục (bật lại tải tile, cảm biến).
    @Override
    public void onResume() {
        super.onResume();
        if (map != null) map.onResume();
    }

    // Khi Fragment bị che: báo MapView tạm dừng để tiết kiệm pin. Gọi trước super để dọn dẹp xong rồi
    // mới chuyển trạng thái.
    @Override
    public void onPause() {
        if (map != null) map.onPause();
        super.onPause();
    }

    // View bị hủy: giải phóng MapView và xóa các tham chiếu tới View/Overlay để không rò rỉ bộ nhớ
    // (Fragment có thể sống lâu hơn View).
    @Override
    public void onDestroyView() {
        if (map != null) map.onDetach();
        polygons.clear();
        markersById.clear();
        selectedPolygon = null;
        userMarker = null;
        map = null;
        super.onDestroyView();
    }
}
