-- 5.2 Sample data from the project document

INSERT INTO members (first_name, last_name, email, phone) VALUES
('Ана',   'Петрова',  'ana@example.com',   '070111222'),
('Марко', 'Стојанов', 'marko@example.com', '071222333'),
('Елена', 'Илиева',   'elena@example.com', '072333444');

INSERT INTO trainers (first_name, last_name, specialty) VALUES
('Игор',   'Трајков',  'Фитнес тренинг'),
('Марија', 'Николова', 'Пилатес');

INSERT INTO memberships (name, duration_days, price) VALUES
('Месечна',    30,  1500),
('Тримесечна', 90,  4000),
('Годишна',    365, 14000);

INSERT INTO payments (member_id, membership_id, payment_date, amount, valid_until) VALUES
(1, 1, CURRENT_DATE, 1500, CURRENT_DATE + 30),
(2, 2, CURRENT_DATE, 4000, CURRENT_DATE + 90),
(3, 1, CURRENT_DATE, 1500, CURRENT_DATE + 30);
