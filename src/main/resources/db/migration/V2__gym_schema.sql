-- Fitness center schema, from the project document
-- "Систем за управување со фитнес центар" (sections 5 and 6).

-- 5.1 Tables ---------------------------------------------------------------

CREATE TABLE members (
    member_id  SERIAL PRIMARY KEY,
    first_name VARCHAR(40)  NOT NULL,
    last_name  VARCHAR(40)  NOT NULL,
    email      VARCHAR(100) UNIQUE NOT NULL,
    phone      VARCHAR(20),
    join_date  DATE NOT NULL DEFAULT CURRENT_DATE
);

CREATE TABLE trainers (
    trainer_id SERIAL PRIMARY KEY,
    first_name VARCHAR(40) NOT NULL,
    last_name  VARCHAR(40) NOT NULL,
    specialty  VARCHAR(80)
);

CREATE TABLE memberships (
    membership_id SERIAL PRIMARY KEY,
    name          VARCHAR(40) NOT NULL UNIQUE,
    duration_days INTEGER NOT NULL CHECK (duration_days > 0),
    price         NUMERIC(8,2) NOT NULL CHECK (price >= 0)
);

CREATE TABLE payments (
    payment_id    SERIAL PRIMARY KEY,
    member_id     INTEGER NOT NULL REFERENCES members(member_id),
    membership_id INTEGER NOT NULL REFERENCES memberships(membership_id),
    payment_date  DATE NOT NULL DEFAULT CURRENT_DATE,
    amount        NUMERIC(8,2) NOT NULL CHECK (amount > 0),
    valid_until   DATE NOT NULL
);

-- 6.1 View: payments with member and membership details ---------------------

CREATE VIEW payment_details AS
SELECT p.payment_id, m.first_name, m.last_name,
       ms.name AS membership_name, p.payment_date,
       p.amount, p.valid_until
FROM payments p
JOIN members m      ON m.member_id = p.member_id
JOIN memberships ms ON ms.membership_id = p.membership_id;

-- 6.2 Indexes ---------------------------------------------------------------

CREATE INDEX idx_payments_date ON payments(payment_date);
-- extra: speeds up "payments of a member" and the active-member checks
CREATE INDEX idx_payments_member ON payments(member_id, valid_until);

-- 6.3 Function: does the member have a payment that is still valid? ---------

CREATE OR REPLACE FUNCTION is_member_active(p_member_id INTEGER)
RETURNS BOOLEAN
LANGUAGE SQL
AS $$
    SELECT EXISTS (
        SELECT 1
        FROM payments
        WHERE member_id = p_member_id
          AND valid_until >= CURRENT_DATE
    );
$$;

-- 6.4 Trigger: valid_until may not be before payment_date -------------------

CREATE OR REPLACE FUNCTION check_payment_dates()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
BEGIN
    IF NEW.valid_until < NEW.payment_date THEN
        RAISE EXCEPTION
            'Датумот на важност не може да биде пред датумот на уплата.';
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER trg_check_payment_dates
BEFORE INSERT OR UPDATE ON payments
FOR EACH ROW
EXECUTE FUNCTION check_payment_dates();

-- 6.6 Read-only database role (gym tables only, not the app's users table) --

DO $$
BEGIN
    IF NOT EXISTS (SELECT FROM pg_roles WHERE rolname = 'gym_readonly') THEN
        CREATE ROLE gym_readonly;
    END IF;
    EXECUTE format('GRANT CONNECT ON DATABASE %I TO gym_readonly', current_database());
END
$$;

GRANT USAGE ON SCHEMA public TO gym_readonly;
GRANT SELECT ON members, trainers, memberships, payments, payment_details TO gym_readonly;
