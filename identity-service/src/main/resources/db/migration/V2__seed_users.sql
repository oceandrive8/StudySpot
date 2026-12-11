-- Пароли хешируются здесь через pgcrypto, хешей в Git нет. Пароли для демо в README.
-- id 1-4 фиксированы: на них ссылаются сиды B и D (banned.student = 4).
CREATE EXTENSION IF NOT EXISTS pgcrypto;

INSERT INTO users (id, email, full_name, password_hash, active) VALUES
    (1, 'student1@studyspot.local',       'Student One',    crypt('Student123',   gen_salt('bf', 10)), TRUE),
    (2, 'librarian1@studyspot.local',     'Librarian One',  crypt('Librarian123', gen_salt('bf', 10)), TRUE),
    (3, 'admin1@studyspot.local',         'Admin One',      crypt('Admin123',     gen_salt('bf', 10)), TRUE),
    (4, 'banned.student@studyspot.local', 'Banned Student', crypt('Banned123',    gen_salt('bf', 10)), TRUE);

INSERT INTO user_roles (user_id, role) VALUES
    (1, 'STUDENT'),
    (2, 'LIBRARIAN'),
    (3, 'ADMIN'),
    (4, 'STUDENT');

-- Новые пользователи получают id с 100.
SELECT setval(pg_get_serial_sequence('users', 'id'), 100, false);
SELECT setval(pg_get_serial_sequence('user_roles', 'id'), 100, false);
