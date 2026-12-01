package vn.rikkei.cinemabox.customer;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Dữ liệu đầu vào khi tạo khách hàng mới. */
public record CreateCustomerRequest(
        @NotBlank(message = "Họ tên không được để trống")
        @Size(max = 100, message = "Họ tên tối đa 100 ký tự")
        String fullName,

        @NotBlank(message = "Email không được để trống")
        @Email(message = "Email không đúng định dạng")
        @Size(max = 150, message = "Email tối đa 150 ký tự")
        String email,

        @Size(max = 15, message = "Số điện thoại tối đa 15 ký tự")
        @Pattern(regexp = "^\\d{9,15}$", message = "Số điện thoại phải gồm 9 đến 15 chữ số")
        String phone,

        @Pattern(regexp = "^(STANDARD|GOLD)$", message = "Hạng thành viên phải là STANDARD hoặc GOLD")
        String memberLevel) {

    public CreateCustomerRequest {
        fullName = fullName == null ? null : fullName.trim();
        email = email == null ? null : email.trim().toLowerCase();
        phone = (phone == null || phone.isBlank()) ? null : phone.trim();
        memberLevel = (memberLevel == null || memberLevel.isBlank())
                ? "STANDARD"
                : memberLevel.trim().toUpperCase();
    }
}
