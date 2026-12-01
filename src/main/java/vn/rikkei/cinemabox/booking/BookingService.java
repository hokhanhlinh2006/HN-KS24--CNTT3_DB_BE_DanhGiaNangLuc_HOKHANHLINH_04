package vn.rikkei.cinemabox.booking;

import org.springframework.stereotype.Service;
import vn.rikkei.cinemabox.payment.PaymentGateway;

/** Xử lý nghiệp vụ đặt vé và điều phối thanh toán. */
@Service
public class BookingService {

    private final BookingReservationService reservationService;
    private final PaymentGateway paymentGateway;

    public BookingService(BookingReservationService reservationService, PaymentGateway paymentGateway) {
        this.reservationService = reservationService;
        this.paymentGateway = paymentGateway;
    }

    public BookingResponse create(CreateBookingRequest request) {
        long totalAmount = reservationService.reserveSeatsAndCalculateTotal(
                request.customerId(), request.showtimeId(), request.quantity());

        try {
            String paymentRef = paymentGateway.charge(request.customerId(), totalAmount);
            return reservationService.confirmBooking(
                    request.customerId(), request.showtimeId(), request.quantity(), totalAmount, paymentRef);
        } catch (RuntimeException ex) {
            reservationService.releaseSeats(request.showtimeId(), request.quantity());
            throw ex;
        }
    }
}
