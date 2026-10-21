CREATE SCHEMA IF NOT EXISTS finance;

CREATE TABLE IF NOT EXISTS finance.category (
    id UUID PRIMARY KEY,
    created_at TIMESTAMP(6) NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL,
    name VARCHAR(255) NOT NULL,
    user_id UUID NOT NULL,
    CONSTRAINT uk_category_name_user UNIQUE (name, user_id),
    CONSTRAINT fk_category_user FOREIGN KEY (user_id) REFERENCES app_auth.users(id)
);

CREATE TABLE IF NOT EXISTS finance.recurrences (
    id UUID PRIMARY KEY,
    created_at TIMESTAMP(6) NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL,
    amount NUMERIC(38, 2) NOT NULL,
    description VARCHAR(255) NOT NULL,
    type VARCHAR(255) NOT NULL,
    frequency VARCHAR(255),
    start_date DATE NOT NULL,
    last_occurence DATE NOT NULL,
    ocurrences BIGINT,
    next_occurrence DATE,
    user_id UUID NOT NULL,
    category_id UUID,
    CONSTRAINT fk_recurrences_user FOREIGN KEY (user_id) REFERENCES app_auth.users(id),
    CONSTRAINT fk_recurrences_category FOREIGN KEY (category_id) REFERENCES finance.category(id)
);

CREATE TABLE IF NOT EXISTS finance.transactions (
    id UUID PRIMARY KEY,
    created_at TIMESTAMP(6) NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL,
    amount NUMERIC(38, 2) NOT NULL,
    description VARCHAR(255) NOT NULL,
    type SMALLINT NOT NULL,
    transaction_date DATE NOT NULL,
    user_id UUID NOT NULL,
    category_id UUID,
    recurrence_id UUID,
    CONSTRAINT fk_transactions_user FOREIGN KEY (user_id) REFERENCES app_auth.users(id),
    CONSTRAINT fk_transactions_category FOREIGN KEY (category_id) REFERENCES finance.category(id),
    CONSTRAINT fk_transactions_recurrence FOREIGN KEY (recurrence_id) REFERENCES finance.recurrences(id)
);

CREATE TABLE IF NOT EXISTS finance.monthly_closings (
    id UUID PRIMARY KEY,
    created_at TIMESTAMP(6) NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL,
    user_id UUID NOT NULL,
    closing_year INTEGER NOT NULL,
    closing_month INTEGER NOT NULL,
    total_income NUMERIC(38, 2) NOT NULL,
    total_expense NUMERIC(38, 2) NOT NULL,
    monthly_net_savings NUMERIC(38, 2) NOT NULL,
    accumulated_savings NUMERIC(38, 2) NOT NULL,
    CONSTRAINT uk_monthly_closing_user_year_month UNIQUE (user_id, closing_year, closing_month),
    CONSTRAINT fk_monthly_closings_user FOREIGN KEY (user_id) REFERENCES app_auth.users(id)
);
