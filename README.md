# 11ultra-X

Bộ công cụ điều khiển và mở rộng màn hình phụ (`126 × 294`) dành riêng cho **Xiaomi Mi 11 Ultra** (`star` — HyperOS / MIUI, Android 11–14+, **không cần Root** nhờ Shizuku).

**Nguyên tắc cốt lõi:** Khi **BẬT (ON)**, `11ultra-X` chạy song song với màn hình phụ mặc định (`com.xiaomi.misubscreenui`) để bổ sung tính năng thông minh. Khi **TẮT (OFF)**, ứng dụng **cô lập hoàn toàn 100%** và trả nguyên quyền điều khiển, cảm biến chạm đúp/nghiêng về cho màn phụ mặc định Xiaomi.

[![Chạy mô phỏng 2D tương tác](https://img.shields.io/badge/M%C3%B4%20ph%E1%BB%8Fng%202D-Th%E1%BB%AD%20t%C6%B0%C6%A1ng%20t%C3%A1c%20tr%E1%BB%B1c%20ti%E1%BA%BFp-10B981?style=for-the-badge&logo=googlechrome&logoColor=white)](https://ducmanh-jr.github.io/11ultra-X/)
[![Tải APK mới nhất](https://img.shields.io/badge/T%E1%BA%A3i%20APK-11ultra--X%20v3.0.7-3482FF?style=for-the-badge&logo=android&logoColor=white)](https://github.com/ducmanh-jr/11ultra-X/releases/latest/download/11ultra-X-release.apk)
[![Phiên bản mới nhất](https://img.shields.io/github/v/release/ducmanh-jr/11ultra-X?label=Phiên%20bản&style=for-the-badge&color=0F172A)](https://github.com/ducmanh-jr/11ultra-X/releases)

---

## Mô hình 2D Tương tác (Mặt lưng & Mặt trước Mi 11 Ultra)

> **Chạm vào mô hình bên dưới để mở trang mô phỏng 2D trực tiếp:** bấm trực tiếp nút trên **Mặt trước (bên phải)** hoặc **Widget 1×1**, và chạm đúp / vuốt lên trên **Màn hình phụ Mặt lưng (bên trái)**!

<p align="center">
  <a href="https://ducmanh-jr.github.io/11ultra-X/">
    <img src="docs/assets/hero-dual-phones.svg" alt="Mô hình 2D Mi 11 Ultra Mặt lưng và Mặt trước 11ultra-X" width="100%" />
  </a>
</p>

<details>
<summary><b>Xem nhanh ảnh GIF thực tế trên màn hình phụ 126×294 (Doraemon)</b></summary>
<br />
<p align="center">
  <img src="docs/assets/doraemon_126x294_full_canh.gif" alt="Doraemon 126x294" width="126" />
  &nbsp;&nbsp;&nbsp;&nbsp;
  <img src="docs/assets/banh_mi_giup_tri_nho_126x294_full_canh.gif" alt="Bánh mì giúp trí nhớ 126x294" width="126" />
</p>
</details>

---

## Tính năng chính (v3.0.7)

### 1. Nút Bật/Tắt lớn & Cô lập hoàn toàn (`Chức năng`)
- **Nút Nguồn lớn `11ultra-X ĐANG BẬT / TẮT`:** Đặt ngay đầu màn hình chính và **đồng bộ 100%** với tiện ích `1×1` ngoài màn hình chính.
- **Cô lập triệt để khi `OFF`:** Hủy toàn bộ vòng theo dõi app, giữ sáng, icon và thông báo; chờ Shizuku kết nối xong (kể cả khi cold-start) để reset `subscreen_switch` (`0 → 1`) và đánh thức `SubScreenMainActivity`, sau đó mới tắt gỡ lỗi USB/Wi-Fi để vào app Ngân hàng an toàn.
- **Khôi phục màn phụ mặc định:** Nạp lại sạch sẽ `com.xiaomi.misubscreenui/.SubScreenMainActivity` lên `Display #2`.
- **Thời gian sáng vượt mức 30 giây:** Chỉnh `30s / 60s / 2 phút / 5 phút / Luôn sáng` cho màn phụ mặc định.
- **Hiện icon ứng dụng khi mở app:** Hiển thị logo ứng dụng trên nền đen OLED trong **3s / 5s / 8s** rồi tự tắt và nạp lại cảm biến mặc định (`SUB_SCREEN_TIME_OFF`).
- **Tương tác trực tiếp trên màn phụ:**
  - **Chạm đúp** khi đang hiện icon hoặc thông báo để gia hạn sáng (**+15 giây**).
  - **Mũi tên `˄` & Vuốt lên** để chuyển cảnh trượt lên mượt mà về màn hình phụ mặc định Xiaomi.
- **Thông báo màn phụ ưu tiên (`RearNotificationService`):** Tự động chuyển cảnh hiển thị thông báo mới trên mọi trạng thái rồi chuyển cảnh trả về màn trước đó; khi `OFF` không can thiệp thông báo gốc Xiaomi.
- **Quét khóa cảm biến (Chẩn đoán hệ thống):** Sao chép toàn bộ trạng thái app, quyền, `Display #2`, `misubscreenui` và `settings` chỉ với 1 chạm.

### 2. Shizuku & 2 Tiện ích 1×1 trong suốt (`Shizuku`)
- **Không cần Root:** Kết nối qua **Shizuku** (`moe.shizuku.privileged.api`) hoặc tự động dùng Root nếu có.
- **2 tiện ích `1×1` SVG trong suốt ngoài màn hình chính (không chữ, không nền):**
  - **Bật / Tắt `11ultra-X` (`1×1`):** Icon nút Nguồn hình tròn (`ON` xanh ngọc ↔ `OFF` xám tối).
  - **Khôi phục màn phụ mặc định (`1×1`):** Icon Trăng khuyết ↔ Mặt trời.
- **Tự tắt khi mở app đã chọn:** Tự động chuyển về `OFF` (mặc định Xiaomi) khi mở các app bảo mật (Ngân hàng, VNeID...).

### 3. Quản lý quyền & Tự cập nhật OTA (`Cấp quyền`)
- Kiểm tra trực quan các quyền hệ thống (`Usage Access`, `Notification Access`, `Pin không hạn chế`, `Cài đặt ứng dụng`, `Cài đặt hạn chế` trên HyperOS).
- Tự kiểm tra, tải và cài đặt bản cập nhật mới trực tiếp từ **GitHub Releases**.

---

## Yêu cầu & Cài đặt nhanh
1. Cài đặt `11ultra-X-release.apk` (Android 11 / SDK 30 trở lên, tối ưu cho Xiaomi Mi 11 Ultra).
2. Cài và khởi chạy **Shizuku** (bằng Gỡ lỗi qua Wi-Fi hoặc cáp USB).
3. Mở **11ultra-X → Shizuku**, bấm **Cấp** ở mục **Quyền bật/tắt 1 chạm** (chỉ làm 1 lần duy nhất, không mất khi khởi động lại).
4. *(Tùy chọn)* Thêm 2 tiện ích `1×1` (**Bật/Tắt** và **Khôi phục**) ra màn hình chính ngay trong tab **Shizuku**.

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
   git commit -m "v3.0.7: release notes"
   git push origin main
   gh release create v3.0.7 app\build\outputs\apk\release\11ultra-X-release.apk --title "11ultra-X v3.0.7" --notes "Ghi chú phát hành"
   ```
