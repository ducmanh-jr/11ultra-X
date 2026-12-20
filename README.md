# 11ultra-X

Bộ công cụ điều khiển và mở rộng màn hình phụ (`126 × 294`) dành riêng cho **Xiaomi Mi 11 Ultra** (`star` — HyperOS / MIUI, Android 11–14+, **không cần Root** nhờ Shizuku).

**Nguyên tắc cốt lõi:** Chạy **song song** với màn hình phụ mặc định của Xiaomi (`com.xiaomi.misubscreenui`) — giữ nguyên hình nền, đồng hồ, chạm đúp, nghiêng để sáng và mọi thiết lập gốc; chỉ bổ sung những tính năng mặc định chưa có.

[![Tải APK mới nhất](https://img.shields.io/badge/T%E1%BA%A3i%20APK-11ultra--X%20(M%E1%BB%9Bi%20nh%E1%BA%A5t)-0D84FF?style=for-the-badge&logo=android&logoColor=white)](https://github.com/ducmanh-jr/11ultra-X/releases/latest/download/11ultra-X-release.apk)
[![Phiên bản mới nhất](https://img.shields.io/github/v/release/ducmanh-jr/11ultra-X?label=Phiên%20bản&style=for-the-badge&color=0F172A)](https://github.com/ducmanh-jr/11ultra-X/releases)

---

## Tính năng chính

### 1. Điều khiển màn hình phụ (`Chức năng`)
- **Công tắc Tổng `ON / OFF`:** Bật/tắt toàn bộ `11ultra-X` ngay ở đầu màn hình; khi `OFF`, hiển thị thông báo rõ và nút **Bật ngay** tại chỗ.
- **Khôi phục màn phụ mặc định:** Nạp lại sạch sẽ `com.xiaomi.misubscreenui/.SubScreenMainActivity` lên `Display #2`.
- **Thời gian sáng vượt mức 30 giây:** Chỉnh `30s / 60s / 2 phút / 5 phút / Luôn sáng` cho màn phụ mặc định.
- **Hiện icon ứng dụng khi mở app:** Hiển thị logo ứng dụng trên nền đen OLED trong **3s / 5s / 8s** rồi tự tắt và nạp lại cảm biến mặc định (`SUB_SCREEN_TIME_OFF`), giữ nguyên chạm đúp & nghiêng mặc định.
- **Tương tác trực tiếp trên màn phụ:**
  - **Chạm đúp** khi đang hiện icon hoặc thông báo để gia hạn sáng (**+15 giây**).
  - **Mũi tên `˄` & Vuốt lên** để chuyển cảnh trượt lên mượt mà về màn hình phụ mặc định Xiaomi.
- **Thông báo màn phụ (`RearNotificationService`):** Tự động nhường thông báo gốc Xiaomi khi màn chính tắt & màn phụ đang nghỉ; khi màn chính đang sáng hoặc màn phụ đang hiển thị bất kỳ gì thì ưu tiên chuyển cảnh sang thông báo `11ultra-X` rồi chuyển cảnh trả về trạng thái trước đó.
- **Cảm biến mặc định:** Bật/tắt trực tiếp `Chạm đúp để đánh thức` (`subscreen_gesture_wakeup`), `Nghiêng để sáng` (`sub_screen_face_up`), và nút **Khôi phục** màn phụ mặc định.
- **Quét khóa cảm biến (Chẩn đoán hệ thống):** Thu thập toàn bộ trạng thái app, quyền, cấu hình, `Display #2`, `misubscreenui` và `settings` chỉ với 1 chạm sao chép (chạy được cả khi chưa kết nối Shizuku).

### 2. Shizuku & Công tắc Tổng `ON / OFF` (`Shizuku`)
- **Không cần Root:** Kết nối qua **Shizuku** (`moe.shizuku.privileged.api`) hoặc tự động dùng Root nếu có.
- **Công tắc Tổng `ON / OFF` 1 chạm (`WRITE_SECURE_SETTINGS`):** Khi `OFF`, dừng 100% mọi dịch vụ/thông báo/icon của `11ultra-X`, trả màn phụ về mặc định Xiaomi và tắt USB & Wi-Fi debugging để dùng app bảo mật (Ngân hàng, VNeID...). Khi `ON` lại (yêu cầu có Wi-Fi), tự mở Shizuku để bật nhanh.
- **Tự tắt khi mở app đã chọn:** Tự động chuyển về `OFF` (mặc định Xiaomi) khi bạn mở các app bảo mật đã chọn.
- **2 tiện ích `1×1` SVG trong suốt ngoài màn hình chính (không chữ, không nền):**
  - **Bật / Tắt `11ultra-X` (`1×1`):** Icon nút Nguồn hình tròn (`ON` xanh ngọc ↔ `OFF` xám tối).
  - **Khôi phục màn phụ mặc định (`1×1`):** Icon Trăng khuyết ↔ Mặt trời.

### 3. Quản lý quyền & Tự cập nhật OTA (`Cấp quyền`)
- Kiểm tra trực quan các quyền hệ thống (`Usage Access`, `Notification Access`, `Pin không hạn chế`, `Cài đặt ứng dụng`, `Cài đặt hạn chế` trên HyperOS).
- Tự kiểm tra, tải và cài đặt bản cập nhật mới trực tiếp từ **GitHub Releases**.

---

## Yêu cầu & Cài đặt nhanh
1. Cài đặt `11ultra-X-release.apk` (Android 11 / SDK 30 trở lên, tối ưu cho Xiaomi Mi 11 Ultra).
2. Cài và khởi chạy **Shizuku** (bằng Gỡ lỗi qua Wi-Fi hoặc cáp USB).
3. Mở **11ultra-X → Shizuku**, bấm **Cấp** ở mục **Quyền bật/tắt 1 chạm** (chỉ làm 1 lần duy nhất, không mất khi khởi động lại).
4. *(Tùy chọn)* Thêm 2 tiện ích `1×1` (**Nút Ngân hàng** và **Sáng ngay**) ra màn hình chính ngay trong tab **Shizuku**.

> **Lưu ý khi dùng Ngân hàng ngoài đường (chỉ có 4G/5G):** Android chỉ cho phép khởi động lại *Gỡ lỗi qua Wi-Fi* khi có kết nối Wi-Fi (hoặc Hotspot tạm 5 giây từ máy khác). Nếu chưa tắt gỡ lỗi thì Shizuku vẫn hoạt động bình thường khi dùng 4G/5G hoặc offline.

---

## Phát triển & Phát hành OTA (Local Build)
1. Cập nhật `versionCode` và `versionName` trong `app/build.gradle.kts`.
2. Build & kiểm tra lint/release trên máy local (giữ nguyên khóa ký OTA):
   ```powershell
   gradle lintDebug assembleRelease --no-daemon
   ```
3. Kiểm tra chữ ký & căn chỉnh APK:
   ```powershell
   apksigner.bat verify --print-certs app\build\outputs\apk\release\11ultra-X-release.apk
   zipalign.exe -c -v 4 app\build\outputs\apk\release\11ultra-X-release.apk
   ```
4. Đẩy code và phát hành lên GitHub Releases:
   ```powershell
   git add -A
   git commit -m "v2.0.3: release notes"
   git push origin main
   gh release create v2.0.3 app\build\outputs\apk\release\11ultra-X-release.apk --title "11ultra-X v2.0.3" --notes "Ghi chú phát hành"
   ```
