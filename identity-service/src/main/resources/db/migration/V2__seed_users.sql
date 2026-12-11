-- Passwords are hashed with pgcrypto.
-- Demo passwords are documented in the README.

CREATE EXTENSION IF NOT EXISTS pgcrypto;

INSERT INTO users (id, email, full_name, password_hash, active) VALUES
                                                                    ('00000000-0000-0000-0000-000000000001',
                                                                     'student1@studyspot.local',
                                                                     'Student One',
                                                                     crypt('Student123', gen_salt('bf', 10)), TRUE),

                                                                    ('00000000-0000-0000-0000-000000000002',
                                                                     'librarian1@studyspot.local',
                                                                     'Librarian One',
                                                                     crypt('Librarian123', gen_salt('bf', 10)), TRUE),

                                                                    ('00000000-0000-0000-0000-000000000003',
                                                                     'admin1@studyspot.local',
                                                                     'Admin One',
                                                                     crypt('Admin123', gen_salt('bf', 10)), TRUE),

                                                                    ('00000000-0000-0000-0000-00000000b4a2',
                                                                     'banned.student@studyspot.local',
                                                                     'Banned Student',
                                                                     crypt('Banned123', gen_salt('bf', 10)), TRUE);

INSERT INTO user_roles (user_id, role) VALUES
                                           ('00000000-0000-0000-0000-000000000001', 'STUDENT'),
                                           ('00000000-0000-0000-0000-000000000002', 'LIBRARIAN'),
                                           ('00000000-0000-0000-0000-000000000003', 'ADMIN'),
                                           ('00000000-0000-0000-0000-00000000b4a2', 'STUDENT');

SELECT setval(
               pg_get_serial_sequence('user_roles', 'id'),
               100,
               false
       );