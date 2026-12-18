# 11ultra-X

Bộ tiện ích mở rộng dành riêng cho màn hình phụ (`126 × 294`) của **Xiaomi Mi 11 Ultra** (HyperOS / Android 14).  
Chạy **song song** với màn hình phụ mặc định Xiaomi — chỉ bổ sung các tính năng mặc định **không có**, tự trả màn hình phụ về mặc định khi tắt hoặc hết thời gian chờ.

[![Tải nhanh APK mới nhất](https://img.shields.io/badge/T%E1%BA%A3i%20nhanh%20APK-11ultra--X%20(M%E1%BB%9Bi%20nh%E1%BA%A5t)-0284C7?style=for-the-badge&logo=android&logoColor=white)](https://github.com/ducmanh-jr/11ultra-X/releases/latest/download/11ultra-X-release.apk)
[![Xem tất cả Releases](https://img.shields.io/github/v/release/ducmanh-jr/11ultra-X?label=Phiên%20bản&style=for-the-badge&color=0F172A)](https://github.com/ducmanh-jr/11ultra-X/releases)

> **[Bấm vào đây để tải trực tiếp `11ultra-X-release.apk` bản mới nhất](https://github.com/ducmanh-jr/11ultra-X/releases/latest/download/11ultra-X-release.apk)**

---

## Các tính năng mở rộng (mặc định không có)
- **Năng lượng & Nhiệt độ (`ENERGY`):** Vòng tròn hiển thị `% Pin`, công suất sạc/xả thực tế (`W`), nhiệt độ máy (`°C`), trạng thái *Sạc nhanh*, cảnh báo quá nhiệt (`40 / 42 / 45°C`) và nhắc rút sạc khi đạt ngưỡng (`80 / 90 / 100%`).
- **Ví Mã QR mặt lưng (`QR`):** Hiển thị ảnh QR chuyển khoản / Wi-Fi sắc nét không bị cắt viền; tự động mở khi bạn mở app Ngân hàng / Thanh toán đã chọn (`Usage Access`).
- **Đèn trợ sáng cận cảnh & Flash (`FILL_LIGHT`):** Biến màn hình phụ 1.1" AMOLED thành đèn hắt sáng tối đa (`1.0f`) với 3 tông màu (`Trắng / Ấm / Dịu`) kèm nút bật/tắt Đèn Flash sau.
- **Cảm biến & Thời gian sáng vượt mức 30s:** Chặn lật úp/ngửa hoặc tự bật khi úp máy, lắc để bật nhanh (tự bỏ qua khi trong túi quần), giữ sáng `60s / 120s / 5 phút / Luôn sáng` + Pixel Shift chống lưu ảnh, Chế độ Ngủ (Bedtime).
- **Tab `Cấp quyền` + Root 1 chạm:** Cấp quyền nhanh trên máy Root (Magisk / KernelSU) hoặc mở từng trang cài đặt HyperOS; giữ nguyên cài đặt `com.xiaomi.misubscreenui` để dùng song song.
- **Tự cập nhật OTA:** Tự kiểm tra, tải và cài đặt bản mới từ **GitHub Releases** (`ducmanh-jr/11ultra-X`).

## Đẩy code & phát hành bản mới (OTA)
1. Tăng `versionCode` và `versionName` trong `app/build.gradle.kts`.
2. Build bản Release trên máy local để giữ nguyên chữ ký OTA:
   ```powershell
   gradle lintDebug assembleRelease --no-daemon
   ```
3. Commit & push code lên GitHub:
   ```powershell
   git add -A
   git commit -m "Release v1.2.0"
   git push origin main
   ```
4. Tạo GitHub Release bằng `gh` CLI:
   ```powershell
   gh release create v1.2.0 app\build\outputs\apk\release\11ultra-X-release.apk --target main --title "11ultra-X v1.2.0" --notes "Ghi chú bản phát hành"
   ```
5. Khi mở app **11ultra-X** trên điện thoại, ứng dụng sẽ tự phát hiện bản mới và cho phép tải + cài đặt đè ngay.
