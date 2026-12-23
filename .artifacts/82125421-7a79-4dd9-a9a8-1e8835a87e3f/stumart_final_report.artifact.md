# TRƯỜNG ĐẠI HỌC CÔNG NGHỆ THÔNG TIN, ĐHQG-HCM
## KHOA MẠNG MÁY TÍNH VÀ TRUYỀN THÔNG





# BÁO CÁO ĐỒ ÁN MÔN HỌC
## PHÁT TRIỂN ỨNG DỤNG TRÊN THIẾT BỊ DI ĐỘNG

**Giảng viên hướng dẫn:** ThS. Trần Hồng Nghi
**Tên đồ án:** StuMart - Ứng dụng mua sắm dành cho sinh viên.

**Nhóm thực hiện (Nhóm 25):**
- Nguyễn Văn Phát — 24521312 — Trưởng nhóm
- Mai Đăng Khoa — 24520817 — Thành viên

**Thời gian thực hiện:** 9/2026 – 12/2026

---

## LỜI CẢM ƠN
Các thành viên nhóm 25 xin gửi lời tri ân chân thành và sâu sắc đến ThS. Trần Hồng Nghi - giảng viên đã trực tiếp hướng dẫn chúng em trong suốt quá trình thực hiện đồ án. Sự chỉ bảo tận tâm, những định hướng quý báu cùng sự động viên kịp thời của cô đã là nguồn động lực to lớn, giúp nhóm vượt qua những thử thách để hoàn thành công trình nghiên cứu này.

Đồ án lần này không chỉ giúp chúng em củng cố và mở rộng kiến thức chuyên ngành phát triển ứng dụng di động, mà còn là cơ hội quý giá để rèn luyện tinh thần hợp tác, kỹ năng giải quyết vấn đề và làm việc nhóm hiệu quả — những hành trang thiết yếu cho hành trình sắp tới.

Mặc dù đã nỗ lực hết sức, nhưng với kinh nghiệm thực tế còn non trẻ và những hạn chế khách quan, đồ án của chúng em khó có thể tránh khỏi những thiếu sót. Chúng em thành tâm mong nhận được sự góp ý, chia sẻ từ các thầy cô để bài báo cáo được hoàn thiện hơn. Nhóm 25 xin chân thành cảm ơn!

---

## MỤC LỤC
- [CHƯƠNG 1. TỔNG QUAN ĐỀ TÀI](#chương-1-tổng-quan-đề-tài)
- [CHƯƠNG 2. CƠ SỞ LÝ THUYẾT](#chương-2-cơ-sở-lý-thuyết)
- [CHƯƠNG 3. PHÂN TÍCH THIẾT KẾ HỆ THỐNG](#chương-3-phân-tích-thiết-kế-hệ-thống)
- [CHƯƠNG 4. HIỆN THỰC HỆ THỐNG](#chương-4-hiện-thực-hệ-thống)
- [CHƯƠNG 5. KIỂM THỬ HỆ THỐNG](#chương-5-kiểm-thử-hệ-thống)
- [CHƯƠNG 6. KẾT QUẢ VÀ HƯỚNG PHÁT TRIỂN](#chương-6-kết-quả-và-hướng-phát-triển)

---

<div id="chương-1-tổng-quan-đề-tài"></div>

## CHƯƠNG 1. TỔNG QUAN ĐỀ TÀI

### 1.1. Giới thiệu đề tài
Trong thời đại số hóa hiện nay, nhu cầu mua sắm, trao đổi và thanh lý đồ dùng học tập, giáo trình, đồ điện tử hay đồ dùng KTX giữa các sinh viên trong khuôn viên trường đại học diễn ra rất sôi nổi. Tuy nhiên, các giao dịch hiện nay chủ yếu mang tính tự phát trên các hội nhóm mạng xã hội (Facebook, Zalo) dẫn đến tình trạng tin đăng dễ bị trôi, thông tin người bán không được xác thực, thiếu công cụ tìm kiếm trực quan và rủi ro trong thanh toán.

Trước nhu cầu đó, **StuMart** ra đời như một ứng dụng chợ điện tử thông minh trên nền tảng Android dành riêng cho sinh viên. StuMart tập trung toàn bộ hoạt động giao dịch vào một không gian gọn nhẹ, trực quan, tích hợp các công nghệ hiện đại như Trí tuệ nhân tạo đa phương thức (Google Gemini AI Vision), tìm kiếm hình ảnh bằng vector đặc trưng HSV, thanh toán tự động qua mã VietQR, đấu giá trực tuyến thời gian thực và hệ thống nhắn tin real-time.

### 1.2. Mục tiêu đề tài
- **Về mặt ứng dụng:** Xây dựng một nền tảng thương mại điện tử khép kín dành riêng cho sinh viên, giải quyết triệt để tình trạng phân tán thông tin trên mạng xã hội, hỗ trợ tìm kiếm sản phẩm thông minh bằng AI/hình ảnh, quản lý đơn hàng minh bạch qua VietQR và kết nối trao đổi trực tiếp giữa người mua và người bán.
- **Về mặt kỹ thuật:** Vận dụng thành thạo các công nghệ phát triển di động tiên tiến bao gồm ngôn ngữ **Kotlin**, giao diện hiện đại **Jetpack Compose (Material 3)**, kiến trúc phân tầng **MVVM & Repository Pattern**, cơ chế bất đồng bộ với **Coroutines & StateFlow**, cùng hệ sinh thái đám mây **Supabase** (PostgreSQL, Realtime, Storage).

### 1.3. Công nghệ sử dụng
- **Ngôn ngữ lập trình:** Kotlin (100%).
- **Giao diện người dùng:** Jetpack Compose, Material 3, Coil Compose.
- **Kiến trúc & Quản lý trạng thái:** MVVM, Repository Pattern, Kotlin Coroutines & StateFlow.
- **Backend & Cloud Database:** Supabase (PostgreSQL, PostgREST, Storage, Realtime WebSockets).
- **Networking & AI Integration:** Ktor Client, Google Gemini Flash REST API, On-Device HSV Color Histogram & Cosine Similarity.

---

<div id="chương-2-cơ-sở-lý-thuyết"></div>

## CHƯƠNG 2. CƠ SỞ LÝ THUYẾT

### 2.1. Mô hình Client - Server và Kiến trúc phân tán
Mô hình Client - Server phân chia ứng dụng thành hai phần độc lập: Máy khách (Client - ứng dụng Android trên thiết bị di động của sinh viên) gửi yêu cầu và hiển thị giao diện, trong khi Máy chủ (Server - Supabase Cloud Backend) xử lý logic nghiệp vụ, xác thực và lưu trữ cơ sở dữ liệu.

### 2.2. Giao tiếp thời gian thực với WebSockets (Supabase Realtime)
Để hỗ trợ tính năng nhắn tin tức thời (Real-time Chat) và thông báo đơn hàng, hệ thống sử dụng giao thức WebSocket thông qua Supabase Realtime, cho phép duy trì kết nối hai chiều liên tục giữa client và server, loại bỏ độ trễ của cơ chế HTTP Polling truyền thống.

### 2.3. Lập trình bất đồng bộ (Asynchronous Programming)
Kotlin Coroutines cung cấp cơ chế lập trình bất đồng bộ nhẹ (lightweight threads), giúp thực hiện các tác vụ mạng nặng (gọi API Supabase, gọi Gemini AI) mà không làm nghẽn luồng giao diện chính (Main Thread), đảm bảo trải nghiệm 60 FPS mượt mà.

### 2.4. Trí tuệ nhân tạo đa phương thức và Tìm kiếm Vector (Multimodal AI & Vector Search)
Kết hợp giữa mô hình ngôn ngữ lớn Google Gemini Flash (xử lý hình ảnh và trích xuất ngữ nghĩa) và thuật toán toán học không gian véc-tơ (Cosine Similarity trên biểu đồ màu HSV 128 chiều) nhằm thực hiện tìm kiếm hình ảnh tương đồng chính xác cao.

---

<div id="chương-3-phân-tích-thIết-kế-hệ-thống"></div>

## CHƯƠNG 3. PHÂN TÍCH THIẾT KẾ HỆ THỐNG

### 3.1. Tổng quan kiến trúc hệ thống
Ứng dụng được thiết kế theo kiến trúc **MVVM (Model - View - ViewModel)** kết hợp **Repository Pattern**.
- **View:** Các màn hình Jetpack Compose (`HomeTab`, `ProductDetailScreen`, `ChatDetailScreen`, `OrdersScreen`, `ProfileTab`).
- **ViewModel / State:** Quản lý StateFlow và luồng dữ liệu UI.
- **Repository:** Đóng gói logic truy xuất dữ liệu từ Supabase (`PostRepository`, `ChatRepository`, `OrderRepository`, `VisualSearchRepository`, `UserPreferenceRepository`).

### 3.2. Sơ đồ Use-case tổng quan
- **Sinh viên (User):** Đăng ký/Đăng nhập, Đăng bài bán hàng (Bán thường, Flash Sale, Đấu giá, Túi mù), Tìm kiếm thông minh bằng AI/Hình ảnh, Đặt hàng thanh toán VietQR/COD, Chat real-time, Đánh giá sao người bán, Quản lý đơn hàng.
- **Quản trị viên (Admin):** Quản lý danh sách người dùng, Khóa/Mở khóa tài khoản vi phạm, Xử lý báo cáo bài đăng/người dùng.

### 3.3. Thiết kế cơ sở dữ liệu (Supabase PostgreSQL)
- **Bảng `profiles`:** Lưu thông tin sinh viên (`id`, `full_name`, `student_id`, `university`, `phone`, `bank_id`, `account_no`, `account_name`, `role`, `is_banned`).
- **Bảng `posts`:** Lưu thông tin tin đăng (`id`, `title`, `type`, `price`, `condition`, `description`, `category`, `seller_name`, `location`, `image_url`, `user_id`, `status`, `listing_type`, `original_price`, `sale_price`, `sale_end_time`, `starting_price`, `current_bid`, `auction_end_time`, `embedding`).
- **Bảng `orders`:** Lưu đơn hàng (`id`, `post_id`, `buyer_id`, `seller_id`, `amount`, `payment_method`, `status`, `created_at`).
- **Bảng `conversations` & `messages`:** Lưu lịch sử nhắn tin real-time.
- **Bảng `reviews`:** Lưu đánh giá sao (1-5 sao) và nhận xét của người mua dành cho người bán.
- **Bảng `reports`:** Lưu báo cáo vi phạm từ người dùng để Admin xử lý.

---

<div id="chương-4-hiện-thực-hệ-thống"></div>

## CHƯƠNG 4. HIỆN THỰC HỆ THỐNG

### 4.1. Giao diện Trang chủ và Gợi ý cá nhân hóa (`HomeTab.kt`)
Hiển thị lời chào sinh viên theo trường, cụm tính năng nhanh (Bento Quick Hub), bộ lọc danh mục và hệ thống **Cá nhân hóa thông minh (Intent Recommendation Engine)** tự động đẩy các sản phẩm sinh viên quan tâm lên top đầu.

### 4.2. Giao diện Tìm kiếm bằng hình ảnh AI (`AISearchDialog`)
Cho phép sinh viên chụp ảnh hoặc chọn ảnh sản phẩm từ thư viện, gọi Gemini Flash REST API phân tích nhận diện và kết hợp thuật toán so khớp vector màu sắc HSV để trả về danh sách sản phẩm khớp nhất.

### 4.3. Giao diện Đấu giá & Túi mù trực tuyến (`LiveTab.kt`)
Phiên đấu giá trực tuyến tích hợp **Đồng hồ đếm ngược Real-time** (tùy chọn 1, 2 hoặc 3 ngày) và tự động gỡ bỏ bài đăng khi hết giờ. Tính năng Túi mù (Mystery Box) mở hộp quà bí ẩn thú vị.

### 4.4. Giao diện Đơn hàng & Thanh toán VietQR (`OrdersScreen.kt`)
Hỗ trợ tạo mã VietQR thanh toán tự động, quản lý Đơn bán và Đơn mua, tích hợp tính năng **Đánh giá sao người bán** khi đơn hàng hoàn thành (`COMPLETED`).

### 4.5. Giao diện Nhắn tin Real-time và Thông báo tức thì (`ChatDetailScreen.kt`)
Hỗ trợ nhắn tin trao đổi giữa người mua và người bán theo thời gian thực kết hợp **Banner thông báo nổi bật** hiển thị ngay khi có tin nhắn mới đến.

### 4.6. Giao diện Quản trị viên (`AdminUsersScreen.kt`)
Cho phép Admin xem danh sách sinh viên, khóa/mở khóa tài khoản vi phạm và xử lý các báo cáo từ cộng đồng.

---

<div id="chương-5-kiểm-thử-hệ-thống"></div>

## CHƯƠNG 5. KIỂM THỬ HỆ THỐNG

### 5.1. Môi trường kiểm thử
- Thiết bị giả lập Android (Emulator API 34) và thiết bị điện thoại thực tế.
- Công cụ kiểm thử: Android Studio Unit Tests & UI Test Runner, Gradle Build `app:assembleDebug`.

### 5.2. Kết quả kiểm thử chức năng
| STT | Chức năng kiểm thử | Kết quả mong đợi | Kết quả thực tế | Đánh giá |
| :--- | :--- | :--- | :--- | :--- |
| 1 | Đăng nhập / Đăng ký & Persistent Session | Lưu phiên đăng nhập, khởi động mở lại vào thẳng Home | Khớp 100% | Đạt |
| 2 | Đăng bài bán hàng & 4 chế độ đặc biệt | Đăng thành công bài Bán thường, Flash Sale, Đấu giá, Túi mù | Khớp 100% | Đạt |
| 3 | Tìm kiếm AI & Hình ảnh (Visual Search) | Nhận diện sản phẩm, so khớp vector HSV và xếp hạng | Khớp 100% | Đạt |
| 4 | Thanh toán VietQR & Quản lý đơn hàng | Tạo mã VietQR động, xác nhận thanh toán, hoàn thành đơn | Khớp 100% | Đạt |
| 5 | Đấu giá đếm ngược & Tự động hết hạn | Đếm ngược real-time, tự động gỡ bài khi hết giờ | Khớp 100% | Đạt |
| 6 | Nhắn tin Real-time & Banner thông báo | Nhận tin nhắn tức thì, hiển thị banner tên và nội dung | Khớp 100% | Đạt |
| 7 | Đánh giá sao & Hiển thị uy tín | Đánh giá 1-5 sao ở đơn mua, hiện điểm trung bình trên Profile | Khớp 100% | Đạt |

---

<div id="chương-6-kết-quả-và-hướng-phát-triển"></div>

## CHƯƠNG 6. KẾT QUẢ VÀ HƯỚNG PHÁT TRIỂN

### 6.1. Kết quả đạt được
- Hoàn thành xuất sắc ứng dụng **StuMart** với đầy đủ các tính năng thương mại điện tử chuyên biệt dành cho sinh viên.
- Làm chủ công nghệ phát triển di động hiện đại: Kotlin, Jetpack Compose, Supabase Cloud Backend, Ktor Client và Trí tuệ nhân tạo (AI Vision & Vector Search).
- Giao diện thân thiện, hiệu năng mượt mà, bảo mật tốt với hệ thống phân quyền RLS.

### 6.2. Hạn chế
- Ứng dụng hiện tại tập trung phát triển trên nền tảng Android, chưa hỗ trợ phiên bản iOS.
- Cơ chế AI Visual Search phụ thuộc vào chất lượng ảnh chụp của sinh viên.

### 6.3. Hướng phát triển trong tương lai
- Phát triển phiên bản iOS sử dụng Kotlin Multiplatform (KMP) hoặc Compose Multiplatform.
- Tích hợp cổng thanh toán trực tuyến tự động (MoMo, ZaloPay API) bên cạnh VietQR chuyển khoản thủ công.
- Mở rộng hệ thống gợi ý sản phẩm bằng Deep Learning Machine Learning Kit.

---

## TÀI LIỆU THAM KHẢO
1. Android Developers Documentation. *Jetpack Compose Guidelines & Material 3 Design*. Google, 2026.
2. Supabase Official Documentation. *PostgreSQL, PostgREST, Realtime WebSockets & Storage*. Supabase Inc., 2026.
3. Google AI for Developers. *Gemini API Documentation & Multimodal Vision Models*. Google, 2026.
4. Kotlin Programming Language Documentation. *Coroutines & Flow Guide*. JetBrains, 2026.
