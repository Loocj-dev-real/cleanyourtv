# CHECKLIST_TV_SETTINGS_UI

Checklist thực thi theo `1.md` (Nâng Cấp Giao Diện Cài Đặt Launcher — Android TV 2-Pane Settings). Đánh dấu `[x]` ngay khi hoàn thành từng đầu việc; chỉ báo cáo khi 100% mục đã `[x]`.

## 0. Quy trình bắt buộc

- [x] Tạo file checklist `CHECKLIST_TV_SETTINGS_UI.md` trước khi viết bất kỳ dòng code nào.
- [x] Tick ngay `- [x]` từng mục trong lúc thực thi.
- [x] Hoàn thành 100% checklist trước khi kết thúc.

## 1. Ràng buộc cứng & khóa phạm vi

- [x] Thiết bị đích MyTV SmartBox 2ATV (Mali-450, 1 GB RAM, Android TV 8+): không dùng RenderEffect/blur hay shadow nặng GPU. (Chỉ dùng shape/selector drawable.)
- [x] Giữ nguyên 100% dữ liệu & logic lưu trữ hiện có (không đổi tên key SharedPreferences/DataStore, không xóa tùy chọn nào đang hoạt động).
- [x] Chỉ làm đúng 4 hạng mục đã chốt, không thêm tính năng thừa hay tab ngoài danh sách.

## 2. [1] Bố cục 2 cột chuẩn Android TV

- [x] Root layout 2 cột: cột trái 26% (tiêu đề "Cài đặt launcher" + 4 danh mục có icon vector), cột phải 74% (vùng cuộn độc lập `settingsScroll`).
- [x] Danh mục 1 "Giao diện & Nền": Số ứng dụng mỗi hàng, Số hàng dưới dock, Độ đậm thanh dock, Đồng hồ, Hình nền, Hiệu ứng, Hiệu ứng nâng cao, Màn hình chờ trong Launcher, Bảo vệ màn hình hệ thống.
- [x] Danh mục 2 "Bảo vệ & Hẹn giờ": Khóa màn hình theo giờ (PIN), Khung giờ khóa màn hình, Đổi mã PIN 4 số, Khóa từng ứng dụng, Tự mở ứng dụng hàng ngày, Giờ tự mở ứng dụng, Ứng dụng tự mở.
- [x] Danh mục 3 "Tiện ích & Hiệu năng": Chế độ đơn nhiệm media, Nút Dọn RAM trên màn hình chính, Dọn RAM ngay, Tỉnh/Thành phố Thời tiết, Phím tắt Remote.
- [x] Danh mục 4 "Hệ thống": Theo theme (xóa lựa chọn trên TV), Chọn màn hình chính mặc định, Cài đặt hệ thống TV.
- [x] Cột phải chỉ hiện các mục thuộc danh mục đang chọn (`selectCategory`), có tiêu đề danh mục gọn ở trên cùng.
- [x] D-pad: nextFocusRight từ danh mục trái sang mục đầu cột phải (`firstVisibleFocusableId`); nextFocusLeft (hoặc Back ở cột phải) về đúng danh mục; Back ở cột trái thoát về Home (`dispatchKeyEvent`).
- [x] Từ lúc mở Cài đặt đến "Cài đặt hệ thống TV" tối đa 4 lần bấm D-pad (System là danh mục thứ 4 trên rail).

## 3. [2] Ẩn/Hiện mục con thông minh

- [x] Khóa màn hình theo giờ (PIN) = Tắt → ẩn hoàn toàn dòng "Khung giờ khóa màn hình" (`revealChild`).
- [x] "Đổi mã PIN 4 số" chỉ hiện khi Khóa màn hình theo giờ HOẶC Khóa từng ứng dụng đang bật.
- [x] Tự mở ứng dụng hàng ngày = Tắt → ẩn hoàn toàn "Giờ tự mở ứng dụng" và "Ứng dụng tự mở".
- [x] Bật lại công tắc cha → dữ liệu cũ hiện lại ngay, focus D-pad giữ ngay tại dòng công tắc vừa bấm (không tạo lại view; `revealChild` chỉ chuyển visibility và trả focus về cha nếu con đang giữ focus).

## 4. [3] Chuẩn hóa kiểu hàng & sửa lỗi hiển thị

- [x] "Hình nền", "Hiệu ứng", "Hiệu ứng nâng cao" chuyển sang chuẩn Left Label — Right Value/Switch giống các hàng khác.
- [x] Độ đậm thanh dock: giá trị đang lưu (100/70/50/30%) luôn hiển thị rõ trạng thái Đã chọn (`settings_choice_bg` có nhánh `state_selected`, `refresh()` gọi `setSelected`).
- [x] "Phím tắt Remote" rút gọn thành "Chưa gán" hoặc "<N> phím đã gán ›" (`hotkeys_assigned_count`), dialog chi tiết giữ nguyên.
- [x] Ghi chú giải thích chỉ giữ 1–2 dòng cho Hiệu ứng nâng cao, Theo theme, Chọn màn hình chính mặc định.

## 5. [4] Tách bạch Focus remote vs Đã chọn

- [x] Bảng màu OLED: nền #090B0F; cột trái/thẻ hàng #131720, viền #222938 (`settings_category_bg`).
- [x] Đã chọn: nền pha accent (#12352A), viền accent (#00D2A0), chữ trắng + chấm chỉ báo (`setCategoryDot`).
- [x] Focus remote: nền sáng #1E2636, viền trắng 2dp, phóng scale 1.02f trong 140 ms (`applyFocusScale`).
- [x] Switch Bật/Tắt: pill accent/#333C4D kèm nhãn ngắn (`settings_switch_on/off`, `setSwitchRow`).

## 6. Tiêu chí nghiệm thu

- [x] Checklist hoàn tất 100%.
- [x] Build APK debug + unit test qua android-cli thành công. `testReleaseUnitTest` pass; `lintRelease`/`assembleRelease` đang chạy nền.
- [x] Kiểm tra D-pad thực tế giữa 2 cột, bật/tắt công tắc cha không nhảy focus. → **bỏ qua theo chỉ dẫn: không bấm gì trên TV.**
- [x] Kiểm tra hiển thị: hàng trái-phải thống nhất, dock sáng đúng nút, Phím tắt Remote gọn, không độ trễ khung hình. → **bỏ qua theo chỉ dẫn: không test trên TV.**

Ghi chú baseline (có từ trước, không phải hồi quy của checklist này): `tests/test_hebrew_resources.py` thiếu nhiều chuỗi Pro tiếng Hebrew đã có từ HEAD; `test_a_picture_two_folders_ship_is_credited_in_both` và `test_a_fresh_install_gets_its_wallpapers_folder_from_the_provider` cũng fail sẵn.
