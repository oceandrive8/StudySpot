-- One account per user. The id is the userId from identity-service (no FK across databases).
CREATE TABLE penalty_accounts (
                                  user_id       UUID        PRIMARY KEY,
                                  blocked_until TIMESTAMPTZ,                       -- NULL = never blocked
                                  version       BIGINT      NOT NULL DEFAULT 0,    -- optimistic locking (@Version)
                                  created_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- One row per penalty point. Records are never deleted (forgive just expires them).
CREATE TABLE penalty_records (
                                 id              BIGSERIAL   PRIMARY KEY,
                                 user_id         UUID        NOT NULL REFERENCES penalty_accounts (user_id),
                                 reservation_id  UUID        NOT NULL,
                                 source_event_id UUID        NOT NULL,            -- eventId of ReservationNoShow
                                 reason          VARCHAR(30) NOT NULL,
                                 points          INTEGER     NOT NULL,
                                 created_at      TIMESTAMPTZ NOT NULL,
                                 expires_at      TIMESTAMPTZ NOT NULL,
                                 CONSTRAINT uq_penalty_records_source_event UNIQUE (source_event_id),  -- idempotency in the DB
                                 CONSTRAINT ck_penalty_records_points CHECK (points >= 1),
                                 CONSTRAINT ck_penalty_records_expiry CHECK (expires_at > created_at)
);

-- Supports GET /penalties/records (filter by user, date range, reason) and loading an account's records
CREATE INDEX idx_penalty_records_user_created   ON penalty_records (user_id, created_at DESC);
CREATE INDEX idx_penalty_records_reason_created ON penalty_records (reason, created_at DESC);

-- Notification log for students.
CREATE TABLE notifications (
                               id              UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
                               user_id         UUID         NOT NULL,
                               reservation_id  UUID,
                               source_event_id UUID,                            -- event that caused it, so a replay adds nothing
                               type            VARCHAR(40)  NOT NULL,
                               message         VARCHAR(500) NOT NULL,
                               created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
                               read_at         TIMESTAMPTZ,                     -- NULL = unread
                               CONSTRAINT uq_notifications_source_event UNIQUE (source_event_id)
);

CREATE INDEX idx_notifications_user_created ON notifications (user_id, created_at DESC);