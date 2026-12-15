package com.cinema.booking.auth.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank(message = "Email không được để trống")
        @Email(message = "Email không đúng định dạng")
        String email,

        @NotBlank(message = "Mật khẩu không được để trống")
        @Size(min = 8, max = 100, message = "Mật khẩu tối thiểu 8 ký tự")
        @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).+$", message = "Mật khẩu phải chứa cả chữ và số")
        String password,

        @NotBlank(message = "Họ tên không được để trống")
        @Size(max = 150)
        String fullName,

        @Size(max = 20)
        String phone,

        @AssertTrue(message = "Bắt buộc đồng ý chính sách xử lý dữ liệu cá nhân")
        boolean consentAccepted
) {
}
