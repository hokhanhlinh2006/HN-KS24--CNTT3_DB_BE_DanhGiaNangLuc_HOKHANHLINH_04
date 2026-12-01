package vn.rikkei.cinemabox.showtime;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ShowtimeRepository extends JpaRepository<Showtime, Long> {

    List<Showtime> findByMovie_IdOrderByStartTimeAsc(Long movieId);

    /** Trừ ghế nguyên tử ở mức SQL để tránh race condition khi nhiều request đặt cùng lúc. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE Showtime s SET s.availableSeats = s.availableSeats - :quantity "
            + "WHERE s.id = :id AND s.availableSeats >= :quantity")
    int deductSeatsIfAvailable(@Param("id") Long id, @Param("quantity") int quantity);

    /** Hoàn trả ghế đã giữ khi thanh toán thất bại hoặc lưu vé lỗi. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE Showtime s SET s.availableSeats = s.availableSeats + :quantity WHERE s.id = :id")
    int releaseSeats(@Param("id") Long id, @Param("quantity") int quantity);
}
