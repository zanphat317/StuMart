# 📄 BÁO CÁO CÔNG NGHỆ VÀ KIẾN TRÚC HỆ THỐNG — STUMART
**Đề tài:** Xây dựng ứng dụng Chợ sinh viên trực tuyến thông minh tích hợp AI và thanh toán số (StuMart)

---

## 1. TỔNG QUAN HỆ THỐNG VÀ MỤC TIÊU CÔNG NGHỆ
**StuMart** là nền tảng thương mại điện tử dành riêng cho cộng đồng sinh viên, giải quyết bài toán mua bán, trao đổi đồ dùng, giáo trình, đồ điện tử và đồ dùng KTX một cách nhanh chóng, an toàn và minh bạch. Hệ thống được xây dựng dựa trên mô hình **Client - Server hiện đại**, ứng dụng các công nghệ tiên tiến về **Di động gốc (Native Android)**, **Điện toán đám mây (Cloud Backend as a Service)** và **Trí tuệ nhân tạo (AI & Computer Vision)**.

---

## 2. NGĂN XẾP CÔNG NGHỆ (TECH STACK)

### 2.1. Phía Máy Khách (Frontend / Client-side)
- **Ngôn ngữ lập trình:** **Kotlin** (100% cú pháp hiện đại, an toàn kiểu dữ liệu, Coroutines bất đồng bộ).
- **Giao diện người dùng (UI Framework):** **Jetpack Compose** theo chuẩn thiết kế **Material 3 (M3)**, hỗ trợ Adaptive Layout, Edge-to-Edge và các hiệu ứng chuyển động mượt mà.
- **Quản lý trạng thái (State Management):** **Kotlin StateFlow & SharedFlow** theo luồng dữ liệu một chiều (Unidirectional Data Flow).
- **Tải và Hiển thị Ảnh:** **Coil Compose** (tối ưu cache bộ nhớ, hỗ trợ ảnh mạng bất đồng bộ).

### 2.2. Phía Máy Chủ & Cơ Sở Dữ Liệu (Backend & BaaS)
- **Nền tảng Back-end as a Service (BaaS):** **Supabase** (mã nguồn mở thay thế Firebase).
- **Cơ sở dữ liệu quan hệ:** **PostgreSQL** (hỗ trợ mở rộng **pgvector** cho tìm kiếm vector ngữ nghĩa).
- **Lưu trữ tệp tin (Cloud Storage):** Supabase Storage (lưu trữ ảnh sản phẩm và ảnh đại diện người dùng).
- **Đồng bộ thời gian thực (Real-time Engine):** Supabase Realtime (WebSockets) lắng nghe thay đổi bảng `messages`, `orders`, `posts`.

### 2.3. Tích Hợp Mạng & Trí Tuệ Nhân Tạo (Networking & AI)
- **Giao tiếp HTTP Client:** **Ktor Client (Android Engine)** dùng để gọi REST API và phân tích dữ liệu JSON (`kotlinx.serialization`).
- **Thị giác máy tính & AI Multimodal:** **Google Gemini Flash REST API** (phân tích hình ảnh sản phẩm thời gian thực qua Base64).
- **Thuật toán tìm kiếm thông minh On-Device:**
  - Thuật toán **HSV Color Histogram (128 chiều)** kết hợp **Cosine Similarity** tính độ tương đồng hình ảnh ngoại tuyến.
  - **Hybrid Ranking Engine:** Kết hợp 40% điểm ngữ nghĩa văn bản AI + 60% đặc trưng hình ảnh trực quan.

---

## 3. CÁC TÍNH NĂNG CÔNG NGHỆ NỔI BẬT TRONG ĐỒ ÁN

### 3.1. Tìm Kiếm Bằng Hình Ảnh & AI (Visual Search & Hybrid Ranking)
- Cho phép sinh viên chụp ảnh hoặc chọn ảnh sản phẩm từ thư viện để tìm kiếm các món đồ tương tự trên chợ.
- Tích hợp gọi Gemini Flash REST API xử lý đa phương thức (Multimodal Vision) nhận diện tên đồ vật, danh mục và từ khóa.
- Cơ chế dự phòng thông minh (Fallback mechanism): Tự động so khớp vector màu sắc HSV 128 chiều trên thiết bị khi không có mạng hoặc API key gián đoạn.

### 3.2. Hệ Thống Thanh Toán & Đơn Hàng (VietQR & COD)
- Tạo mã **VietQR Code động** dựa trên thông tin ngân hàng của người bán và số tiền giao dịch chính xác.
- Quy trình quản lý đơn hàng khép kín: Đặt hàng (`PENDING`) ➔ Chuyển khoản xác nhận (`PAID_WAITING_CONFIRM`) ➔ Hoàn thành (`COMPLETED`) và tự động cập nhật trạng thái bài đăng thành Đã bán (`SOLD`).

### 3.3. Đấu Giá Trực Tuyến & Túi Mù (Auction & Mystery Box)
- **Đấu giá Real-time:** Cho phép người dùng chọn thời gian kết thúc (1 ngày, 2 ngày, 3 ngày), tích hợp **Đồng hồ đếm ngược Real-time** từng giây và tự động gỡ bỏ bài đăng khi hết giờ.
- **Túi mù sinh viên (Mystery Box):** Tính năng mở hộp quà bí ẩn với các phẩm cấp ngẫu nhiên tạo sự tương tác cao.

### 3.4. Hệ Thống Cá Nhân Hóa & Đề Xuất Thông Minh (Intent Recommendation Engine)
- Ghi nhận hành vi tìm kiếm và lịch sử xem sản phẩm của người dùng (lưu trữ vĩnh viễn qua `SharedPreferences`).
- Tự động tính toán điểm ưu tiên (Personalization Score) và **đẩy các sản phẩm phù hợp với sở thích/từ khóa người dùng quan tâm lên vị trí đầu tiên** trên trang chủ.
- **Thông báo ý định Real-time ("Có phải bạn đang tìm..."):** Tự động phát hiện khi có bài đăng mới khớp với từ khóa người dùng đang quan tâm để hiển thị banner gợi ý.

### 3.5. Nhắn Tin Thời Gian Thực & Thông Báo Tức Thì (Real-time Messaging & Notifications)
- Sử dụng Supabase Realtime WebSockets kết hợp Polling định kỳ 3 giây để đảm bảo **thông báo tin nhắn mới hiển thị ngay lập tức** kèm tên người gửi và nội dung tin nhắn dạng Banner nổi.
