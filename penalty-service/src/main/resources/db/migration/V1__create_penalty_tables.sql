-- One account per user. user_id comes from identity-service (no FK across databases).
CREATE TABLE penalty_accounts (
                                  user_id       UUID        PRIMARY KEY,
                                  blocked_until TIMESTAMPTZ,
                                  version       BIGINT      NOT NULL DEFAULT 0,
                                  created_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- One row per penalty point. Never deleted: forgive just expires them.
CREATE TABLE penalty_records (
                                 id              BIGSERIAL   PRIMARY KEY,
                                 user_id         UUID        NOT NULL REFERENCES penalty_accounts (user_id),
                                 reservation_id  BIGINT      NOT NULL,
                                 source_event_id UUID        NOT NULL,
                                 reason          VARCHAR(30) NOT NULL,
                                 points          INTEGER     NOT NULL,
                                 created_at      TIMESTAMPTZ NOT NULL,
                                 expires_at      TIMESTAMPTZ NOT NULL,
                                 CONSTRAINT uq_penalty_records_source_event UNIQUE (source_event_id),
                                 CONSTRAINT ck_penalty_records_points CHECK (points >= 1),
                                 CONSTRAINT ck_penalty_records_expiry CHECK (expires_at > created_at)
);

CREATE INDEX idx_penalty_records_user_created   ON penalty_records (user_id, created_at DESC);
CREATE INDEX idx_penalty_records_reason_created ON penalty_records (reason, created_at DESC);

CREATE TABLE notifications (
                               id              UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
                               user_id         UUID         NOT NULL,
                               reservation_id  BIGINT,
                               source_event_id UUID,
                               type            VARCHAR(40)  NOT NULL,
                               message         VARCHAR(500) NOT NULL,
                               created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
                               read_at         TIMESTAMPTZ,
                               CONSTRAINT uq_notifications_source_event UNIQUE (source_event_id)
);

CREATE INDEX idx_notifications_user_created ON notifications (user_id, created_at DESC);