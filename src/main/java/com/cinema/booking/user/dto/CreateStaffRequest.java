package com.cinema.booking.user.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateStaffRequest(
        @NotBlank @Email String email,

        @NotBlank
        @Size(min = 8, max = 100)
        @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).+$", message = "Mật khẩu phải chứa cả chữ và số")
        String password,

        @NotBlank @Size(max = 150) String fullName,

        @Size(max = 20) String phone,

        @NotNull(message = "Nhân viên bắt buộc thuộc một rạp chiếu")
        Long cinemaId
) {
}
