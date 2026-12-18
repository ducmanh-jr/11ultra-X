# 11ultra-X

Ứng dụng tùy biến màn hình phụ (`126 × 294`) dành riêng cho **Xiaomi Mi 11 Ultra** (HyperOS / Android 14).

[![Tải nhanh APK mới nhất](https://img.shields.io/badge/T%E1%BA%A3i%20nhanh%20APK-11ultra--X%20(M%E1%BB%9Bi%20nh%E1%BA%A5t)-0284C7?style=for-the-badge&logo=android&logoColor=white)](https://github.com/ducmanh-jr/11ultra-X/releases/latest/download/11ultra-X-release.apk)
[![Xem tất cả Releases](https://img.shields.io/github/v/release/ducmanh-jr/11ultra-X?label=Phiên%20bản&style=for-the-badge&color=0F172A)](https://github.com/ducmanh-jr/11ultra-X/releases)

> **[Bấm vào đây để tải trực tiếp `11ultra-X-release.apk` bản mới nhất](https://github.com/ducmanh-jr/11ultra-X/releases/latest/download/11ultra-X-release.apk)**

---

## Tính năng hiện tại
- Tự động dò màn hình phụ qua `DisplayManager` (`displayId=2`, `126×294`) và chiếu giao diện `Presentation` trực tiếp.
- Giao diện **Ceramic White Studio** sáng sủa, xem trước trực tiếp nằm ngay cạnh cụm camera Mi 11 Ultra.
- 4 trang hiển thị (Đồng hồ, Thông báo, Điều khiển nhạc, Pin/Công suất sạc W/Nhiệt độ + Đèn pin + Pomodoro) hỗ trợ chạm & vuốt trực tiếp.
- Chọn ảnh nền cá nhân từ Thư viện (Android Photo Picker, không cần quyền bộ nhớ), xoay ngang 90°, chống lưu ảnh OLED (Pixel Shift).
- Trung tâm điều hướng nhanh tới các cài đặt HyperOS và `com.xiaomi.misubscreenui`.
- Tự động kiểm tra, tải và cài đặt bản cập nhật mới từ **GitHub Releases** (`ducmanh-jr/11ultra-X`).

## Đẩy code & phát hành bản mới (OTA)
1. Tăng `versionCode` và `versionName` trong `app/build.gradle.kts`.
2. Commit & push code lên GitHub:
   ```bash
   git add .
   git commit -m "Release v1.0.1"
   git push origin main
   ```
3. Tạo tag & push để GitHub Actions tự build và tạo Release (hoặc tạo Release thủ công trên GitHub và đính kèm `11ultra-X-release.apk`):
   ```bash
   git tag v1.0.1
   git push origin v1.0.1
   ```
4. Khi mở app **11ultra-X** trên điện thoại, ứng dụng sẽ tự phát hiện bản mới và cho phép tải + cài đặt ngay.
