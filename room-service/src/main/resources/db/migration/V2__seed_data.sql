-- Demo data: 8 rooms on 3 floors. Ids 1..8 in this order (reservation-service seeds may refer to them).
-- Room 8 is inactive on purpose: booking it must be rejected.

INSERT INTO rooms (name, floor, capacity, active, open_from, open_to) VALUES
    ('Room 1.01 Quiet',         1, 2,  TRUE,  '08:00', '22:00'),  -- 1
    ('Room 1.02 Group',         1, 6,  TRUE,  '08:00', '22:00'),  -- 2
    ('Room 1.03 Media',         1, 4,  TRUE,  '09:00', '20:00'),  -- 3
    ('Room 2.01 Seminar',       2, 12, TRUE,  '08:00', '21:00'),  -- 4
    ('Room 2.02 Group',         2, 6,  TRUE,  '08:00', '22:00'),  -- 5
    ('Room 2.03 Quiet',         2, 1,  TRUE,  '07:00', '23:00'),  -- 6
    ('Room 3.01 Project Lab',   3, 8,  TRUE,  '09:00', '21:00'),  -- 7
    ('Room 3.02 (renovation)',  3, 4,  FALSE, '09:00', '18:00');  -- 8

INSERT INTO equipment (room_id, type, quantity)
SELECT r.id, e.type, e.quantity
FROM (VALUES
    ('Room 1.02 Group',        'WHITEBOARD', 1),
    ('Room 1.03 Media',        'PROJECTOR',  1),
    ('Room 1.03 Media',        'MONITOR',    2),
    ('Room 2.01 Seminar',      'PROJECTOR',  1),
    ('Room 2.01 Seminar',      'WHITEBOARD', 2),
    ('Room 2.02 Group',        'MONITOR',    1),
    ('Room 2.02 Group',        'WHITEBOARD', 1),
    ('Room 3.01 Project Lab',  'COMPUTER',   4),
    ('Room 3.01 Project Lab',  'MONITOR',    4),
    ('Room 3.01 Project Lab',  'PROJECTOR',  1),
    ('Room 3.02 (renovation)', 'WHITEBOARD', 1)
) AS e(room_name, type, quantity)
JOIN rooms r ON r.name = e.room_name;
