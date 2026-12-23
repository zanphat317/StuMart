# 📊 BỘ SLIDE THUYẾT TRÌNH BẢO VỆ ĐỒ ÁN MÔN HỌC
**Đề tài:** StuMart - Ứng dụng mua sắm & Chợ sinh viên thông minh
**Giảng viên hướng dẫn:** ThS. Trần Hồng Nghi
**Nhóm thực hiện:** Nhóm 25 (Nguyễn Văn Phát, Mai Đăng Khoa)

---

## SLIDE 1: TRANG BÌA (TITLE SLIDE)
- **Tiêu đề lớn:** STUMART — NỀN TẢNG CHỢ SINH VIÊN THÔNG MINH
- **Phụ đề:** Ứng dụng di động mua sắm, đấu giá và trao đổi dành riêng cho sinh viên tích hợp Trí tuệ nhân tạo (AI).
- **Thông tin nhóm:**
  - GVHD: ThS. Trần Hồng Nghi
  - Nhóm thực hiện: Nhóm 25
  - Thành viên: Nguyễn Văn Phát (Trưởng nhóm) & Mai Đăng Khoa (Thành viên)
- **Hình ảnh gợi ý:** Logo con vịt StuMart kết hợp mockup ứng dụng trên điện thoại.

---

## SLIDE 2: ĐẶT VẤN ĐỀ & LÝ DO CHỌN ĐỀ TÀI
- **Thực trạng:**
  - Nhu cầu mua bán, trao đổi giáo trình, đồ dùng học tập, đồ KTX của sinh viên rất lớn.
  - Các giao dịch hiện nay chủ yếu phân tán trên các hội nhóm Facebook, Zalo: Dễ trôi bài, không xác thực được danh tính người bán, thiếu công cụ tìm kiếm trực quan và rủi ro trong thanh toán.
- **Giải pháp — StuMart:**
  - Xây dựng một ứng dụng di động tập trung, chuyên biệt cho môi trường đại học.
  - Giao dịch an toàn, minh bạch, kết nối nhanh chóng giữa sinh viên trong trường.

---

## SLIDE 3: MỤC TIÊU & PHẠM VI ĐỀ TÀI
- **Mục tiêu ứng dụng:**
  - Tạo ra một không gian chợ điện tử khép kín, tiện lợi, loại bỏ sự rườm rà của mạng xã hội.
  - Tích hợp công nghệ hiện đại: Tìm kiếm hình ảnh bằng AI, thanh toán VietQR động, đấu giá thời gian thực và chat real-time.
- **Mục tiêu kỹ thuật:**
  - Vận dụng thành thạo lập trình Android native với Kotlin, Jetpack Compose (Material 3).
  - Xây dựng hệ thống Cloud Backend mạnh mẽ với Supabase (PostgreSQL, Realtime, Storage).

---

## SLIDE 4: KIẾN TRÚC HỆ THỐNG & CÔNG NGHỆ SỬ DỤNG
- **Mô hình kiến trúc:** Client - Server, chuẩn thiết kế **MVVM (Model - View - ViewModel)** kết hợp **Repository Pattern**.
- **Ngăn xếp công nghệ (Tech Stack):**
  - **Frontend:** Kotlin, Jetpack Compose, Material 3, Coil Compose.
  - **Backend & Database:** Supabase (PostgreSQL, PostgREST, Cloud Storage, Realtime WebSockets).
  - **AI & Networking:** Ktor Client, Google Gemini Flash REST API, On-Device HSV Color Histogram & Cosine Similarity.

---

## SLIDE 5: TÍNH NĂNG CỐT LÕI 1 — TÌM KIẾM HÌNH ẢNH BẰNG AI (VISUAL SEARCH)
- **Vấn đề giải quyết:** Sinh viên có một món đồ cũ nhưng không biết gọi tên chính xác là gì để tìm kiếm trên chợ.
- **Giải pháp công nghệ:**
  - Chụp ảnh món đồ trực tiếp trên app.
  - **Google Gemini Flash AI** phân tích đa phương thức (Multimodal Vision) nhận diện tên sản phẩm, danh mục và từ khóa.
  - **Hybrid Ranking Engine:** Kết hợp 40% ngữ nghĩa văn bản AI + 60% so khớp vector màu sắc HSV 128 chiều trên thiết bị.
  - Tự động đẩy sản phẩm có ngoại hình giống nhất lên top đầu.

---

## SLIDE 6: TÍNH NĂNG CỐT LÕI 2 — ĐẤU GIÁ TRỰC TUYẾN & TÚI MÙ (LIVE & AUCTION)
- **Đấu giá Real-time:**
  - Cho phép người bán thiết lập thời gian kết thúc (1 ngày, 2 ngày hoặc 3 ngày).
  - **Đồng hồ đếm ngược Real-time** chạy từng giây trên từng phiên đấu giá.
  - Tự động gỡ bỏ bài đăng khỏi quầy khi hết giờ (`auctionEndTime`).
- **Túi mù sinh viên (Mystery Box):**
  - Trải nghiệm mở hộp quà bí ẩn với các phẩm cấp ngẫu nhiên tạo sự tương tác cao cho sinh viên.

---

## SLIDE 7: TÍNH NĂNG CỐT LÕI 3 — THANH TOÁN VIETQR & QUẢN LÝ ĐƠN HÀNG
- **Thanh toán VietQR động:**
  - Tự động sinh mã VietQR dựa trên thông tin ngân hàng của người bán và số tiền giao dịch chính xác.
- **Quy trình đơn hàng khép kín:**
  - Đặt đơn (`PENDING`) ➔ Chuyển khoản xác nhận (`PAID_WAITING_CONFIRM`) ➔ Hoàn thành (`COMPLETED`).
  - Tự động cập nhật trạng thái bài đăng thành Đã bán (`SOLD`).
  - **Hệ thống Đánh giá sao (1-5 sao):** Người mua đánh giá người bán ở mục Đơn mua, điểm trung bình hiển thị trực quan ở trang cá nhân và màn hình chat.

---

## SLIDE 8: TÍNH NĂNG CỐT LÕI 4 — NHẮN TIN REAL-TIME & CÁ NHÂN HÓA THÔNG MINH
- **Nhắn tin Real-time & Banner thông báo tức thì:**
  - Sử dụng Supabase Realtime WebSockets kết hợp Polling định kỳ 3 giây đảm bảo nhận tin nhắn tức thì 100%.
  - Hiển thị **Banner thông báo nổi** (Tên người gửi + Nội dung tin nhắn) ngay khi có tin nhắn mới đến.
- **Gợi ý cá nhân hóa (Intent Recommendation):**
  - Ghi nhận lịch sử tìm kiếm và xem hàng của người dùng, tự động đẩy các sản phẩm liên quan lên top đầu trang chủ và hiển thị gợi ý *"Có phải bạn đang tìm..."*.

---

## SLIDE 9: DEMO SẢN PHẨM (LIVE DEMO / VIDEO SLIDE)
- *Trình chiếu video quay màn hình thao tác thực tế trên ứng dụng:*
  1. Đăng nhập / Auto-login test.
  2. Tìm kiếm sản phẩm bằng hình ảnh AI (Visual Search).
  3. Đặt hàng thanh toán qua mã VietQR và đánh giá sao.
  4. Tham gia phiên đấu giá đếm ngược real-time.
  5. Nhắn tin chat real-time nhận banner thông báo tức thì.

---

## SLIDE 10: KẾT QUẢ ĐẠT ĐƯỢC & ĐÁNH GIÁ
- **Kết quả:**
  - Hoàn thành 100% các chức năng cốt lõi của một sàn thương mại điện tử sinh viên thu nhỏ.
  - Giao diện thân thiện, hiệu năng mượt mà (60 FPS), bảo mật tốt với hệ thống phân quyền Row Level Security (RLS) của Supabase.
- **Điểm sáng công nghệ:** Ứng dụng thành công Trí tuệ nhân tạo (Gemini AI & Vector Search) và Kiến trúc Real-time vào bài toán thực tế của sinh viên.

---

## SLIDE 11: HẠN CHẾ & HƯỚNG PHÁT TRIỂN
- **Hạn chế:**
  - Hiện tại ứng dụng mới tối ưu trên nền tảng Android, chưa có phiên bản iOS.
  - Phụ thuộc vào chất lượng ảnh chụp khi tìm kiếm bằng AI.
- **Hướng phát triển tương lai:**
  - Phát triển phiên bản iOS sử dụng Compose Multiplatform / KMP.
  - Tích hợp cổng thanh toán trực tuyến tự động (MoMo, ZaloPay API).
  - Mở rộng hệ thống gợi ý sản phẩm bằng Machine Learning sâu hơn.

---

## SLIDE 12: CẢM ƠN & Q&A (THANK YOU)
- **Trân trọng cảm ơn ThS. Trần Hồng Nghi và Hội đồng chấm đồ án đã lắng nghe!**
- *Nhóm 25 rất mong nhận được những nhận xét, góp ý từ thầy cô để đồ án được hoàn thiện hơn.*
- **Q&A:** Mời thầy cô và các bạn đặt câu hỏi.
