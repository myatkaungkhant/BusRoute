CREATE TABLE IF NOT EXISTS accounts (
    id UUID PRIMARY KEY,
    username VARCHAR(64) NOT NULL,
    username_key VARCHAR(128) NOT NULL UNIQUE,
    age INTEGER NOT NULL CHECK (age > 0),
    sex VARCHAR(6) NOT NULL CHECK (sex IN ('male', 'female')),
    phone_number VARCHAR(32) NOT NULL,
    password_hash VARCHAR(255) NOT NULL
);

ALTER TABLE accounts ADD COLUMN IF NOT EXISTS email VARCHAR(254);
CREATE UNIQUE INDEX IF NOT EXISTS accounts_email_unique ON accounts (email);
