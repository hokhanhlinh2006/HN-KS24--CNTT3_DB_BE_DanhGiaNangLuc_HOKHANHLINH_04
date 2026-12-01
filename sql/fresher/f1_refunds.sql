CREATE TABLE refunds (
                         id BIGINT AUTO_INCREMENT PRIMARY KEY,
                         booking_id BIGINT NOT NULL UNIQUE,
                         amount BIGINT NOT NULL CHECK (amount > 0),
                         reason VARCHAR(200) NOT NULL,
                         status VARCHAR(20) NOT NULL DEFAULT 'PENDING'
                             CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED')),
                         created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                         CONSTRAINT fk_refunds_booking
                             FOREIGN KEY (booking_id) REFERENCES bookings(id)
);