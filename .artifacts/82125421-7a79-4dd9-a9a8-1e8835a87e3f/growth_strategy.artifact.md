# 🚀 Chiến Lược & Đề Xuất Tính Năng Thu Hút Người Dùng Cho StuMart

Để biến **StuMart** từ một ứng dụng chợ sinh viên thông thường thành một "siêu ứng dụng" cộng đồng không thể thiếu của sinh viên các trường đại học, dưới đây là các đề xuất tính năng tăng trưởng (Growth & Engagement) thực chiến, dễ triển khai dựa trên kiến trúc sẵn có (Jetpack Compose, Supabase Realtime, PostgREST).

---

## 1. 🪙 Hệ thống Gamification: "Vịt Xu" & Điểm danh KTX
- **Cơ chế**: Sinh viên nhận "Vịt Xu" (StuMart Coins) khi:
  - Điểm danh mỗi ngày mở app.
  - Đăng bán món đồ đầu tiên trong tuần.
  - Chia sẻ bài đăng lên nhóm Facebook/Zalo của trường.
- **Đổi thưởng**: Dùng Vịt Xu để đổi lượt mở **Túi mù (Mystery Box)** miễn phí, đổi mã giảm giá ship nội khu KTX hoặc tham gia đấu giá ngược.
- **Lợi ích**: Tăng Daily Active Users (DAU) và giữ chân sinh viên mở app mỗi ngày.

---

## 2. ⚡ Săn Deal KTX & Khung Giờ Vàng "Chợ Đêm Sinh Viên"
- **Cơ chế**: Khung giờ vàng từ **20:00 - 22:00** hằng ngày là thời điểm sinh viên ở KTX rảnh rỗi nhất.
- **Tính năng**:
  - Đẩy thông báo (Push Notification) real-time qua Supabase Realtime khi có bài đăng **Flash Sale 24h** hoặc **Đồ 0đ** mới lên kệ trong bán kính 2km quanh trường.
  - Bộ đếm ngược (Countdown timer) sinh động tạo hiệu ứng "săn sale" hồi hộp.

---

## 3. 🛡️ Định Vị Điểm Giao Dịch An Toàn KTX (Safe Campus Meetup Spots)
- **Cơ chế**: Sinh viên thường ngại gặp người lạ ở nơi vắng vẻ. StuMart tích hợp sẵn danh sách các "Điểm hẹn an toàn trong trường" (VD: Sảnh thư viện trung tâm, Cổng bảo vệ KTX Khu A, Nhà văn hóa sinh viên...).
- **Tính năng**:
  - Khi chốt đơn, app gợi ý chọn điểm hẹn an toàn.
  - Nút chia sẻ trạng thái *"Tôi đang trên đường đến điểm hẹn"* giúp người mua và người bán dễ dàng tìm nhau trong khuôn viên trường rộng lớn.

---

## 4. 📚 Góc Học Tập & Tủ Sách Chuyền Tay (Study Share & Book Bank)
- **Cơ chế**: Sinh viên thay đổi môn học mỗi học kỳ và cần pass lại giáo trình cũ rất nhiều.
- **Tính năng**:
  - Chuyên mục riêng cho **Giáo trình & Tài liệu ôn thi** theo từng khoa/môn học (VD: Giải tích 1, C++, Triết học Mác-Lênin...).
  - Tính năng "Đăng ký nhận sách tặng" tự động ghép nối sinh viên năm nhất đang cần với anh chị khóa trên muốn cho tặng miễn phí.

---

## 5. 👥 Chương Trình Giới Thiệu Sinh Viên (.edu.vn Referral)
- **Cơ chế**: Xác thực tài khoản bằng email trường đại học (`@hcmut.edu.vn`, `@st.uit.edu.vn`, `@neu.edu.vn`...).
- **Tính năng**:
  - Khi giới thiệu 1 bạn cùng trường đăng ký thành công qua mã giới thiệu, cả hai nhận ngay 1 lượt **Mở Túi Mù 9K đặc quyền** hoặc huy hiệu *"Đại sứ StuMart"*.
  - Tạo hiệu ứng lan tỏa (Viral Loop) tự nhiên trong các hội nhóm sinh viên nội bộ trường.

---

## 🎯 Kế Hoạch Đề Xuất Triển Khai Nhanh:
1. **Giai đoạn 1**: Thêm hệ thống **Điểm danh nhận Vịt Xu** & **Huy hiệu sinh viên .edu.vn**.
2. **Giai đoạn 2**: Tối ưu **Thông báo Real-time Flash Sale** khung giờ vàng KTX.
3. **Giai đoạn 3**: Đẩy mạnh **Góc Tủ Sách Chuyền Tay & Đồ 0đ** để thu hút lượng truy cập tự nhiên lớn từ tân sinh viên.
