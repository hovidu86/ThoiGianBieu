# Dùng ngắt quãng (Android)

Chia thời gian dùng điện thoại thành từng đợt: dùng 15 phút thì nghỉ 5 phút.
Chống việc mở TikTok hay Shorts rồi trôi mất cả tiếng. Từ bản 4.0 app chỉ còn
đúng tính năng này; khoá đêm và giấc ngủ của các bản 3.x đã bỏ.

Phải là app gốc chứ không phải web: trình duyệt không có cách nào tắt màn hình
hay hiện lớp phủ đè lên ứng dụng khác.

## Cách hoạt động

- **Chỉ tính lúc màn hình bật và máy đã mở khoá.** Tắt màn hình nghe nhạc thì
  không tính. Thời gian cộng dồn qua nhiều lần mở máy.
- **Trước khi hết đợt** (mặc định 2 phút) hiện một dải cảnh báo. **10 giây cuối**
  hiện đếm ngược. Rồi màn hình tắt, mở lên thấy đồng hồ nghỉ, hết giờ tự tan.
- **Tắt màn hình đủ lâu** (mặc định 5 phút) thì đếm lại từ đầu. Tắt ngắn hơn thì
  tuỳ cách tính đang chọn:

| Cách tính | Còn 10 giây, tắt máy 4 phút rồi mở lại |
|---|---|
| Không bớt | vẫn còn 10 giây, rồi nghỉ đủ 5 phút |
| **Thêm giờ dùng** (mặc định) | còn 12 phút: mỗi phút tắt được thêm (dùng ÷ đếm lại) phút |
| Bớt giờ nghỉ | dùng nốt 10 giây, rồi chỉ nghỉ 1 phút: trừ lần tắt dài nhất trong đợt |

Hai cách sau chỉ tính lần tắt từ 1 phút trở lên. Với cách cuối, phần còn phải
nghỉ dưới 30 giây thì bỏ qua, mở đợt mới luôn.

- **Đang gọi điện** thì hoãn nghỉ tới khi gọi xong. Gọi qua ứng dụng (Zalo,
  Messenger...) hoãn tối đa 20 phút, vì app ghi âm và vài trò chơi cũng báo mình
  đang ở chế độ gọi.
- **Khi nghỉ thì dừng nhạc và video** của app khác, vì màn nghỉ che mất nút dừng.

## Thoát khẩn cấp và mật khẩu

Dải cảnh báo, đếm ngược và màn nghỉ đều có nút **Thoát khẩn cấp**. Bấm vào phải
gõ mật khẩu (ít nhất 10 ký tự); đúng thì bỏ lần nghỉ đó, trừ một lượt trong ngày
(mặc định 2 lượt) và bắt đầu đợt mới.

- Đồng hồ vẫn chạy khi đang gõ. Hết giờ thì vào nghỉ nhưng ô mật khẩu còn đó,
  chưa tắt màn hình, để gõ nốt. Bỏ 30 giây không gõ thì đóng.
- Gõ sai không mất lượt. Sai 5 lần liền thì chờ 30 giây.
- **Nới lỏng thiết lập cũng phải gõ mật khẩu**: tắt app, tăng phút dùng, giảm
  phút nghỉ, tăng lượt, đổi khung giờ... (`ThietLap.noiLong`). Bật app hay siết
  chặt hơn thì không.
- Quên mật khẩu: bấm *Đổi → Quên mật khẩu*, 15 phút sau đặt được mật khẩu mới.
- Mã mở khoá đặt từ bản 3.x vẫn dùng được.

## Các quyền

| Quyền | Để làm gì |
|---|---|
| **Hiện trên ứng dụng khác** (bắt buộc) | cảnh báo, đếm ngược, màn nghỉ, nút thoát |
| Quản trị thiết bị | tắt màn hình khi vào nghỉ. Chỉ xin `force-lock`, không xoá dữ liệu, không đổi mật khẩu máy |
| Thông báo | báo khi nghỉ xong |
| Không giới hạn pin | để hệ thống không tắt dịch vụ nền |

Gỡ quyền hiển thị giữa quãng nghỉ thì app chuyển sang tắt màn hình 30 giây một lần.

## Cấu trúc mã

| Lớp | Việc |
|---|---|
| `NgatQuang` | luật đếm; phần luật thuần không đụng Android nên kiểm thử được |
| `ThietLap` | bộ thiết lập, kiểm hợp lệ, phân loại nới lỏng |
| `CauHinh` | đọc ghi SharedPreferences, phép tính giờ |
| `MatKhau` | băm PBKDF2, hãm gõ sai, đặt lại khi quên |
| `DichVuKhoa` | dịch vụ nền: nhịp đếm, cảnh báo, quãng nghỉ, mọi lớp phủ |
| `LenLich` | báo thức dự phòng, dựng lại dịch vụ nếu bị hệ thống giết |
| `DonBanCu` | dọn báo thức và dữ liệu của bản 3.x, chạy đúng một lần |
| `ChinhActivity` | giao diện duy nhất |

Không dùng thư viện ngoài. Đừng đổi tên `QuanTriReceiver`, `ChinhActivity`,
`DichVuKhoa`, `BaoThucReceiver` hay `applicationId`: người dùng sẽ mất quyền đã
cấp và biểu tượng đã đặt.

Máy Samsung không gửi `USER_PRESENT`, nên lúc mở khoá xong dịch vụ phải tự nhìn
(`batCanhGacMoKhoa`).

## Dựng và phát hành

APK dựng sẵn nằm ở `dist-apk/ThoiGianBieu.apk`. Dựng lại: chạy `Dung-apk.cmd`.

Phát hành: tăng `versionCode` trong `app/build.gradle`, sửa `ghiChu` trong
`version.json`, chạy `Dung-apk.cmd`, rồi commit và push cả APK lẫn
`version.json`. App tự kiểm tra bản mới nhiều nhất 6 tiếng một lần; push xong là
các máy đang dùng thấy ngay. Bản phát hành ký bằng khoá debug của máy dựng
(`~/.android/debug.keystore`), mất khoá này là không cài đè được nữa.
