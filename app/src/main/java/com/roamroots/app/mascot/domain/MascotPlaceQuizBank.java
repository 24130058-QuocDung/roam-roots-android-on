package com.roamroots.app.mascot.domain;

import com.roamroots.app.core.model.PassportPlace;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * Kho câu hỏi đố vui gắn với từng địa điểm trong Hộ chiếu để Bé Méo đố người chơi nhận dấu.
 */
public final class MascotPlaceQuizBank {

    public static final class QuizQuestion {
        public final PassportPlace place;
        public final String question;
        public final List<String> options;
        public final int correctIndex;

        public QuizQuestion(PassportPlace place, String question, List<String> options, int correctIndex) {
            this.place = place;
            this.question = question;
            this.options = options;
            this.correctIndex = correctIndex;
        }
    }

    private static final Random RANDOM = new Random();

    private MascotPlaceQuizBank() {
    }

    public static QuizQuestion createForPlace(PassportPlace place) {
        String key = normalize(place.getName());
        if (key.contains("duc ba") || key.contains("nha tho")) {
            return build(place,
                    "Nhà thờ Đức Bà Sài Gòn nổi tiếng với loại gạch đỏ bên ngoài được mang từ đâu tới?",
                    "Marseille (Pháp)", "Hà Nội", "Đà Lạt");
        }
        if (key.contains("ben thanh")) {
            return build(place,
                    "Biểu tượng kiến trúc đặc trưng nhất ở cửa Nam chợ Bến Thành là gì?",
                    "Tháp đồng hồ ba mặt", "Cổng tam quan gỗ", "Tượng đài đôi cánh");
        }
        if (key.contains("dinh doc lap") || key.contains("thong nhat")) {
            return build(place,
                    "Dinh Độc Lập từng là nơi làm việc của chính quyền nào trước năm 1975?",
                    "Phủ Tổng thống Việt Nam Cộng hòa", "Tòa Khâm sứ Trung Kỳ", "Phủ Toàn quyền Đông Dương");
        }
        if (key.contains("buu dien")) {
            return build(place,
                    "Bưu điện Trung tâm Sài Gòn mang phong cách kiến trúc nổi bật nào?",
                    "Pháp cổ điển kết hợp nét Á Đông", "Hiện đại tối giản Nhật Bản", "Cung đình Huế");
        }
        if (key.contains("bitexco")) {
            return build(place,
                    "Tòa tháp Bitexco Financial Tower có hình dáng lấy cảm hứng từ loài hoa nào?",
                    "Búp sen vươn lên", "Hoa mai vàng", "Hoa hướng dương");
        }
        if (key.contains("nha rong") || key.contains("ho chi minh")) {
            return build(place,
                    "Sự kiện lịch sử trọng đại nào gắn liền với Bến Nhà Rồng năm 1911?",
                    "Bác Hồ ra đi tìm đường cứu nước", "Ký Hiệp định Paris", "Khởi nghĩa Nam Kỳ");
        }
        if (key.contains("nguyen hue") || key.contains("pho di bo")) {
            return build(place,
                    "Phố đi bộ Nguyễn Huệ nằm ở quận trung tâm nào của Thành phố Hồ Chí Minh?",
                    "Quận 1", "Quận 5", "Quận 7");
        }
        if (key.contains("chung tich") || key.contains("bao tang")) {
            return build(place,
                    "Bảo tàng Chứng tích Chiến tranh trưng bày chủ yếu về giai đoạn lịch sử nào?",
                    "Kháng chiến chống Mỹ cứu nước", "Triều đại nhà Nguyễn", "Văn hóa Óc Eo cổ đại");
        }
        if (key.contains("ngoc hoang") || key.contains("chua")) {
            return build(place,
                    "Chùa Ngọc Hoàng (Phước Hải Tự) từng đón vị Tổng thống Mỹ nào đến thăm năm 2016?",
                    "Barack Obama", "Bill Clinton", "Donald Trump");
        }
        if (key.contains("ho con rua")) {
            return build(place,
                    "Hồ Con Rùa thực chất là một công trình giao thông dạng gì giữa lòng Quận 3?",
                    "Vòng xoay (công trường Quốc tế)", "Cầu vượt bộ hành", "Bến du thuyền ven sông");
        }
        if (key.contains("thao cam vien")) {
            return build(place,
                    "Thảo Cầm Viên Sài Gòn được xếp vào nhóm vườn thú lâu đời thứ mấy trên thế giới?",
                    "Top 8 vườn thú cổ nhất thế giới", "Mới xây dựng năm 2000", "Đứng thứ 50 thế giới");
        }
        if (key.contains("landmark")) {
            return build(place,
                    "Tòa nhà Landmark 81 lấy cảm hứng từ hình ảnh truyền thống nào của Việt Nam?",
                    "Bó tre truyền thống", "Nón lá bài thơ", "Cây cầu tre miền Tây");
        }

        // Câu hỏi tự động cho bất kỳ địa điểm nào khác trong catalog
        String placeName = place.getName();
        return build(place,
                "Để nhận con dấu \"" + placeName + "\" trong sổ Hộ chiếu Sài Gòn, bạn cần làm gì?",
                "Khám phá & check-in địa điểm này", "Bay ra Hà Nội đổi vé", "Tắt toàn bộ ứng dụng");
    }

    private static QuizQuestion build(PassportPlace place, String question, String correctAnswer,
                                      String wrong1, String wrong2) {
        List<String> list = new ArrayList<>();
        list.add(correctAnswer);
        list.add(wrong1);
        list.add(wrong2);
        Collections.shuffle(list, RANDOM);
        int correctIdx = list.indexOf(correctAnswer);
        return new QuizQuestion(place, question, list, correctIdx);
    }

    private static String normalize(String input) {
        if (input == null) return "";
        String temp = Normalizer.normalize(input, Normalizer.Form.NFD);
        return temp.replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                .replace('đ', 'd')
                .replace('Đ', 'D')
                .toLowerCase(Locale.ROOT);
    }
}