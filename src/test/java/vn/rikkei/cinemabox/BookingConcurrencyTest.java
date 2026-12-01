package vn.rikkei.cinemabox;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import vn.rikkei.cinemabox.booking.Booking;
import vn.rikkei.cinemabox.booking.BookingRepository;
import vn.rikkei.cinemabox.movie.MovieRepository;
import vn.rikkei.cinemabox.showtime.RoomRepository;
import vn.rikkei.cinemabox.showtime.Showtime;
import vn.rikkei.cinemabox.showtime.ShowtimeRepository;

@SpringBootTest
@AutoConfigureMockMvc
class BookingConcurrencyTest {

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
    void nhieuNguoiDatCungLucKhongBanVuotSoGhe() throws Exception {
        Showtime tempShowtime = new Showtime();
        tempShowtime.setMovie(movieRepository.getReferenceById(1L));
        tempShowtime.setRoom(roomRepository.getReferenceById(1L));
        tempShowtime.setStartTime(LocalDateTime.of(2026, 12, 12, 20, 0));
        tempShowtime.setPrice(100_000L);
        tempShowtime.setAvailableSeats(5);
        Long showtimeId = showtimeRepository.saveAndFlush(tempShowtime).getId();

        int threads = 10;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);

        try {
            List<Callable<Integer>> tasks = new ArrayList<>();
            String payload = """
                    { "customerId": 2, "showtimeId": %d, "quantity": 2 }
                    """.formatted(showtimeId);

            for (int i = 0; i < threads; i++) {
                tasks.add(() -> {
                    ready.countDown();
                    start.await(5, TimeUnit.SECONDS);
                    MvcResult result = mvc.perform(post("/api/bookings")
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(payload))
                            .andReturn();
                    return result.getResponse().getStatus();
                });
            }

            List<Future<Integer>> futures = new ArrayList<>();
            for (Callable<Integer> task : tasks) {
                futures.add(pool.submit(task));
            }

            ready.await(5, TimeUnit.SECONDS);
            start.countDown();

            int createdCount = 0;
            int conflictCount = 0;
            for (Future<Integer> future : futures) {
                int status = future.get(15, TimeUnit.SECONDS);
                if (status == 201) {
                    createdCount++;
                } else if (status == 409) {
                    conflictCount++;
                }
            }

            assertEquals(2, createdCount);
            assertEquals(8, conflictCount);

            Showtime refreshed = showtimeRepository.findById(showtimeId).orElseThrow();
            assertEquals(1, refreshed.getAvailableSeats());

            List<Booking> createdBookings = bookingRepository.findAll().stream()
                    .filter(b -> b.getShowtime().getId().equals(showtimeId) && "CONFIRMED".equals(b.getStatus()))
                    .toList();
            assertEquals(2, createdBookings.size());
            assertEquals(4, createdBookings.stream().mapToInt(Booking::getQuantity).sum());
        } finally {
            pool.shutdownNow();
            List<Booking> toDelete = bookingRepository.findAll().stream()
                    .filter(b -> b.getShowtime().getId().equals(showtimeId))
                    .toList();
            bookingRepository.deleteAll(toDelete);
            showtimeRepository.deleteById(showtimeId);
        }
    }
}
