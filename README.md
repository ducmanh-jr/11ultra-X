# 11ultra-X

Ứng dụng tùy biến màn hình phụ (`126 × 294`) dành riêng cho **Xiaomi Mi 11 Ultra** (HyperOS / Android 14).

[![Tải nhanh APK mới nhất](https://img.shields.io/badge/T%E1%BA%A3i%20nhanh%20APK-11ultra--X%20(M%E1%BB%9Bi%20nh%E1%BA%A5t)-0284C7?style=for-the-badge&logo=android&logoColor=white)](https://github.com/ducmanh-jr/11ultra-X/releases/latest/download/11ultra-X-release.apk)
[![Xem tất cả Releases](https://img.shields.io/github/v/release/ducmanh-jr/11ultra-X?label=Phiên%20bản&style=for-the-badge&color=0F172A)](https://github.com/ducmanh-jr/11ultra-X/releases)

> **[Bấm vào đây để tải trực tiếp `11ultra-X-release.apk` bản mới nhất](https://github.com/ducmanh-jr/11ultra-X/releases/latest/download/11ultra-X-release.apk)**

---

## Tính năng
- **Tab `Cài đặt` tinh giản (Ceramic White Studio):** Cụm camera Mi 11 Ultra Trắng Gốm xem trước trực tiếp 5 trang hiển thị (Đồng hồ, Năng lượng, Thông báo, Nhạc, Mã QR).
- **Dịch vụ chạy nền ổn định:** Hoạt động ngay cả khi thoát app hoặc khóa màn hình qua `RearDisplayService`.
- **Cảm biến & Thời gian sáng:** Chặn cảm biến lật úp/ngửa mặc định (hoặc tự bật khi úp máy), lắc để bật sáng (chỉnh độ nhạy Nhẹ/Vừa/Mạnh + tự bỏ qua khi bỏ túi), tùy chọn sáng `30s / 60s / 120s / 5 phút / Luôn sáng`, chống lưu ảnh OLED (Pixel Shift).
- **Tự sáng theo sự kiện:**
  - Hiển thị giao diện cuộc gọi đến/đang gọi và thời lượng đàm thoại.
  - Sáng khi có thông báo mới (tùy chọn tất cả hoặc lọc app).
  - Tự sáng khi mở ứng dụng đã chọn (ví dụ app Ngân hàng) và tự chuyển sang **Mã QR** cá nhân.
- **Năng lượng & Cảnh báo:** Vòng tròn hiển thị `% Pin`, công suất sạc thực tế (`W`), nhiệt độ (`°C`), đèn pin, cảnh báo quá nhiệt và nhắc rút sạc khi đầy pin.
- **Chế độ Ngủ (Bedtime):** Tự tắt các sự kiện sáng vào ban đêm (vẫn ưu tiên cuộc gọi đến).
- **Tab `Cấp quyền` + Root 1 chạm:** Hỗ trợ cấp tất cả quyền hệ thống bằng 1 chạm trên máy đã Root (Magisk / KernelSU), bật/tắt `com.xiaomi.misubscreenui`, hoặc mở nhanh từng trang cài đặt HyperOS.
- **Tự cập nhật OTA:** Tự động kiểm tra, tải và cài đặt bản mới từ **GitHub Releases** (`ducmanh-jr/11ultra-X`).

## Đẩy code & phát hành bản mới (OTA)
1. Tăng `versionCode` và `versionName` trong `app/build.gradle.kts`.
2. Build bản Release trên máy local để giữ nguyên chữ ký OTA:
   ```powershell
   gradle lintDebug assembleRelease --no-daemon
   ```
3. Commit & push code lên GitHub:
   ```powershell
   git add -A
   git commit -m "Release v1.1.0"
   git push origin main
   ```
4. Tạo GitHub Release bằng `gh` CLI (để khớp chữ ký APK với bản cài trên máy):
   ```powershell
   gh release create v1.1.0 app\build\outputs\apk\release\11ultra-X-release.apk --target main --title "11ultra-X v1.1.0" --notes "Ghi chú bản phát hành"
   ```
5. Khi mở app **11ultra-X** trên điện thoại, ứng dụng sẽ tự phát hiện bản mới và cho phép tải + cài đặt đè ngay.
