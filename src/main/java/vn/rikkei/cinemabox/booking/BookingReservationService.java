package vn.rikkei.cinemabox.booking;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.rikkei.cinemabox.common.NotEnoughSeatsException;
import vn.rikkei.cinemabox.common.ResourceNotFoundException;
import vn.rikkei.cinemabox.customer.Customer;
import vn.rikkei.cinemabox.customer.CustomerRepository;
import vn.rikkei.cinemabox.showtime.Showtime;
import vn.rikkei.cinemabox.showtime.ShowtimeRepository;

/**
 * Tác vụ DB ngắn cho quy trình đặt vé: giữ ghế nguyên tử, lưu vé đã xác nhận và hoàn trả ghế khi lỗi.
 * Tách riêng khỏi bước gọi PaymentGateway để không giữ kết nối/khoá DB trong lúc chờ cổng thanh toán.
 */
@Service
class BookingReservationService {

    private static final String GOLD_LEVEL = "GOLD";
    private static final String CONFIRMED_STATUS = "CONFIRMED";

    private final CustomerRepository customerRepository;
    private final ShowtimeRepository showtimeRepository;
    private final BookingRepository bookingRepository;

    BookingReservationService(CustomerRepository customerRepository,
                              ShowtimeRepository showtimeRepository,
                              BookingRepository bookingRepository) {
        this.customerRepository = customerRepository;
        this.showtimeRepository = showtimeRepository;
        this.bookingRepository = bookingRepository;
    }

    @Transactional
    public long reserveSeatsAndCalculateTotal(Long customerId, Long showtimeId, int quantity) {
        Customer customer = customerRepository.findById(customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy khách hàng id=" + customerId));
        Showtime showtime = showtimeRepository.findById(showtimeId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy suất chiếu id=" + showtimeId));

        long baseAmount = Math.multiplyExact(showtime.getPrice(), (long) quantity);
        long totalAmount = GOLD_LEVEL.equalsIgnoreCase(customer.getMemberLevel())
                ? (baseAmount * 95L) / 100L
                : baseAmount;

        int updated = showtimeRepository.deductSeatsIfAvailable(showtimeId, quantity);
        if (updated == 0) {
            throw new NotEnoughSeatsException("Suất chiếu id=" + showtimeId + " không còn đủ ghế");
        }
        return totalAmount;
    }

    @Transactional
    public BookingResponse confirmBooking(Long customerId, Long showtimeId, int quantity,
                                          long totalAmount, String paymentRef) {
        Booking booking = new Booking();
        booking.setCustomer(customerRepository.getReferenceById(customerId));
        booking.setShowtime(showtimeRepository.getReferenceById(showtimeId));
        booking.setQuantity(quantity);
        booking.setTotalAmount(totalAmount);
        booking.setStatus(CONFIRMED_STATUS);
        booking.setPaymentRef(paymentRef);

        Booking saved = bookingRepository.save(booking);
        return BookingResponse.from(saved);
    }

    @Transactional
    public void releaseSeats(Long showtimeId, int quantity) {
        showtimeRepository.releaseSeats(showtimeId, quantity);
    }
}
