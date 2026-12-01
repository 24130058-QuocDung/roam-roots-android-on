package com.roamroots.app.mascot.domain;

import java.util.Locale;

/** Ánh xạ sự kiện giao diện thành câu thoại và kiểu hoạt ảnh. */
public class BangAnhXaLoiThoai {
    @javax.inject.Inject public BangAnhXaLoiThoai() { }

    public MascotDialogue map(String event, String contextData) {
        String key = event == null ? "" : event.trim().toLowerCase(Locale.ROOT);
        String context = contextData == null ? "" : contextData.trim();
        if (!context.isEmpty()) {
            return new MascotDialogue(context, animationFor(key));
        }
        switch (key) {
            case "hello": case "wave":
                return new MascotDialogue("Meo meo! Chào bạn, Méo đây nè!", MascotAnimationType.WAVE);
            case "happy":
                return new MascotDialogue("Yay! Méo vui quá đi!", MascotAnimationType.HAPPY);
            case "sleep":
                return new MascotDialogue("Zzz… Méo ngủ xíu…", MascotAnimationType.SLEEP);
            case "wake":
                return new MascotDialogue("Méo dậy rồi nè! Mình đi khám phá thôi!", MascotAnimationType.WAKE);
            case "milk_tea":
                return new MascotDialogue("Trời Sài Gòn nắng quá, làm ngụm trà sữa trân châu cho mát nè!", MascotAnimationType.DRINK_TEA);
            case "walk":
                return new MascotDialogue(pickWalkLine(), MascotAnimationType.WALKING);
            case "stamp":
                return new MascotDialogue("Tuyệt vời! Méo đóng dấu hành trình cho bạn nha!", MascotAnimationType.STAMP);
            case "comfort":
                return new MascotDialogue("Không sao đâu, mình thử lại nhé!", MascotAnimationType.COMFORT);
            case "error":
                return new MascotDialogue("Ối, có chút trục trặc rồi. Bạn kiểm tra lại nha!", MascotAnimationType.ERROR);
            case "box":
                return new MascotDialogue("Thả Méo ra với!", MascotAnimationType.BOX);
            case "location":
                return new MascotDialogue(context.isEmpty() ? "Bạn đang ở đâu nhỉ? Bật định vị để Méo xem nha!" : "Méo thấy bạn đang ở: " + context, MascotAnimationType.TALKING);
            case "talk":
                return new MascotDialogue(context.isEmpty() ? "Bạn muốn Méo giúp gì nè?" : context, MascotAnimationType.TALKING);
            case "login":
                return new MascotDialogue("Đăng nhập liền tay để Bé Méo dẫn bạn đi oanh tạc ẩm thực nghen!", MascotAnimationType.WAVE);
            case "login_error":
                return new MascotDialogue("Email hoặc mật khẩu chưa đúng, bạn thử lại nhé.", MascotAnimationType.ERROR);
            case "login_empty_email":
                return new MascotDialogue("Bạn quên nhập email rồi nè.", MascotAnimationType.ERROR);
            case "login_invalid_email":
                return new MascotDialogue("Email này nhìn chưa giống email", MascotAnimationType.ERROR);
            case "login_short_password":
                return new MascotDialogue("Mật khẩu cần ít nhất 6 ký tự nha.", MascotAnimationType.ERROR);
            case "login_success":
                return new MascotDialogue(context.isEmpty() ? "Đăng nhập được rồi, chào bạn!" : "Đăng nhập được rồi, chào " + context + "!", MascotAnimationType.HAPPY);
            case "login_loading":
                return new MascotDialogue("Đợi Méo xíu nha…", MascotAnimationType.DRINK_TEA);
            case "register":
                return new MascotDialogue("Cho Méo biết tên bạn nha!", MascotAnimationType.TALKING);
            case "register_success":
                return new MascotDialogue("Xong rồi! Chào bạn, mình đi chơi thôi!", MascotAnimationType.HAPPY);
            case "register_error":
                return new MascotDialogue("Bạn chưa nhập tên kìa.", MascotAnimationType.ERROR);
            case "change_password":
                return new MascotDialogue("Mật khẩu mới từ 6 ký tự trở lên là được nghen.", MascotAnimationType.TALKING);
            case "change_password_missing_old":
                return new MascotDialogue("Bạn chưa nhập mật khẩu hiện tại.", MascotAnimationType.ERROR);
            case "change_password_short_new":
                return new MascotDialogue("Mật khẩu mới cần từ 6 ký tự trở lên nha.", MascotAnimationType.ERROR);
            case "change_password_mismatch":
                return new MascotDialogue("Hai mật khẩu mới chưa giống nhau, gõ lại giúp Méo nha.", MascotAnimationType.ERROR);
            case "change_password_success":
                return new MascotDialogue("Đổi xong rồi, nhớ mật khẩu mới nha!", MascotAnimationType.HAPPY);
            case "profile_saved":
                return new MascotDialogue("Đã lưu thông tin của bạn rồi!", MascotAnimationType.HAPPY);
            case "profile_empty_name":
                return new MascotDialogue("Tên không được để trống nha.", MascotAnimationType.ERROR);
            case "map":
                return new MascotDialogue("Mình cùng khám phá những địa điểm thú vị trên bản đồ nha!", MascotAnimationType.WAVE);
            case "explore_not_found":
                return new MascotDialogue(context.isEmpty() ? "Méo không tìm thấy địa điểm đó. Bạn thử tên khác nha." : "Méo không thấy '" + context + "'. Bạn thử tên khác nha.", MascotAnimationType.COMFORT);
            case "explore_all_stamped":
                return new MascotDialogue("Bạn đi hết rồi, giỏi quá trời!", MascotAnimationType.HAPPY);
            case "planner_budget_ok":
                return new MascotDialogue(context.isEmpty() ? "Mình cùng cân đối ngân sách cho chuyến đi nha!" : context, MascotAnimationType.TALKING);
            case "planner_budget_tight":
                return new MascotDialogue(context.isEmpty() ? "Ngân sách hơi eo hẹp đó, mình cân đối lại nha." : context, MascotAnimationType.COMFORT);
            case "planner_selected":
                return new MascotDialogue("Đã chọn rồi! Sang tab Lịch trình xem nhé.", MascotAnimationType.HAPPY);
            case "itinerary_empty":
                return new MascotDialogue("Zzz… Chưa có lịch trình nào hết. Mình tạo một cái nghen!", MascotAnimationType.SLEEP);
            case "profile_no_stamps":
                return new MascotDialogue(context.isEmpty() ? "Bạn chưa có dấu nào. Đi đóng dấu đầu tiên nhé!" : context, MascotAnimationType.COMFORT);
            case "profile_progress":
                return new MascotDialogue(context.isEmpty() ? "Bạn có thêm dấu hành trình rồi, giỏi quá!" : context, MascotAnimationType.HAPPY);
            case "gps_approaching":
                return new MascotDialogue(context.isEmpty() ? "Còn một chút nữa thôi, đi tiếp nghen!" : context, MascotAnimationType.WALKING);
            case "checkin_arrived":
                return new MascotDialogue(context.isEmpty() ? "Bạn tới nơi rồi! Trả lời Méo một câu để nhận dấu nha!" : context, MascotAnimationType.WAVE);
            case "quiz_wrong":
                return new MascotDialogue(context.isEmpty() ? "Chưa đúng rồi, thử lại nha." : context, MascotAnimationType.ERROR);
            case "stamp_duplicate":
                return new MascotDialogue("Dấu này bạn có rồi nè!", MascotAnimationType.ERROR);
            case "stamp_success":
                return new MascotDialogue(context.isEmpty() ? "Cạch! Đã đóng dấu hành trình. Bạn giỏi quá!" : context, MascotAnimationType.STAMP);
            case "badge_unlocked":
                return new MascotDialogue(context.isEmpty() ? "Chúc mừng bạn mở khóa huy hiệu mới!" : context, MascotAnimationType.HAPPY);
            case "planner":
                return new MascotDialogue("Bạn muốn đi đâu? Méo sẽ giúp bạn lên lịch trình phù hợp nè!", MascotAnimationType.TALKING);
            case "history":
                return new MascotDialogue("Đây là những hành trình bạn đã lưu. Mình xem lại kỷ niệm nha!", MascotAnimationType.FRONT);
            case "itinerary_latest":
                return new MascotDialogue(context.isEmpty() ? "Mình cùng xem lại lịch trình mới nhất nha!" : context, MascotAnimationType.FRONT);
            case "result":
                return new MascotDialogue("Méo đã sắp xếp lịch trình rồi! Cùng xem chuyến đi nhé!", MascotAnimationType.HAPPY);
            case "passport":
                return new MascotDialogue("Thả Méo ra với!", MascotAnimationType.BOX);
            case "badges":
                return new MascotDialogue("Mỗi huy hiệu là một kỷ niệm đáng nhớ. Cố gắng sưu tầm nha!", MascotAnimationType.HAPPY);
            case "profile":
                return new MascotDialogue("Đây là góc cá nhân của bạn. Méo cùng bạn xem lại thành tích nhé!", MascotAnimationType.WAVE);
            case "settings":
                return new MascotDialogue("Bạn có thể điều chỉnh ứng dụng trong phần cài đặt nha!", MascotAnimationType.TALKING);
            case "account":
                return new MascotDialogue("Bảo vệ tài khoản cũng quan trọng như mỗi chuyến đi đó nha!", MascotAnimationType.TALKING);
            default:
                return new MascotDialogue(context.isEmpty() ? "Meo meo! Méo luôn ở đây với bạn." : context, MascotAnimationType.IDLE);
        }
    }

    private int walkLineIndex;

    private String pickWalkLine() {
        walkLineIndex++;
        return walkLineIndex % 2 == 1 ? "Dạo một vòng cho khỏe nè~" : "Méo đi tuần tra Sài Gòn đây.";
    }

    private MascotAnimationType animationFor(String key) {
        switch (key) {
            case "hello": case "wave": case "login": case "map": case "profile": return MascotAnimationType.WAVE;
            case "wake": return MascotAnimationType.WAKE;
            case "milk_tea": case "login_loading": return MascotAnimationType.DRINK_TEA;
            case "happy": return MascotAnimationType.HAPPY;
            case "sleep": return MascotAnimationType.SLEEP;
            case "walk": return MascotAnimationType.WALKING;
            case "stamp": return MascotAnimationType.STAMP;
            case "comfort": return MascotAnimationType.COMFORT;
            case "error": case "login_error": case "login_empty_email": case "login_invalid_email":
            case "login_short_password": case "register_error": case "change_password_missing_old":
            case "change_password_short_new": case "change_password_mismatch": case "profile_empty_name":
            case "quiz_wrong": case "stamp_duplicate": return MascotAnimationType.ERROR;
            case "box": return MascotAnimationType.BOX;
            case "talk": case "location": case "planner":
            case "settings": case "account": case "register": case "change_password":
            case "planner_budget_ok": return MascotAnimationType.TALKING;
            case "history": case "itinerary_latest": return MascotAnimationType.FRONT;
            case "passport": return MascotAnimationType.BOX;
            case "gps_approaching": return MascotAnimationType.WALKING;
            case "checkin_arrived": return MascotAnimationType.WAVE;
            case "stamp_success": return MascotAnimationType.STAMP;
            case "itinerary_empty": return MascotAnimationType.SLEEP;
            case "explore_not_found": case "planner_budget_tight": case "profile_no_stamps": return MascotAnimationType.COMFORT;
            case "register_success": case "profile_saved": case "login_success":
            case "change_password_success": case "planner_selected": case "explore_all_stamped":
            case "profile_progress": case "badge_unlocked": return MascotAnimationType.HAPPY;
            case "result": case "badges": return MascotAnimationType.HAPPY;
            default: return MascotAnimationType.IDLE;
        }
    }
}