package vn.rikkei.cinemabox.common;

/** Ném ra khi dữ liệu bị trùng (ví dụ email đã tồn tại). GlobalExceptionHandler chuyển thành 409 CONFLICT. */
public class DuplicateResourceException extends RuntimeException {

    public DuplicateResourceException(String message) {
        super(message);
    }
}
