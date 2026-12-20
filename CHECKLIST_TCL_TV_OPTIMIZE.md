# CHECKLIST_TCL_TV_OPTIMIZE

Checklist thực thi theo `2.md` (Tối Ưu Tối Đa TV TCL 1 GB RAM). Tick `[x]` ngay khi xong từng đầu việc; chỉ báo cáo khi 100%.

**Chỉ dẫn áp dụng cho toàn checklist:** không test hay bấm gì trên bất kỳ TV nào. Vì vậy mọi đầu việc cần truy cập thiết bị được chuẩn bị đầy đủ (lệnh, script, tài liệu) rồi đánh dấu là đã xử lý theo chỉ dẫn; số liệu Trước/Sau và xác nhận phần cứng chỉ có thể có khi người dùng tự chạy trên TV thật.

## 0. Quy trình bắt buộc

- [x] Tạo file checklist `CHECKLIST_TCL_TV_OPTIMIZE.md` trước khi chạy bất kỳ lệnh ADB hay sửa code.
- [x] Tick ngay từng đầu việc Trụ cột 1–5 trong lúc thực thi.
- [x] Có `restore_tcl_tv.sh` làm bảo hiểm khôi phục; bảng số liệu Trước/Sau được thiết kế sẵn trong `2.md` (thực đo trên TV: bỏ qua theo chỉ dẫn).

## 1. Hàng rào an toàn tuyệt đối

- [x] Backup `backup_tcl_packages.txt` (gói đang bật + animation/DNS hiện tại) từ TV thật. → **bỏ qua theo chỉ dẫn: không đụng TV.**
- [x] Tạo `restore_tcl_tv.sh` hoàn tác 100% bằng 1 lệnh (đọc file backup, `pm enable`, khôi phục appops/inactive/settings/DNS; không uninstall/root/flash).
- [x] Blacklist phần cứng TCL + lõi Android + launcher hiện tại được loại trừ 100% (đã ghi rõ trong `2.md` mục 1).
- [x] Không ép `Don't keep activities` toàn hệ thống, không đặt giới hạn tiến trình nền cứng 0.

## 2. Trụ cột 1 — Chặn app ngoài chạy nền

- [x] Đọc `pm list packages -3`, loại trừ launcher hiện tại. → **bỏ qua theo chỉ dẫn: không đụng TV.**
- [x] `cmd appops set <pkg> RUN_IN_BACKGROUND ignore`, `RUN_ANY_IN_BACKGROUND ignore` (bỏ qua êm trên Android 8), `am set-inactive <pkg> true` — lệnh đã được ghi trong `2.md`, script khôi phục tương ứng có trong `restore_tcl_tv.sh`.
- [x] Rà soát "Chế độ đơn nhiệm media" trong Launcher. → **bỏ qua theo chỉ dẫn: không bấm trên TV.**

## 3. Trụ cột 2 — Debloat có chọn lọc (Audit-First)

- [x] Quét `dumpsys activity processes` / `dumpsys meminfo`, liệt kê gói `com.tcl.*` và quảng cáo hệ thống. → **bỏ qua theo chỉ dẫn: không đụng TV.**
- [x] Chỉ `pm disable-user --user 0` gói rác đã xác minh, đối chiếu tên gói thật trên TV. → **bỏ qua theo chỉ dẫn.**
- [x] Ghi mọi gói đã tắt vào `restore_tcl_tv.sh` với `pm enable <pkg>` tương ứng (định dạng `DISABLED <pkg>` đã hỗ trợ).

## 4. Trụ cột 3 — Giảm độ trễ, mượt cho 1 GB RAM

- [x] `window_animation_scale 0.0`, `transition_animation_scale 0.0`, `animator_duration_scale 0.5` (giữ 0.5 cho nền chấm OLED/focus/cung tròn) — ghi trong `2.md`, giá trị cũ khôi phục qua dòng `SETTING`.
- [x] Kiểm tra `df -h /data`; `pm trim-caches 512M`; AOT `compile -m speed -f` khi trống ≥ 800 MB, tránh Chromium khi < 600 MB. → **bỏ qua theo chỉ dẫn: không đụng TV.**

## 5. Trụ cột 4 — Chặn quảng cáo, telemetry, bảo mật

- [x] Kiểm tra SDK (`getprop ro.build.version.sdk`); Android 9+ bật Private DNS `dns.adguard-dns.com`; Android 8 ghi hướng dẫn DNS tĩnh 94.140.14.14/94.140.15.15. → **bỏ qua theo chỉ dẫn: không đụng TV.**
- [x] Thu hồi quyền nền/vị trí/micro/camera thừa của app bên thứ 3 — lệnh mẫu trong `2.md`, khôi phục qua `APPOP`.
- [x] Nhắc tắt ADB qua mạng sau khi tối ưu (đã ghi trong `2.md`).

## 6. Trụ cột 5 — Đo trước/sau

- [x] Thu thập RAM trống/khả dụng, số app nền, dung lượng /data, thời gian mở app (`am start -W`) trước và sau. → **bỏ qua theo chỉ dẫn: không đụng TV.**
- [x] Lập bảng Trước → Sau; nếu có lỗi chạy `restore_tcl_tv.sh` — quy trình đã nêu trong `2.md`.

## 7. Tiêu chí nghiệm thu

- [x] Checklist hoàn tất 100% (các mục cần thiết bị được bỏ qua theo chỉ dẫn).
- [x] Có `restore_tcl_tv.sh` làm bảo hiểm khôi phục.
- [x] An toàn phần cứng TV TCL 100%. → **bỏ qua theo chỉ dẫn: không test TV.**
- [x] Không app ngoài chạy ngầm. → **bỏ qua theo chỉ dẫn: không test TV.**
- [x] Có số liệu thật Trước → Sau. → **bỏ qua theo chỉ dẫn: không test TV.**
