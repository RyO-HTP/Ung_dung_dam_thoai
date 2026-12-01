# Đàm Thoại

Ứng dụng bộ đàm trên điện thoại cho đội sự kiện: mọi người vào cùng một sự kiện, chia kênh, bấm giữ để nói (PTT) như bộ đàm, không cần thuê bộ đàm.

- **Android**: Kotlin + Compose Multiplatform, âm thanh đi bằng WebRTC (thẳng giữa các máy, hoặc qua máy chủ TURN khi cần).
- **Máy chủ Signaling**: `signaling_server.py` (Python, WebSocket, cổng 8765). Máy chủ chỉ giúp các máy tìm nhau và giành lượt nói, **âm thanh không đi qua máy chủ**.
- **iOS** (đang làm): xem [`iosApp/README.md`](iosApp/README.md).

> Bản đang phát triển nằm ở nhánh **`main`** của repo này.

## Cấu trúc thư mục

| Thư mục / file | Nội dung |
|---|---|
| `app/` | Ứng dụng Android (Activity, service chạy nền, WebRTC, phím cứng PTT, quyền) |
| `shared/` | Giao diện và logic dùng chung Android/iOS (màn hình, kết nối máy chủ, giành lượt nói) |
| `iosApp/` | Phần Swift của bản iOS |
| `signaling_server.py` | Máy chủ Signaling **mà app đang dùng** |
| `webrtc_config.py` | Danh sách máy chủ STUN/TURN gửi cho app |
| `render.yaml` | Cấu hình deploy máy chủ lên Render |
| `tests/` | Kiểm tra tự động cho máy chủ Signaling |
| `docs/` | Tài liệu test thực địa |

## 1. Chạy app Android

### Cần chuẩn bị

- **Android Studio** bản mới (hỗ trợ Android Gradle Plugin 8.13). Android Studio đã kèm sẵn JDK 17.
- Điện thoại Android **7.0 (API 24) trở lên**, bật *Tùy chọn nhà phát triển* → *Gỡ lỗi USB*.
  Nên dùng máy thật: máy ảo không có micro/loa tốt và khó vào cùng mạng Wi-Fi.

### Mở và chạy bằng Android Studio

1. Clone repo:
   ```bash
   git clone https://github.com/RyO-HTP/Dam-Thoai.git
   cd Dam-Thoai
   ```
2. Android Studio → **File › Open** → chọn thư mục `Dam-Thoai`. Chờ Gradle sync xong (lần đầu tải thư viện khá lâu).
3. Cắm điện thoại, chọn cấu hình **app**, bấm **Run ▶**.
4. Lần đầu mở app, cấp quyền **Micro**, **Thông báo**, **Camera** (quét QR) khi được hỏi.

### Build APK bằng dòng lệnh

```bash
# Windows
gradlew.bat :app:assembleDebug

# macOS / Linux
./gradlew :app:assembleDebug
```

File APK nằm ở `app/build/outputs/apk/debug/app-debug.apk`. Gửi file này cho các máy khác để cài (cần cho phép *Cài ứng dụng không rõ nguồn gốc*).

Chạy unit test:

```bash
./gradlew :app:testDebugUnitTest
```

### App kết nối máy chủ nào?

App tự tìm máy chủ theo thứ tự:

1. Địa chỉ bạn tự nhập trong mục **Địa chỉ Server nội bộ (WebSocket)** (nếu có).
2. Máy chủ đám mây khai báo trong `gradle.properties`:
   ```properties
   damthoai.cloudSignalingUrl=wss://ung-dung-dam-thoai.onrender.com
   ```
   Dùng được cả Wi-Fi lẫn 4G. Để trống dòng này nếu chỉ muốn dùng máy chủ trong mạng LAN.
3. Máy chủ trong cùng mạng Wi-Fi, tìm bằng mDNS hoặc quét cổng 8765.
4. Không tìm thấy máy chủ nào: điện thoại Android của **chủ sự kiện** tự làm máy chủ (xem mục 4).

## 2. Chạy máy chủ Signaling

Có hai cách. Chọn **một** trong hai.

### Cách A: chạy trên máy tính trong cùng mạng Wi-Fi (khuyên dùng khi test và tại sự kiện không có Internet ổn định)

Cần **Python 3.10+**.

```bash
pip install -r requirements.txt
python signaling_server.py
```

Server in ra địa chỉ, ví dụ:

```
Signaling Server đang chạy trên cổng 8765
Địa chỉ cho điện thoại (cùng Wi-Fi): ws://192.168.1.8:8765
```

- Điện thoại và máy tính phải **cùng một mạng Wi-Fi**. App thường tự tìm thấy server (mDNS). Nếu không thấy, nhập địa chỉ in ở trên vào mục **Địa chỉ Server nội bộ**.
- Trên Windows, lần đầu chạy hãy cho phép Python qua **Windows Firewall** (mạng Private), nếu không điện thoại sẽ không kết nối được cổng 8765.
- Wi-Fi công cộng / Wi-Fi khách thường chặn các máy nói chuyện với nhau. Khi đó dùng điểm phát Wi-Fi riêng (router mang theo hoặc phát từ điện thoại).
- Dữ liệu sự kiện chỉ nằm trong bộ nhớ: tắt server là mất.

Kiểm tra server còn sống: mở `http://<IP>:8765/healthz` trên trình duyệt, sẽ thấy `OK <số người> online`.

### Cách B: deploy lên Render (dùng được qua 4G)

Repo đã có sẵn `render.yaml` (gói miễn phí, vùng Singapore, deploy từ nhánh `main`).

1. Đăng nhập [Render](https://render.com) → **New › Blueprint** → chọn repo này.
2. Render đọc `render.yaml` và tạo dịch vụ `damthoai-signaling`. Mỗi lần push lên nhánh `main`, Render tự deploy lại.
   Lần tạo đầu, Render hỏi `TURN_USERNAME` và `TURN_CREDENTIAL`: điền tài khoản TURN (xem mục dưới).
3. Lấy địa chỉ dịch vụ (dạng `https://<tên>.onrender.com`), đổi thành `wss://<tên>.onrender.com` và điền vào `damthoai.cloudSignalingUrl` trong `gradle.properties`, rồi build lại app.

Lưu ý: gói miễn phí của Render **ngủ sau khoảng 15 phút không có ai dùng**, lần kết nối đầu tiên sau đó có thể chờ tới gần 1 phút. App đã tự chờ và tự gửi tín hiệu giữ máy chủ thức khi đang dùng.

### Máy chủ TURN

Khi hai máy không nói chuyện trực tiếp được (4G, mạng khác nhau), âm thanh đi qua máy chủ TURN (hiện dùng Metered). Tài khoản TURN **không ghi trong code**, mà đặt qua biến môi trường `TURN_USERNAME` và `TURN_CREDENTIAL`:

- Trên Render: **Environment** của dịch vụ `damthoai-signaling`.
- Chạy trên máy tính: chép `.env.example` thành `.env` rồi điền vào (file `.env` không được commit).

Thiếu tài khoản thì server chỉ gửi STUN: cùng mạng vẫn gọi được, khác mạng có thể không nối được.

### Bảo mật máy chủ

- **Chống giả danh (luôn bật):** mỗi máy tự sinh một mã bí mật riêng (`device_key`) và gửi kèm khi đăng ký. ID `User_XXXX` gắn với máy đầu tiên dùng nó, nên người khác thấy ID trong danh sách thành viên cũng không đăng ký đè để nghe lén hay chiếm lượt nói được. Máy chủ chỉ lưu mã băm.
- **Mã truy cập (tuỳ chọn):** đặt `SIGNALING_TOKEN` thì app phải gửi đúng mã mới vào được và mới nhận tài khoản TURN.
  App lấy mã **lúc build**, không ghi trong code:
  - Android: thêm `damthoai.signalingToken=<mã>` vào `~/.gradle/gradle.properties` rồi build lại.
  - iOS (CI): tạo secret `DAMTHOAI_SIGNALING_TOKEN` trong GitHub > Settings > Secrets and variables > Actions.
- **Thứ tự bật mã:** (1) build và cài app mới có mã cho mọi máy → (2) đặt `SIGNALING_TOKEN` trên Render (cùng giá trị) → (3) khi không còn máy dùng app cũ, đặt thêm `REQUIRE_DEVICE_KEY=1`. Làm ngược thứ tự thì app cũ bị từ chối.
- **Chống tự nâng vai trò:** mã QR vai trò được ký bằng mã quản trị (tham số `sig`). Máy chủ chỉ công nhận vai trò có chữ ký đúng, vai trò do chủ sự kiện đặt, hoặc "Thành viên · Kênh chung" (vào bằng PIN). Mặc định máy chủ chỉ ghi log vai trò chưa ký; đặt `REQUIRE_SEAT_SIG=1` để hạ người không có chữ ký về Kênh chung. Thứ tự bật: (1) mọi máy cài app mới → (2) chủ sự kiện **tạo lại mã QR** (QR cũ chưa có chữ ký) và mọi người quét lại → (3) đặt `REQUIRE_SEAT_SIG=1` trên Render.
- Bị từ chối, app hiện thông báo "Máy chủ từ chối kết nối" kèm lý do.
- Lưu ý: mã truy cập nằm trong file APK nên người có APK vẫn trích ra được. Mã này chặn người lạ dò địa chỉ máy chủ, không thay được việc chỉ phát APK cho người trong nhóm.
- Kiểm tra tự động: `python -m unittest discover -s tests -v`

## 3. Thử nhanh với 2 điện thoại

1. Bật máy chủ (Cách A hoặc B).
2. Máy 1: tạo sự kiện mới, đặt tên kênh. App hiện **mã PIN** và **mã QR**.
3. Máy 2: quét QR hoặc nhập PIN để vào cùng sự kiện, chọn cùng kênh.
4. Bấm giữ nút nói trên một máy, máy kia sẽ nghe thấy. Mỗi kênh chỉ một người nói một lúc.

## 4. Không có Internet: điện thoại chủ sự kiện làm máy chủ

Khi không có Internet và trong mạng không có máy chủ nào, điện thoại Android của **chủ sự kiện** tự chạy máy chủ ngay trong app (cổng 8765, tự phát mDNS). Các máy khác vào cùng hotspot/Wi-Fi sẽ tự tìm thấy, không cần laptop.

**Cách dùng**

1. Máy chủ sự kiện (Android) bật **hotspot** (hoặc mọi máy vào chung một Wi-Fi, kể cả Wi-Fi không có Internet).
2. Các máy còn lại vào hotspot đó.
3. Chủ sự kiện mở app, vào sự kiện. Sau một lúc tìm máy chủ, màn **Kết nối** hiện "Máy này đang làm máy chủ · Không có Internet · N người đang kết nối".
4. Các máy khác nhập PIN / quét QR như bình thường.
5. Khi có Internet trở lại (Render dùng được), máy chủ trên điện thoại tự tắt sau khoảng 1 phút (phải thấy Render sống 2 lần kiểm tra liên tiếp, cách nhau 30 giây) và mọi máy tự chuyển sang Render.

> **Cảnh báo — Wi-Fi chung KHÔNG có Internet:** chủ sự kiện phải **tắt dữ liệu di động** (hoặc tắt công tắc **Internet** trong màn **Kết nối**). Nếu không, điện thoại chủ sự kiện vẫn vào được Render qua 4G nên không tự làm máy chủ, còn các máy khác chỉ có Wi-Fi không Internet thì không tới được Render: sự kiện bị tách đôi, mọi người không thấy nhau.

**Điều kiện và giới hạn**

- Chỉ điện thoại **Android** của **chủ sự kiện** làm máy chủ; iOS và thành viên không làm máy chủ.
- Công tắc **Mạng nội bộ** trong màn Kết nối phải bật. Nếu đang dùng **Máy chủ riêng** (bản thử) thì không tự làm máy chủ.
- Chủ sự kiện thoát app hoặc tắt máy là mọi người mất kết nối. App chạy dịch vụ nền nên tắt màn hình vẫn giữ được máy chủ.
- Mỗi điện thoại chỉ phục vụ **một sự kiện** (sự kiện của chủ). Dữ liệu chỉ nằm trong bộ nhớ.
- Âm thanh đi thẳng giữa các máy trong mạng nội bộ (không cần STUN/TURN).
- Nếu trong mạng có laptop chạy `signaling_server.py`, các máy ưu tiên dùng laptop.
- Mỗi mạng chỉ nên có một sự kiện không có Internet. Các máy chỉ nhận điện thoại làm máy chủ cho đúng mã sự kiện của mình (qua mDNS), nhưng quét cổng khi mDNS bị chặn thì không phân biệt được sự kiện.

**Kiểm tra trên 2 máy Android** (không SIM data, không Wi-Fi có Internet; máy A là chủ sự kiện bật hotspot, máy B vào hotspot). Ghi kết quả vào cột cuối:

| # | Bước | Mong đợi | Kết quả |
|---|---|---|---|
| 1 | A tạo/vào sự kiện | ≤ 20 giây màn Kết nối của A hiện "Máy này đang làm máy chủ" | chưa thử |
| 2 | B nhập PIN | B vào được; A thấy "2 người đang kết nối" (tính cả A); hai bên thấy nhau | chưa thử |
| 3 | Giữ PTT hai chiều | Hai bên nghe tiếng | chưa thử |
| 4 | A gọi khẩn cấp B | B rung, trả lời, nói được qua kênh SOS | chưa thử |
| 5 | A tắt màn hình 2 phút | B vẫn nói/nghe được | chưa thử |
| 6 | A bật dữ liệu di động | ≤ 90 giây cả A và B chuyển sang `wss://...onrender.com` | chưa thử |
| 7 | Lặp 1–3 khi B phát hotspot, A vào hotspot | Như 1–3 | chưa thử |
| 8 | A thoát hẳn app rồi mở lại | A làm máy chủ lại, B tự nối lại | chưa thử |

## Lỗi thường gặp

| Hiện tượng | Cách xử lý |
|---|---|
| Gradle báo lỗi phiên bản Java | Android Studio › Settings › Build Tools › Gradle › **Gradle JDK** chọn JDK 17 trở lên |
| App báo không tìm thấy máy chủ | Kiểm tra cùng Wi-Fi, tường lửa Windows, hoặc nhập thẳng `ws://<IP>:8765` |
| Vào được sự kiện nhưng không nghe tiếng | Kiểm tra quyền Micro; nếu khác mạng thì kiểm tra biến `TURN_USERNAME` / `TURN_CREDENTIAL` |
| Lần đầu kết nối đám mây rất lâu | Render đang ngủ, chờ khoảng 1 phút |
