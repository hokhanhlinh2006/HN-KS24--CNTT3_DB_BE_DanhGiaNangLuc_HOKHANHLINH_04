# Bài làm CinemaBox – Database + Backend

Họ tên: Hồ Khánh Linh
Mã sinh viên: PTIT-HN187
Lớp: CNTT3

## Pha 1 (không dùng AI)

Tự đánh dấu phần đã xong trước mốc 1 (chỉ để GV tham khảo, không thay cho kết quả chấm):

- [x] I1  - [x] I2  - [x] I3  - [x] Endpoint GET /api/movies/{id}/showtimes
- [x] F1  - [x] F2  - [x] F3  - [x] API khách hàng (tạo, xem, danh sách, validate, lỗi)

Ghi chú (nếu có):

## Pha 2 (được dùng AI)

### Cách bạn chống bán vượt số ghế khi nhiều người đặt cùng lúc

Sử dụng câu lệnh cập nhật nguyên tử có điều kiện ở tầng DB (`UPDATE Showtime s SET s.availableSeats = s.availableSeats - :quantity WHERE s.id = :id AND s.availableSeats >= :quantity` trong `ShowtimeRepository.deductSeatsIfAvailable`) bên trong một transaction ngắn (`BookingReservationService.reserveSeatsAndCalculateTotal`). Cách này chỉ giữ khóa dòng ở mức SQL trong thời gian rất ngắn, không giữ kết nối DB trong lúc gọi `PaymentGateway.charge` (~80 ms) và đảm bảo số ghế không bao giờ bị trừ âm. Đã kiểm chứng bằng `BookingConcurrencyTest.nhieuNguoiDatCungLucKhongBanVuotSoGhe` (10 luồng đồng thời đặt mỗi luồng 2 vé cho suất còn 5 ghế: đúng 2 request thành công `201`, 8 request nhận `409 NOT_ENOUGH_SEATS`, còn lại đúng 1 ghế).

### Cách bạn hoàn tác khi thanh toán lỗi

Trong `BookingService.create`, bước gọi `PaymentGateway.charge(...)` nằm ngoài transaction DB và trước bước lưu bản ghi `Booking` (`CONFIRMED`). Nếu cổng thanh toán ném `PaymentFailedException` (hoặc lỗi runtime khi xác nhận lưu vé), khối `catch` gọi `BookingReservationService.releaseSeats(showtimeId, quantity)` để cộng hoàn lại đúng số ghế đã giữ, sau đó ném lại `PaymentFailedException` để `GlobalExceptionHandler` trả về HTTP `402 PAYMENT_FAILED` mà không tạo vé `CONFIRMED` nào. Đã kiểm chứng bằng `BookingApiTest.thanhToanLoiTraPaymentFailedVaHoanTacGhe`.

### Test bạn đã viết (tên lớp, tên test, mỗi test kiểm tra điều gì)

- `CustomerApiTest`:
  - `taoKhachHangThanhCongMacDinhStandard`: tạo khách hàng mới qua `POST /api/customers` mặc định `STANDARD` (`201`).
  - `taoKhachHangGoldThanhCong`: tạo khách hàng hạng `GOLD` (`201`).
  - `taoKhachHangEmailTrungTraConflict`: kiểm tra trùng email không phân biệt hoa thường trả `409 CONFLICT`.
  - `taoKhachHangDuLieuKhongHopLeTraBadRequest`: kiểm tra lỗi validate dữ liệu trả `400 VALIDATION_FAILED` kèm `details`.
  - `layKhachHangTheoIdThanhCong`, `layKhachHangKhongTonTaiTraNotFound`: kiểm tra `GET /api/customers/{id}` (`200` / `404`).
  - `danhSachKhachHangPhanTrangVaLocTheoHang`, `phanTrangKhongHopLeTraBadRequest`: kiểm tra phân trang, lọc `memberLevel` và tham số phân trang không hợp lệ.
- `BookingApiTest`:
  - `datVeThanhCongKhachStandard`: đặt vé thành công (`201`), tính đúng `totalAmount`, lưu `CONFIRMED` + `paymentRef`, trừ `availableSeats`.
  - `datVeThanhCongKhachGoldGiam5PhanTramVaLamTronXuong`: kiểm tra giảm 5% cho khách `GOLD` và làm tròn xuống tới đồng.
  - `thieuTruongHoacSoLuongSaiTraValidationFailed`: kiểm tra thiếu trường hoặc `quantity` ngoài `[1, 5]` trả `400 VALIDATION_FAILED`.
  - `khachHangHoacSuatChieuKhongTonTaiTraNotFound`: kiểm tra khách hàng / suất chiếu không tồn tại trả `404 NOT_FOUND`.
  - `khongDuGheTraNotEnoughSeatsVaKhongDoiDuLieu`: kiểm tra thiếu ghế trả `409 NOT_ENOUGH_SEATS` và không đổi dữ liệu.
  - `thanhToanLoiTraPaymentFailedVaHoanTacGhe`: kiểm tra vượt hạn mức 1.000.000đ trả `402 PAYMENT_FAILED`, hoàn lại ghế và không lưu vé `CONFIRMED`.
- `BookingConcurrencyTest`:
  - `nhieuNguoiDatCungLucKhongBanVuotSoGhe`: 10 luồng đặt đồng thời trên suất có 5 ghế, xác minh không bán vượt số ghế.

### Nhật ký dùng AI

| # | Bạn hỏi AI điều gì | AI gợi ý gì | Bạn giữ / sửa / bỏ, vì sao |
|---|---|---|---|
| 1 |  |  |  |
| 2 |  |  |  |
| 3 |  |  |  |
