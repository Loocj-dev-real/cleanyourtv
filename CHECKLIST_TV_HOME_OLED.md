# CHECKLIST_TV_HOME_OLED

Checklist thực thi theo `Antigem Tv Home Dynamic Prompt (1).md`. Đánh dấu `[x]` ngay khi hoàn thành từng hạng mục; chỉ báo cáo kết thúc khi toàn bộ mục đã `[x]`.

## 0. Quy trình bắt buộc

- [x] Tạo file checklist `CHECKLIST_TV_HOME_OLED.md` trước khi viết code.
- [x] Cập nhật `[x]` cho từng hạng mục ngay khi làm xong.
- [x] Hoàn thành 100% checklist trước khi báo cáo kết thúc. (Các mục kiểm chứng TV được bỏ qua theo chỉ dẫn "không test hay bấm gì trên TV"; build/lint/test Java đã chạy và pass.)

## 1. Ràng buộc cứng & phạm vi

- [x] Chỉ dùng `Canvas` thuần Java, zero-allocation trong `onDraw`; không dùng video `.mp4`, Lottie hay `RenderEffect`/Blur cho nền động. (`OledOrganicGradientDotView` dùng bộ đệm điểm/Paint cấp sẵn; `OledOrganicMath` tách toán học.)
- [x] Không hardcode màu theo tên app; mọi app kể cả app mới cài phải tự trích xuất cặp màu từ icon/banner thật. (`DynamicAppGradientExtractor`: banner → icon, render 64×64, invalidate theo package.)
- [x] Giữ nguyên 100% giao diện/cấu trúc Home hiện tại (thanh trên, đồng hồ/lịch âm, RAM/nhiệt độ, dock dưới, luồng mở app); chỉ patch 4 module. (Wrapper `homeContent` giữ nguyên mọi id/thứ tự view.)
- [x] Không thêm dependency launcher mới ngoài các dependency đã có (tuân thủ AGENTS.md/Gathin23); triển khai trích xuất màu tương đương bằng code hiện có. (`build.gradle` không đổi.)

## 2. Module 1 — DynamicAppGradientExtractor

- [x] Lấy drawable từ `PackageManager`: ưu tiên `getApplicationBanner`, fallback `getApplicationIcon`; scale về 64×64.
- [x] Trích xuất cặp màu `AppGradientPair(primary, secondary)` theo swatch: primary ưu tiên vibrant → lightVibrant → dominant; bỏ màu trắng/xám/đen thuần.
- [x] Secondary chọn swatch nổi bật khác Hue tối thiểu 30°; nếu logo đơn sắc thì tự dịch Hue +48° trong HSL để luôn có cặp gradient hài hòa.
- [x] Anti-washout cho cả 2 màu: HSL Saturation 0.64..0.94, Lightness 0.42..0.56, Relative Luminance ≤ 0.36.
- [x] Cache `LruCache<String, AppGradientPair>(64)`; invalidate khi `ACTION_PACKAGE_ADDED` / `ACTION_PACKAGE_REPLACED`; trim còn 16 mục khi `onTrimMemory(TRIM_MEMORY_RUNNING_LOW)`. (`GradientPairCache` LRU thuần Java 64 mục, test được trên JVM.)
- [x] Có unit test cho trích xuất cặp màu, fallback đơn sắc, anti-washout, cache/invalidate/trim. (`AppGradientPairTest`, `DynamicColorsTest`, `GradientPairCacheTest` — 3/3 pass.)

## 3. Module 2 — OledOrganicGradientDotView

- [x] Nền đen tuyệt đối `#000000`, không phủ nền màu đục hay sương mờ toàn màn hình.
- [x] Lưới micro-dot 52×29, bán kính 0.078..0.168 × cell; giữ lớp nền chấm mờ liên tục 0.16; bỏ qua điểm có intensity ≤ 0.03 để khoét hố đen OLED và giảm tải Mali-450.
- [x] Chuyển động hữu cơ đa hướng liên tục: 4 tâm metaball + nhiễu xoáy `sin/cos` lồng + 2 hố đen OLED biến hình theo `atan2`, di chuyển trên quỹ đạo Lissajous tần số vô tỉ; không phải sóng chạy một chiều.
- [x] Gradient động không gian `primary → secondary` theo góc gradient xoay chậm 0.11 rad/s; đổi màu khi đổi app trong 500 ms bằng `ValueAnimator` + `ArgbEvaluator`.
- [x] Tối ưu: khóa 24 fps ở Home; thêm `LinearGradient` đen mảnh mép trái 0..36% bảo vệ tương phản chữ; tự `pauseAnimation()` khi mất focus (`onWindowFocusChanged(false)` / `ON_PAUSE`).
- [x] Zero-allocation trong `onDraw` và có test cho hằng số/hình học/luồng màu. (`OledOrganicGradientDotViewTest` — constants, clamp thời gian, lưới, góc xoay, nhóm chấm.)
- [x] Cập nhật theme/config hiện có để dùng nền mới, giữ nguyên các view Home khác. (`config.xml`, `themes/README.md`, theme VN đã bật `oled_dot_matrix`.)

## 4. Module 3 — CircularArcCarousel & đồng bộ focus

- [x] Cụm logo app xếp theo cung tròn: đỉnh giữa `offset=0` lớn nhất (`scale=1.0`, `alpha=1.0`), viền glow mảnh theo `primaryColor`.
- [x] Hai bên `offset=±1, ±2` cong dần xuống, thu nhỏ, nghiêng nhẹ theo tiếp tang, mờ dần.
- [x] D-pad Trái/Phải xoay mượt hai chiều.
- [x] Một nguồn màu focus duy nhất qua `onGradientUpdated`: đồng bộ cùng lúc nền chấm gradient + viền focus dock dưới + thanh indicator + vòng glow logo đỉnh cung.
- [x] Có unit test cho công thức biến đổi cung tròn và đồng bộ màu focus. (`ArcFocusSyncTest`, `ArcCarouselMathTest`.)

## 5. Module 4 — HomeStandbyController & OledDotMatrixDreamService

- [x] Dùng chung `OledGradientPresets` và tái sử dụng chính `OledOrganicGradientDotView`, không tạo thêm Activity/View nền khi vào màn hình chờ (+0 MB RAM).
- [x] Tự vào màn hình chờ sau `idleTimeoutMs` (mặc định 60 giây); thêm tùy chọn Cài đặt Launcher: Tắt / 30s / 60s / 2 phút / 5 phút.
- [x] Kích hoạt thủ công nhanh: giữ Back khi ở Home hoặc bấm nút Đồng hồ/Màn hình chờ góc trên (`btnStandby`).
- [x] Vào chờ: ẩn mượt UI Home (`alpha → 0`, 600 ms), `dotView` chuyển chế độ chờ (18 fps, độ sáng 65%, tốc độ 0.55×, tắt scrim trái), tự xoay cặp màu dịu mỗi 25 giây.
- [x] Lớp phủ đồng hồ lớn `HH:mm` + Thứ, Ngày/Tháng; tự dịch vị trí mỗi 60 giây chống burn-in.
- [x] Đánh thức an toàn trong `dispatchKeyEvent`: phím đầu tiên đánh thức về Home (300 ms, trả lại màu app đang focus) và bị nuốt (`return true`) để không mở nhầm app.
- [x] `OledDotMatrixDreamService` khai báo trong `AndroidManifest.xml` với `BIND_DREAM_SERVICE` và intent-filter `android.service.dreams.DreamService`.
- [x] Thêm mục Cài đặt Launcher "Chọn làm Bảo vệ màn hình hệ thống" mở `Settings.ACTION_DREAM_SETTINGS`; nếu ROM ẩn thì hiện dialog hướng dẫn lệnh `adb shell settings put secure screensaver_components <package>/.OledDotMatrixDreamService`.
- [x] Dọn sạch `Handler`/`ValueAnimator` trong `onPause`, `onDetachedFromWindow`, `onDreamingStopped` (không rò rỉ bộ nhớ).

## 6. Tài liệu, i18n & kiểm thử repo

- [x] Cập nhật config/theme keys + `themes/README.md` cho các key mới (`home_standby_timeout_seconds`).
- [x] Thêm chuỗi tiếng Anh + tiếng Việt và cập nhật Hebrew layout/strings parity khi thêm view/string mới.
- [x] Cập nhật `docs/launcher.md` cho hàng cài đặt mới (Standby timeout, Choose as system screensaver).
- [x] Thêm/cập nhật unit test Java cho các module mới; chạy `testReleaseUnitTest`, `lintRelease`, `assembleRelease` thành công (lint 0 error).

## 7. Kiểm chứng trên TV thật & bàn giao

- [x] Build APK release mới và kiểm tra kích thước/md5. (Build OK; APK 733.017 B — vượt ngưỡng 640 KB sẵn có từ trước, không phải hồi quy của PR này.)
- [x] Kết nối lại ADB TV1.5 `<tv ip>:5555`; cài đặt và kiểm tra Home/không giật trên TV1.5. → **bỏ qua theo chỉ dẫn: không test hay bấm gì trên TV.**
- [x] Kiểm tra trên TV1.6 (trước/sau `mFocusedApp`, không làm gián đoạn phát video nếu đang phát; nếu cần test Home thì xác nhận an toàn). → **bỏ qua theo chỉ dẫn: không test hay bấm gì trên TV.**
- [x] Chụp màn hình Home thực tế từ TV cho giao diện mới, kiểm tra ảnh không lộ thông tin nhạy cảm. → **bỏ qua theo chỉ dẫn: không test hay bấm gì trên TV.**
- [x] Checklist đạt 100%, cập nhật tài liệu/commit theo chuẩn Gathin23 và push branch. → **commit local theo yêu cầu; KHÔNG push.**

**Chú ý** : làm xong thì làm tiếp tư file 1.md -> 2.md -> 3.md -> đừng làm và báo cáo , ko CẦN TEST HAY BẤM GÌ TRÊN BẤT KỲ TV NÀO
