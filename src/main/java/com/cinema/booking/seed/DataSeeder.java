package com.cinema.booking.seed;

import com.cinema.booking.catalog.entity.Cinema;
import com.cinema.booking.catalog.entity.Movie;
import com.cinema.booking.catalog.entity.Screen;
import com.cinema.booking.catalog.entity.Seat;
import com.cinema.booking.catalog.entity.Showtime;
import com.cinema.booking.catalog.enums.AgeRating;
import com.cinema.booking.catalog.enums.LanguageType;
import com.cinema.booking.catalog.enums.MovieStatus;
import com.cinema.booking.catalog.enums.SeatType;
import com.cinema.booking.catalog.enums.ShowtimeFormat;
import com.cinema.booking.catalog.enums.ShowtimeStatus;
import com.cinema.booking.catalog.repository.CinemaRepository;
import com.cinema.booking.catalog.repository.MovieRepository;
import com.cinema.booking.catalog.repository.ScreenRepository;
import com.cinema.booking.catalog.repository.SeatRepository;
import com.cinema.booking.catalog.repository.ShowtimeRepository;
import com.cinema.booking.common.util.TimeZoneUtil;
import com.cinema.booking.config.BusinessProperties;
import com.cinema.booking.promotion.entity.Promotion;
import com.cinema.booking.promotion.enums.PromotionType;
import com.cinema.booking.promotion.repository.PromotionRepository;
import com.cinema.booking.user.entity.User;
import com.cinema.booking.user.enums.UserRole;
import com.cinema.booking.user.enums.UserStatus;
import com.cinema.booking.user.repository.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Component
@Profile("!test")
@RequiredArgsConstructor
public class DataSeeder implements CommandLineRunner {

    private static final int ROWS_COUNT = 8;
    private static final int COLS_COUNT = 10;
    private static final int ROLLING_DAYS = 7;
    private static final List<LocalTime> SHOWTIME_SLOTS = List.of(
            LocalTime.of(10, 0),
            LocalTime.of(14, 0),
            LocalTime.of(18, 0),
            LocalTime.of(21, 15));
    private static final long[] BASE_PRICES = {85_000L, 95_000L, 120_000L};
    private static final ShowtimeFormat[] FORMATS = {
            ShowtimeFormat.TWO_D, ShowtimeFormat.THREE_D, ShowtimeFormat.IMAX};
    private static final LanguageType[] LANGUAGES = {LanguageType.SUBTITLED, LanguageType.DUBBED};

    private final CinemaRepository cinemaRepository;
    private final ScreenRepository screenRepository;
    private final SeatRepository seatRepository;
    private final MovieRepository movieRepository;
    private final ShowtimeRepository showtimeRepository;
    private final UserRepository userRepository;
    private final PromotionRepository promotionRepository;
    private final PasswordEncoder passwordEncoder;
    private final BusinessProperties properties;
    private final Clock clock;

    @Override
    @Transactional
    public void run(String... args) {
        if (cinemaRepository.count() > 0) {
            log.info("DataSeeder skipped: database already contains cinema seed data.");
            return;
        }

        Instant now = Instant.now(clock);
        LocalDate todayVn = TimeZoneUtil.toVietnamDate(now);

        List<Cinema> cinemas = seedCinemas();
        List<Screen> screens = seedScreensAndSeats(cinemas);
        List<Movie> movies = seedMovies(todayVn);
        int showtimeCount = seedShowtimes(screens, movies, todayVn);
        seedUsers(cinemas, now);
        seedPromotions(now);

        log.info(
                "DataSeeder completed: cinemas={}, screens={}, movies={}, showtimes={}, users=4, promotions=2",
                cinemas.size(),
                screens.size(),
                movies.size(),
                showtimeCount);
    }

    private List<Cinema> seedCinemas() {
        Cinema haNoi = Cinema.builder()
                .name("Cinema Star Hà Nội")
                .address("191 Bà Triệu, Hai Bà Trưng, Hà Nội")
                .city("Hà Nội")
                .phone("024-3974-1111")
                .active(true)
                .build();

        Cinema hoChiMinh = Cinema.builder()
                .name("Cinema Star TP.HCM")
                .address("72 Lê Thánh Tôn, Quận 1, TP. Hồ Chí Minh")
                .city("TP. Hồ Chí Minh")
                .phone("028-3822-2222")
                .active(true)
                .build();

        return cinemaRepository.saveAll(List.of(haNoi, hoChiMinh));
    }

    private List<Screen> seedScreensAndSeats(List<Cinema> cinemas) {
        Cinema hnCinema = cinemas.get(0);
        Cinema hcmCinema = cinemas.get(1);

        List<Screen> screens = screenRepository.saveAll(List.of(
                Screen.builder()
                        .cinema(hnCinema)
                        .name("Phòng 1 - Standard & VIP")
                        .rowsCount(ROWS_COUNT)
                        .colsCount(COLS_COUNT)
                        .totalSeats(ROWS_COUNT * COLS_COUNT)
                        .active(true)
                        .build(),
                Screen.builder()
                        .cinema(hnCinema)
                        .name("Phòng 2 - IMAX")
                        .rowsCount(ROWS_COUNT)
                        .colsCount(COLS_COUNT)
                        .totalSeats(ROWS_COUNT * COLS_COUNT)
                        .active(true)
                        .build(),
                Screen.builder()
                        .cinema(hcmCinema)
                        .name("Phòng 1 - Premium")
                        .rowsCount(ROWS_COUNT)
                        .colsCount(COLS_COUNT)
                        .totalSeats(ROWS_COUNT * COLS_COUNT)
                        .active(true)
                        .build()));

        List<Seat> allSeats = new ArrayList<>(screens.size() * ROWS_COUNT * COLS_COUNT);
        for (Screen screen : screens) {
            for (int r = 0; r < ROWS_COUNT; r++) {
                char rowChar = (char) ('A' + r);
                String rowLabel = String.valueOf(rowChar);
                SeatType seatType = resolveSeatType(rowChar);
                for (int c = 1; c <= COLS_COUNT; c++) {
                    allSeats.add(Seat.builder()
                            .screen(screen)
                            .rowLabel(rowLabel)
                            .colNumber(c)
                            .seatCode(rowLabel + c)
                            .seatType(seatType)
                            .active(true)
                            .build());
                }
            }
        }
        seatRepository.saveAll(allSeats);
        return screens;
    }

    private SeatType resolveSeatType(char rowChar) {
        if (rowChar <= 'D') {
            return SeatType.STANDARD;
        }
        if (rowChar <= 'G') {
            return SeatType.VIP;
        }
        return SeatType.COUPLE;
    }

    private List<Movie> seedMovies(LocalDate today) {
        List<Movie> movies = List.of(
                Movie.builder()
                        .title("Hành Tinh Cát: Phần Hai")
                        .description("Cuộc chiến định mệnh trên sa mạc Arrakis tiếp diễn với quy mô sử thi.")
                        .durationMinutes(155)
                        .genre("Khoa học viễn tưởng / Hành động")
                        .releaseDate(today.minusDays(20))
                        .ageRating(AgeRating.T13)
                        .status(MovieStatus.NOW_SHOWING)
                        .posterUrl("https://cdn.cinema.local/posters/dune-2.jpg")
                        .trailerUrl("https://cdn.cinema.local/trailers/dune-2.mp4")
                        .build(),
                Movie.builder()
                        .title("Kỷ Nguyên Rồng Thiêng")
                        .description("Chuyến phiêu lưu kỳ ảo của cậu bé và chú rồng huyền thoại.")
                        .durationMinutes(110)
                        .genre("Hoạt hình / Phiêu lưu")
                        .releaseDate(today.minusDays(14))
                        .ageRating(AgeRating.P)
                        .status(MovieStatus.NOW_SHOWING)
                        .posterUrl("https://cdn.cinema.local/posters/dragon-era.jpg")
                        .trailerUrl("https://cdn.cinema.local/trailers/dragon-era.mp4")
                        .build(),
                Movie.builder()
                        .title("Bí Ẩn Chuyến Tàu Đêm")
                        .description("Một thám tử phải giải mã vụ án hóc búa trước khi đoàn tàu cập bến.")
                        .durationMinutes(125)
                        .genre("Trinh thám / Giật gân")
                        .releaseDate(today.minusDays(10))
                        .ageRating(AgeRating.T16)
                        .status(MovieStatus.NOW_SHOWING)
                        .posterUrl("https://cdn.cinema.local/posters/night-train.jpg")
                        .trailerUrl("https://cdn.cinema.local/trailers/night-train.mp4")
                        .build(),
                Movie.builder()
                        .title("Mùa Hè Năm Ấy")
                        .description("Câu chuyện tình yêu tuổi trẻ trong trẻo tại thành phố biển.")
                        .durationMinutes(108)
                        .genre("Tình cảm / Tâm lý")
                        .releaseDate(today.minusDays(18))
                        .ageRating(AgeRating.T13)
                        .status(MovieStatus.NOW_SHOWING)
                        .posterUrl("https://cdn.cinema.local/posters/that-summer.jpg")
                        .trailerUrl("https://cdn.cinema.local/trailers/that-summer.mp4")
                        .build(),
                Movie.builder()
                        .title("Vùng Cấm Địa Bóng Tối")
                        .description("Nhóm thám hiểm đối mặt với thế lực siêu nhiên trong khu rừng cổ.")
                        .durationMinutes(102)
                        .genre("Kinh dị")
                        .releaseDate(today.minusDays(7))
                        .ageRating(AgeRating.T18)
                        .status(MovieStatus.NOW_SHOWING)
                        .posterUrl("https://cdn.cinema.local/posters/dark-zone.jpg")
                        .trailerUrl("https://cdn.cinema.local/trailers/dark-zone.mp4")
                        .build(),
                Movie.builder()
                        .title("Biệt Đội Tốc Độ")
                        .description("Những tay đua kiệt xuất tham gia giải đấu xuyên lục địa đầy kịch tính.")
                        .durationMinutes(132)
                        .genre("Hành động")
                        .releaseDate(today.minusDays(12))
                        .ageRating(AgeRating.T16)
                        .status(MovieStatus.NOW_SHOWING)
                        .posterUrl("https://cdn.cinema.local/posters/speed-squad.jpg")
                        .trailerUrl("https://cdn.cinema.local/trailers/speed-squad.mp4")
                        .build(),
                Movie.builder()
                        .title("Gấu Trúc Du Ký")
                        .description("Hành trình hài hước của chú gấu trúc tinh nghịch bảo vệ thung lũng.")
                        .durationMinutes(95)
                        .genre("Hoạt hình / Hài")
                        .releaseDate(today.minusDays(5))
                        .ageRating(AgeRating.K)
                        .status(MovieStatus.NOW_SHOWING)
                        .posterUrl("https://cdn.cinema.local/posters/panda-journey.jpg")
                        .trailerUrl("https://cdn.cinema.local/trailers/panda-journey.mp4")
                        .build(),
                Movie.builder()
                        .title("Bản Giao Hưởng Thời Gian")
                        .description("Nhà soạn nhạc thiên tài tìm lại cảm hứng qua những ký ức bị lãng quên.")
                        .durationMinutes(140)
                        .genre("Chính kịch / Âm nhạc")
                        .releaseDate(today.minusDays(3))
                        .ageRating(AgeRating.T13)
                        .status(MovieStatus.NOW_SHOWING)
                        .posterUrl("https://cdn.cinema.local/posters/time-symphony.jpg")
                        .trailerUrl("https://cdn.cinema.local/trailers/time-symphony.mp4")
                        .build(),
                Movie.builder()
                        .title("Chiến Binh Thiên Hà")
                        .description("Cuộc phiêu lưu ngoài không gian giải cứu hành tinh khỏi diệt vong.")
                        .durationMinutes(148)
                        .genre("Khoa học viễn tưởng / Hành động")
                        .releaseDate(today.plusDays(14))
                        .ageRating(AgeRating.T13)
                        .status(MovieStatus.COMING_SOON)
                        .posterUrl("https://cdn.cinema.local/posters/galaxy-warrior.jpg")
                        .trailerUrl("https://cdn.cinema.local/trailers/galaxy-warrior.mp4")
                        .build(),
                Movie.builder()
                        .title("Ngôi Nhà Trên Đồi Sương")
                        .description("Những bí mật gia tộc dần hé lộ trong căn biệt thự cổ giữa sương mù.")
                        .durationMinutes(115)
                        .genre("Tâm lý / Kinh dị")
                        .releaseDate(today.plusDays(21))
                        .ageRating(AgeRating.T18)
                        .status(MovieStatus.COMING_SOON)
                        .posterUrl("https://cdn.cinema.local/posters/misty-hill.jpg")
                        .trailerUrl("https://cdn.cinema.local/trailers/misty-hill.mp4")
                        .build());

        return movieRepository.saveAll(movies);
    }

    private int seedShowtimes(List<Screen> screens, List<Movie> movies, LocalDate todayVn) {
        List<Movie> nowShowingMovies = movies.stream()
                .filter(m -> m.getStatus() == MovieStatus.NOW_SHOWING)
                .toList();
        int cleanupMinutes = properties.getBusiness().getCleanupMinutes();
        List<Showtime> showtimes = new ArrayList<>();

        int movieIndex = 0;
        for (int dayOffset = 0; dayOffset < ROLLING_DAYS; dayOffset++) {
            LocalDate date = todayVn.plusDays(dayOffset);
            for (int screenIdx = 0; screenIdx < screens.size(); screenIdx++) {
                Screen screen = screens.get(screenIdx);
                for (int slotIdx = 0; slotIdx < SHOWTIME_SLOTS.size(); slotIdx++) {
                    Movie movie = nowShowingMovies.get(movieIndex % nowShowingMovies.size());
                    Instant startTime = ZonedDateTime.of(
                                    date, SHOWTIME_SLOTS.get(slotIdx), TimeZoneUtil.VIETNAM_ZONE)
                            .toInstant();
                    Instant endTime = startTime.plus(
                            (long) movie.getDurationMinutes() + cleanupMinutes, ChronoUnit.MINUTES);

                    ShowtimeFormat format = FORMATS[(screenIdx + slotIdx) % FORMATS.length];
                    LanguageType languageType = LANGUAGES[(dayOffset + slotIdx) % LANGUAGES.length];
                    long basePrice = BASE_PRICES[format.ordinal() % BASE_PRICES.length];

                    showtimes.add(Showtime.builder()
                            .movie(movie)
                            .screen(screen)
                            .startTime(startTime)
                            .endTime(endTime)
                            .basePrice(basePrice)
                            .format(format)
                            .languageType(languageType)
                            .status(ShowtimeStatus.SCHEDULED)
                            .build());
                    movieIndex++;
                }
            }
        }

        showtimeRepository.saveAll(showtimes);
        return showtimes.size();
    }

    private void seedUsers(List<Cinema> cinemas, Instant now) {
        Cinema hnCinema = cinemas.get(0);
        Cinema hcmCinema = cinemas.get(1);

        List<User> users = List.of(
                User.builder()
                        .email("admin@cinema.local")
                        .passwordHash(passwordEncoder.encode("Admin1234"))
                        .fullName("System Administrator")
                        .phone("0900000001")
                        .role(UserRole.ADMIN)
                        .status(UserStatus.ACTIVE)
                        .consentAt(now)
                        .build(),
                User.builder()
                        .email("staff.hn@cinema.local")
                        .passwordHash(passwordEncoder.encode("Staff1234"))
                        .fullName("Nhân viên Rạp Hà Nội")
                        .phone("0900000002")
                        .role(UserRole.STAFF)
                        .status(UserStatus.ACTIVE)
                        .cinema(hnCinema)
                        .consentAt(now)
                        .build(),
                User.builder()
                        .email("staff.hcm@cinema.local")
                        .passwordHash(passwordEncoder.encode("Staff1234"))
                        .fullName("Nhân viên Rạp TP.HCM")
                        .phone("0900000003")
                        .role(UserRole.STAFF)
                        .status(UserStatus.ACTIVE)
                        .cinema(hcmCinema)
                        .consentAt(now)
                        .build(),
                User.builder()
                        .email("customer@cinema.local")
                        .passwordHash(passwordEncoder.encode("Customer1234"))
                        .fullName("Nguyễn Văn Khách")
                        .phone("0900000004")
                        .role(UserRole.CUSTOMER)
                        .status(UserStatus.ACTIVE)
                        .consentAt(now)
                        .build());

        userRepository.saveAll(users);
    }

    private void seedPromotions(Instant now) {
        List<Promotion> promotions = List.of(
                Promotion.builder()
                        .code("WELCOME20")
                        .description("Giảm 20% tối đa 50.000đ cho thành viên mới")
                        .type(PromotionType.PERCENT)
                        .value(20L)
                        .maxDiscount(50_000L)
                        .minOrderAmount(0L)
                        .usageLimit(100)
                        .usedCount(0)
                        .startAt(now.minus(1, ChronoUnit.DAYS))
                        .endAt(now.plus(90, ChronoUnit.DAYS))
                        .active(true)
                        .build(),
                Promotion.builder()
                        .code("GIAM30K")
                        .description("Giảm trực tiếp 30.000đ cho đơn từ 100.000đ")
                        .type(PromotionType.FIXED)
                        .value(30_000L)
                        .maxDiscount(null)
                        .minOrderAmount(100_000L)
                        .usageLimit(100)
                        .usedCount(0)
                        .startAt(now.minus(1, ChronoUnit.DAYS))
                        .endAt(now.plus(90, ChronoUnit.DAYS))
                        .active(true)
                        .build());

        promotionRepository.saveAll(promotions);
    }
}
