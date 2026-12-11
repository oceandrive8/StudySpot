-- banned.student: 3 active points and a far-future block.
-- The user_id must equal banned.student's id in identity-service.
INSERT INTO penalty_accounts (user_id, blocked_until, version)
VALUES ('00000000-0000-0000-0000-00000000b4a2', '2099-01-01T00:00:00Z', 0);

INSERT INTO penalty_records (user_id, reservation_id, source_event_id, reason, points, created_at, expires_at)
VALUES
    ('00000000-0000-0000-0000-00000000b4a2', 1,
     '20000000-0000-0000-0000-000000000001', 'NO_SHOW', 1, '2026-12-01T10:00:00Z', '2099-01-01T00:00:00Z'),
    ('00000000-0000-0000-0000-00000000b4a2', 2,
     '20000000-0000-0000-0000-000000000002', 'NO_SHOW', 1, '2026-12-02T10:00:00Z', '2099-01-01T00:00:00Z'),
    ('00000000-0000-0000-0000-00000000b4a2', 3,
     '20000000-0000-0000-0000-000000000003', 'NO_SHOW', 1, '2026-12-03T10:00:00Z', '2099-01-01T00:00:00Z');