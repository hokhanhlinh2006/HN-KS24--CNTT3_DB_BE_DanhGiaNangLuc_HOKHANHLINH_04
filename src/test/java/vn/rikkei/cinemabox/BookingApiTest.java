package vn.rikkei.cinemabox;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.startsWith;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import vn.rikkei.cinemabox.booking.BookingRepository;
import vn.rikkei.cinemabox.movie.MovieRepository;
import vn.rikkei.cinemabox.showtime.RoomRepository;
import vn.rikkei.cinemabox.showtime.Showtime;
import vn.rikkei.cinemabox.showtime.ShowtimeRepository;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class BookingApiTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ShowtimeRepository showtimeRepository;

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private MovieRepository movieRepository;

    @Autowired
    private RoomRepository roomRepository;

    @Test
    void datVeThanhCongKhachStandard() throws Exception {
        String body = """
                { "customerId": 2, "showtimeId": 9, "quantity": 2 }
                """;

        mvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.customerId").value(2))
                .andExpect(jsonPath("$.showtimeId").value(9))
                .andExpect(jsonPath("$.quantity").value(2))
                .andExpect(jsonPath("$.totalAmount").value(160000))
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.paymentRef").value(startsWith("PAY-")))
                .andExpect(jsonPath("$.createdAt").isNotEmpty());

        Showtime updated = showtimeRepository.findById(9L).orElseThrow();
        assertEquals(98, updated.getAvailableSeats());
    }

    @Test
    void datVeThanhCongKhachGoldGiam5PhanTramVaLamTronXuong() throws Exception {
        Showtime oddPriceShowtime = new Showtime();
        oddPriceShowtime.setMovie(movieRepository.getReferenceById(1L));
        oddPriceShowtime.setRoom(roomRepository.getReferenceById(1L));
        oddPriceShowtime.setStartTime(LocalDateTime.of(2026, 12, 10, 19, 0));
        oddPriceShowtime.setPrice(75001L);
        oddPriceShowtime.setAvailableSeats(10);
        Showtime savedShowtime = showtimeRepository.saveAndFlush(oddPriceShowtime);

        String body = """
                { "customerId": 1, "showtimeId": %d, "quantity": 1 }
                """.formatted(savedShowtime.getId());

        mvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.totalAmount").value(71250))
                .andExpect(jsonPath("$.status").value("CONFIRMED"));
    }

    @Test
    void thieuTruongHoacSoLuongSaiTraValidationFailed() throws Exception {
        mvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.details[*].field", hasItem("customerId")))
                .andExpect(jsonPath("$.details[*].field", hasItem("showtimeId")))
                .andExpect(jsonPath("$.details[*].field", hasItem("quantity")));

        mvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "customerId": 2, "showtimeId": 9, "quantity": 0 }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"));

        mvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "customerId": 2, "showtimeId": 9, "quantity": 6 }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"));
    }

    @Test
    void khachHangHoacSuatChieuKhongTonTaiTraNotFound() throws Exception {
        mvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "customerId": 9999, "showtimeId": 9, "quantity": 1 }
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));

        mvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "customerId": 2, "showtimeId": 9999, "quantity": 1 }
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));
    }

    @Test
    void khongDuGheTraNotEnoughSeatsVaKhongDoiDuLieu() throws Exception {
        long bookingsBefore = bookingRepository.count();

        mvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "customerId": 2, "showtimeId": 10, "quantity": 1 }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("NOT_ENOUGH_SEATS"));

        Showtime showtime = showtimeRepository.findById(10L).orElseThrow();
        assertEquals(0, showtime.getAvailableSeats());
        assertEquals(bookingsBefore, bookingRepository.count());
    }

    @Test
    void thanhToanLoiTraPaymentFailedVaHoanTacGhe() throws Exception {
        long confirmedBefore = bookingRepository.findAll().stream()
                .filter(b -> "CONFIRMED".equals(b.getStatus()))
                .count();

        // Suất 14 có giá 250.000, đặt 5 vé = 1.250.000 > 1.000.000 -> FakePaymentGateway từ chối
        mvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "customerId": 2, "showtimeId": 14, "quantity": 5 }
                                """))
                .andExpect(status().isPaymentRequired())
                .andExpect(jsonPath("$.status").value(402))
                .andExpect(jsonPath("$.error").value("PAYMENT_FAILED"));

        Showtime showtime = showtimeRepository.findById(14L).orElseThrow();
        assertEquals(40, showtime.getAvailableSeats());

        long confirmedAfter = bookingRepository.findAll().stream()
                .filter(b -> "CONFIRMED".equals(b.getStatus()))
                .count();
        assertEquals(confirmedBefore, confirmedAfter);
    }
}
