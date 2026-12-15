package com.cinema.booking.common.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public enum ErrorCode {
    VALIDATION_ERROR(HttpStatus.BAD_REQUEST, "Dữ liệu không hợp lệ"),
    TOO_MANY_SEATS(HttpStatus.BAD_REQUEST, "Chọn quá số lượng ghế tối đa cho phép"),
    ORPHAN_SEAT_NOT_ALLOWED(HttpStatus.BAD_REQUEST, "Không được để trống 1 ghế lẻ trên cùng hàng"),
    PROMO_INVALID(HttpStatus.BAD_REQUEST, "Mã khuyến mãi không hợp lệ"),
    INVALID_RESET_TOKEN(HttpStatus.BAD_REQUEST, "Token đặt lại mật khẩu không hợp lệ hoặc đã hết hạn"),
    INVALID_TICKET(HttpStatus.BAD_REQUEST, "Mã vé hoặc chữ ký QR không hợp lệ"),

    INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "Email hoặc mật khẩu không đúng"),
    TOKEN_EXPIRED(HttpStatus.UNAUTHORIZED, "Token đã hết hạn hoặc bị thu hồi"),
    INVALID_WEBHOOK_SIGNATURE(HttpStatus.UNAUTHORIZED, "Chữ ký webhook không hợp lệ"),

    FORBIDDEN(HttpStatus.FORBIDDEN, "Không có quyền thực hiện thao tác này"),
    ACCOUNT_LOCKED(HttpStatus.FORBIDDEN, "Tài khoản đã bị khóa"),
    WRONG_CINEMA(HttpStatus.FORBIDDEN, "Vé không thuộc rạp quản lý của nhân viên"),

    NOT_FOUND(HttpStatus.NOT_FOUND, "Không tìm thấy tài nguyên"),

    EMAIL_ALREADY_EXISTS(HttpStatus.CONFLICT, "Email đã được đăng ký"),
    SEAT_UNAVAILABLE(HttpStatus.CONFLICT, "Một hoặc nhiều ghế đã bị giữ hoặc đã bán"),
    HOLD_EXPIRED(HttpStatus.CONFLICT, "Phiên giữ ghế đã hết hạn"),
    SHOWTIME_CLOSED(HttpStatus.CONFLICT, "Suất chiếu đã đóng bán vé"),
    TOO_MANY_PENDING_BOOKINGS(HttpStatus.CONFLICT, "Vượt quá số lượng đơn chờ thanh toán cho phép"),
    BOOKING_NOT_PAYABLE(HttpStatus.CONFLICT, "Đơn đặt vé không ở trạng thái có thể thanh toán"),
    BOOKING_NOT_CANCELLABLE(HttpStatus.CONFLICT, "Đơn đặt vé không ở trạng thái cho phép hủy"),
    CANCELLATION_WINDOW_CLOSED(HttpStatus.CONFLICT, "Đã quá thời hạn tự hủy đơn trước giờ chiếu"),
    TICKET_ALREADY_USED(HttpStatus.CONFLICT, "Không thể hủy đơn vì đã có vé check-in"),
    SHOWTIME_OVERLAP(HttpStatus.CONFLICT, "Suất chiếu bị trùng khung giờ trong cùng phòng chiếu"),
    SHOWTIME_HAS_BOOKINGS(HttpStatus.CONFLICT, "Suất chiếu đã có đơn đặt vé, không thể chỉnh sửa"),
    MOVIE_HAS_SHOWTIMES(HttpStatus.CONFLICT, "Phim đã có suất chiếu, không thể xóa hoặc kết thúc"),
    SEAT_IN_USE(HttpStatus.CONFLICT, "Ghế đang nằm trong đơn đặt vé của suất chiếu tương lai"),
    ALREADY_USED(HttpStatus.CONFLICT, "Vé đã được sử dụng"),
    TICKET_VOID(HttpStatus.CONFLICT, "Vé đã bị vô hiệu hóa"),
    OUT_OF_WINDOW(HttpStatus.CONFLICT, "Ngoài khung giờ cho phép soát vé"),
    CONFLICT(HttpStatus.CONFLICT, "Xung đột dữ liệu"),

    RATE_LIMITED(HttpStatus.TOO_MANY_REQUESTS, "Vượt quá giới hạn tần suất yêu cầu"),
    ACCOUNT_TEMP_LOCKED(HttpStatus.TOO_MANY_REQUESTS, "Tài khoản tạm khóa đăng nhập do nhập sai nhiều lần"),
    CANCEL_LIMIT_EXCEEDED(HttpStatus.TOO_MANY_REQUESTS, "Vượt quá giới hạn tự hủy đơn đã thanh toán trong tháng"),

    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "Lỗi hệ thống nội bộ"),
    PAYMENT_GATEWAY_ERROR(HttpStatus.BAD_GATEWAY, "Lỗi kết nối hoặc timeout từ cổng thanh toán");

    private final HttpStatus httpStatus;
    private final String defaultMessage;

    ErrorCode(HttpStatus httpStatus, String defaultMessage) {
        this.httpStatus = httpStatus;
        this.defaultMessage = defaultMessage;
    }
}
