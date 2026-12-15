-- ============================================================================
-- Cinema Booking API - Initial Database Schema (Flyway V1)
-- Aligns with SRS v1.1 Sections 3, 8, and 12.3
-- Currency: BIGINT (VND) | Timestamps: TIMESTAMPTZ (UTC)
-- ============================================================================

-- 1. Cinemas
CREATE TABLE cinemas (
    id          BIGSERIAL PRIMARY KEY,
    name        VARCHAR(150) NOT NULL,
    address     VARCHAR(300) NOT NULL,
    city        VARCHAR(100) NOT NULL,
    phone       VARCHAR(20),
    is_active   BOOLEAN NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_cinemas_city ON cinemas (city) WHERE is_active = TRUE;

-- 2. Users
CREATE TABLE users (
    id            BIGSERIAL PRIMARY KEY,
    email         VARCHAR(255) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    full_name     VARCHAR(150) NOT NULL,
    phone         VARCHAR(20),
    role          VARCHAR(20) NOT NULL CHECK (role IN ('CUSTOMER', 'STAFF', 'ADMIN')),
    status        VARCHAR(20) NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'LOCKED')),
    cinema_id     BIGINT REFERENCES cinemas (id),
    consent_at    TIMESTAMPTZ NOT NULL,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE UNIQUE INDEX uq_users_email_lower ON users (LOWER(email));
CREATE INDEX idx_users_role_status ON users (role, status);

-- 3. Refresh Tokens (Rotation & family revocation)
CREATE TABLE refresh_tokens (
    id          BIGSERIAL PRIMARY KEY,
    user_id     BIGINT NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    token_hash  VARCHAR(128) NOT NULL UNIQUE,
    family_id   VARCHAR(64) NOT NULL,
    expires_at  TIMESTAMPTZ NOT NULL,
    revoked_at  TIMESTAMPTZ,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_refresh_tokens_user_id ON refresh_tokens (user_id);
CREATE INDEX idx_refresh_tokens_family_id ON refresh_tokens (family_id);

-- 4. Password Reset Tokens
CREATE TABLE password_reset_tokens (
    id          BIGSERIAL PRIMARY KEY,
    user_id     BIGINT NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    token_hash  VARCHAR(128) NOT NULL UNIQUE,
    expires_at  TIMESTAMPTZ NOT NULL,
    used_at     TIMESTAMPTZ,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_password_reset_tokens_user_id ON password_reset_tokens (user_id);

-- 5. Screens
CREATE TABLE screens (
    id          BIGSERIAL PRIMARY KEY,
    cinema_id   BIGINT NOT NULL REFERENCES cinemas (id),
    name        VARCHAR(100) NOT NULL,
    rows_count  INT NOT NULL CHECK (rows_count > 0),
    cols_count  INT NOT NULL CHECK (cols_count > 0),
    total_seats INT NOT NULL CHECK (total_seats >= 0),
    is_active   BOOLEAN NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_screens_cinema_name UNIQUE (cinema_id, name)
);

CREATE INDEX idx_screens_cinema_id ON screens (cinema_id);

-- 6. Seats
CREATE TABLE seats (
    id          BIGSERIAL PRIMARY KEY,
    screen_id   BIGINT NOT NULL REFERENCES screens (id) ON DELETE CASCADE,
    row_label   VARCHAR(10) NOT NULL,
    col_number  INT NOT NULL CHECK (col_number > 0),
    seat_code   VARCHAR(16) NOT NULL,
    seat_type   VARCHAR(20) NOT NULL DEFAULT 'STANDARD' CHECK (seat_type IN ('STANDARD', 'VIP', 'COUPLE')),
    is_active   BOOLEAN NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_seats_screen_row_col UNIQUE (screen_id, row_label, col_number),
    CONSTRAINT uq_seats_screen_code UNIQUE (screen_id, seat_code)
);

CREATE INDEX idx_seats_screen_id ON seats (screen_id);

-- 7. Movies (Soft delete via deleted_at)
CREATE TABLE movies (
    id               BIGSERIAL PRIMARY KEY,
    title            VARCHAR(255) NOT NULL,
    description      TEXT,
    duration_minutes INT NOT NULL CHECK (duration_minutes > 0),
    genre            VARCHAR(100) NOT NULL,
    release_date     DATE,
    age_rating       VARCHAR(10) NOT NULL CHECK (age_rating IN ('P', 'K', 'T13', 'T16', 'T18')),
    status           VARCHAR(20) NOT NULL CHECK (status IN ('COMING_SOON', 'NOW_SHOWING', 'ENDED')),
    poster_url       VARCHAR(500),
    trailer_url      VARCHAR(500),
    deleted_at       TIMESTAMPTZ,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at       TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_movies_status_not_deleted ON movies (status) WHERE deleted_at IS NULL;

-- 8. Showtimes
CREATE TABLE showtimes (
    id            BIGSERIAL PRIMARY KEY,
    movie_id      BIGINT NOT NULL REFERENCES movies (id),
    screen_id     BIGINT NOT NULL REFERENCES screens (id),
    start_time    TIMESTAMPTZ NOT NULL,
    end_time      TIMESTAMPTZ NOT NULL,
    base_price    BIGINT NOT NULL CHECK (base_price > 0),
    format        VARCHAR(16) NOT NULL CHECK (format IN ('2D', '3D', 'IMAX')),
    language_type VARCHAR(16) NOT NULL CHECK (language_type IN ('SUBTITLED', 'DUBBED')),
    status        VARCHAR(20) NOT NULL DEFAULT 'SCHEDULED' CHECK (status IN ('SCHEDULED', 'CANCELLED')),
    created_at    TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_showtimes_time_order CHECK (end_time > start_time)
);

CREATE INDEX idx_showtimes_screen_time
    ON showtimes (screen_id, start_time, end_time)
    WHERE status = 'SCHEDULED';
CREATE INDEX idx_showtimes_movie_start ON showtimes (movie_id, start_time);

-- 9. Promotions
CREATE TABLE promotions (
    id               BIGSERIAL PRIMARY KEY,
    code             VARCHAR(50) NOT NULL UNIQUE,
    description      VARCHAR(255),
    type             VARCHAR(16) NOT NULL CHECK (type IN ('PERCENT', 'FIXED')),
    value            BIGINT NOT NULL CHECK (value > 0),
    max_discount     BIGINT CHECK (max_discount IS NULL OR max_discount > 0),
    min_order_amount BIGINT NOT NULL DEFAULT 0 CHECK (min_order_amount >= 0),
    usage_limit      INT NOT NULL CHECK (usage_limit > 0),
    used_count       INT NOT NULL DEFAULT 0 CHECK (used_count >= 0),
    start_at         TIMESTAMPTZ NOT NULL,
    end_at           TIMESTAMPTZ NOT NULL,
    is_active        BOOLEAN NOT NULL DEFAULT TRUE,
    version          BIGINT NOT NULL DEFAULT 0,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at       TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_promotions_period CHECK (end_at > start_at),
    CONSTRAINT chk_promotions_usage CHECK (used_count <= usage_limit)
);

-- 10. Bookings
CREATE TABLE bookings (
    id                  BIGSERIAL PRIMARY KEY,
    booking_code        VARCHAR(32) NOT NULL UNIQUE,
    user_id             BIGINT NOT NULL REFERENCES users (id),
    showtime_id         BIGINT NOT NULL REFERENCES showtimes (id),
    promotion_id        BIGINT REFERENCES promotions (id),
    status              VARCHAR(32) NOT NULL CHECK (
        status IN ('PENDING', 'PAID', 'EXPIRED', 'CANCELLED', 'REFUND_REQUIRED', 'REFUNDED')
    ),
    subtotal_amount     BIGINT NOT NULL CHECK (subtotal_amount > 0),
    discount_amount     BIGINT NOT NULL DEFAULT 0 CHECK (discount_amount >= 0),
    total_amount        BIGINT NOT NULL CHECK (total_amount > 0),
    expires_at          TIMESTAMPTZ NOT NULL,
    paid_at             TIMESTAMPTZ,
    cancelled_at        TIMESTAMPTZ,
    cancellation_reason TEXT,
    version             BIGINT NOT NULL DEFAULT 0,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_bookings_user_status ON bookings (user_id, status);
CREATE INDEX idx_bookings_showtime_status ON bookings (showtime_id, status);
CREATE INDEX idx_bookings_pending_expires ON bookings (expires_at) WHERE status = 'PENDING';
CREATE INDEX idx_bookings_paid_at ON bookings (paid_at) WHERE status = 'PAID';

-- 11. Booking Seats (DB-level double-booking guard)
CREATE TABLE booking_seats (
    id          BIGSERIAL PRIMARY KEY,
    booking_id  BIGINT NOT NULL REFERENCES bookings (id) ON DELETE CASCADE,
    showtime_id BIGINT NOT NULL REFERENCES showtimes (id),
    seat_id     BIGINT NOT NULL REFERENCES seats (id),
    unit_price  BIGINT NOT NULL CHECK (unit_price > 0),
    active      BOOLEAN NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE UNIQUE INDEX uq_booking_seats_active
    ON booking_seats (showtime_id, seat_id)
    WHERE active = TRUE;
CREATE INDEX idx_booking_seats_booking_id ON booking_seats (booking_id);

-- 12. Promotion Usages
CREATE TABLE promotion_usages (
    id           BIGSERIAL PRIMARY KEY,
    promotion_id BIGINT NOT NULL REFERENCES promotions (id),
    user_id      BIGINT NOT NULL REFERENCES users (id),
    booking_id   BIGINT NOT NULL REFERENCES bookings (id),
    created_at   TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    released_at  TIMESTAMPTZ
);

CREATE UNIQUE INDEX uq_promotion_usages_active
    ON promotion_usages (promotion_id, user_id)
    WHERE released_at IS NULL;
CREATE INDEX idx_promotion_usages_booking_id ON promotion_usages (booking_id);

-- 13. Payments
CREATE TABLE payments (
    id              BIGSERIAL PRIMARY KEY,
    booking_id      BIGINT NOT NULL REFERENCES bookings (id),
    txn_ref         VARCHAR(100) NOT NULL,
    provider        VARCHAR(32) NOT NULL DEFAULT 'MOCK',
    provider_txn_id VARCHAR(100),
    amount          BIGINT NOT NULL CHECK (amount > 0),
    status          VARCHAR(32) NOT NULL CHECK (
        status IN ('INITIATED', 'SUCCESS', 'FAILED', 'MISMATCH', 'DUPLICATE')
    ),
    payment_url     VARCHAR(500),
    raw_payload     TEXT,
    paid_at         TIMESTAMPTZ,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE UNIQUE INDEX uq_payments_txn_ref ON payments (txn_ref);
CREATE INDEX idx_payments_booking_id ON payments (booking_id);
CREATE INDEX idx_payments_status_created ON payments (status, created_at);

-- 14. Refunds (Separate from payments per SRS 12.3)
CREATE TABLE refunds (
    id                   BIGSERIAL PRIMARY KEY,
    booking_id           BIGINT NOT NULL REFERENCES bookings (id),
    payment_id           BIGINT REFERENCES payments (id),
    amount               BIGINT NOT NULL CHECK (amount > 0),
    status               VARCHAR(32) NOT NULL CHECK (status IN ('INITIATED', 'SUCCESS', 'FAILED')),
    reason               TEXT NOT NULL,
    refund_txn_ref       VARCHAR(100) UNIQUE,
    initiated_by         VARCHAR(32) NOT NULL CHECK (initiated_by IN ('CUSTOMER', 'ADMIN', 'SYSTEM')),
    initiated_by_user_id BIGINT REFERENCES users (id),
    refunded_at          TIMESTAMPTZ,
    created_at           TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_refunds_booking_id ON refunds (booking_id);
CREATE INDEX idx_refunds_user_month ON refunds (initiated_by_user_id, initiated_by, created_at);

-- 15. Tickets
CREATE TABLE tickets (
    id              BIGSERIAL PRIMARY KEY,
    booking_id      BIGINT NOT NULL REFERENCES bookings (id),
    booking_seat_id BIGINT NOT NULL UNIQUE REFERENCES booking_seats (id),
    showtime_id     BIGINT NOT NULL REFERENCES showtimes (id),
    seat_id         BIGINT NOT NULL REFERENCES seats (id),
    ticket_code     VARCHAR(16) NOT NULL UNIQUE,
    qr_payload      TEXT NOT NULL,
    status          VARCHAR(20) NOT NULL DEFAULT 'VALID' CHECK (status IN ('VALID', 'USED', 'VOID')),
    checked_in_at   TIMESTAMPTZ,
    checked_in_by   BIGINT REFERENCES users (id),
    version         BIGINT NOT NULL DEFAULT 0,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_tickets_booking_id ON tickets (booking_id);
CREATE INDEX idx_tickets_showtime_id ON tickets (showtime_id);

-- 16. Check-in Logs
CREATE TABLE check_in_logs (
    id          BIGSERIAL PRIMARY KEY,
    ticket_id   BIGINT REFERENCES tickets (id),
    ticket_code VARCHAR(32) NOT NULL,
    staff_id    BIGINT NOT NULL REFERENCES users (id),
    result      VARCHAR(20) NOT NULL CHECK (result IN ('SUCCESS', 'REJECTED')),
    reason      VARCHAR(100),
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_check_in_logs_ticket_id ON check_in_logs (ticket_id);
CREATE INDEX idx_check_in_logs_staff_created ON check_in_logs (staff_id, created_at);

-- 17. Idempotency Keys
CREATE TABLE idempotency_keys (
    id              BIGSERIAL PRIMARY KEY,
    idempotency_key VARCHAR(128) NOT NULL,
    user_id         BIGINT NOT NULL REFERENCES users (id),
    endpoint        VARCHAR(150) NOT NULL,
    request_hash    VARCHAR(128) NOT NULL,
    response_status INT NOT NULL,
    response_body   TEXT NOT NULL,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_idempotency_key_user_endpoint UNIQUE (idempotency_key, user_id, endpoint)
);

-- 18. Audit Logs
CREATE TABLE audit_logs (
    id          BIGSERIAL PRIMARY KEY,
    actor_id    BIGINT NOT NULL REFERENCES users (id),
    action      VARCHAR(100) NOT NULL,
    entity_type VARCHAR(64) NOT NULL,
    entity_id   VARCHAR(64) NOT NULL,
    payload     TEXT,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_audit_logs_entity ON audit_logs (entity_type, entity_id);
CREATE INDEX idx_audit_logs_actor_created ON audit_logs (actor_id, created_at);
