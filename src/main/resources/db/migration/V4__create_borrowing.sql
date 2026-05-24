CREATE TABLE book_copies (
    id VARCHAR(255) PRIMARY KEY,
    book_id VARCHAR(255) NOT NULL REFERENCES books(id),
    format VARCHAR(50) NOT NULL,
    copy_code VARCHAR(100) UNIQUE,
    status VARCHAR(50) DEFAULT 'available',
    location VARCHAR(100),
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

CREATE TABLE borrows (
    id VARCHAR(255) PRIMARY KEY,
    user_id VARCHAR(255) NOT NULL REFERENCES users(id),
    book_id VARCHAR(255) NOT NULL REFERENCES books(id),
    copy_id VARCHAR(255) REFERENCES book_copies(id),
    format_type VARCHAR(50) NOT NULL,
    status VARCHAR(50) NOT NULL DEFAULT 'active',
    borrowed_at TIMESTAMP NOT NULL,
    due_date TIMESTAMP NOT NULL,
    returned_at TIMESTAMP,
    qr_code_url TEXT,
    renewal_count INT DEFAULT 0,
    max_renewals INT DEFAULT 2,
    late_fee_per_day DECIMAL(10,2) DEFAULT 0.50,
    total_fee DECIMAL(10,2) DEFAULT 0,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

CREATE TABLE membership_limits (
    tier VARCHAR(50) PRIMARY KEY,
    max_physical_books INT NOT NULL,
    max_digital_books INT NOT NULL,
    max_total_borrows INT NOT NULL,
    max_renewals INT NOT NULL,
    borrow_duration_days INT NOT NULL,
    daily_late_fee DECIMAL(10,2) NOT NULL,
    max_fee_per_book DECIMAL(10,2) NOT NULL,
    replacement_fee DECIMAL(10,2) NOT NULL
);

CREATE INDEX idx_book_copies_book_id ON book_copies(book_id);
CREATE INDEX idx_book_copies_copy_code ON book_copies(copy_code);
CREATE INDEX idx_borrows_user_id ON borrows(user_id);
CREATE INDEX idx_borrows_book_id ON borrows(book_id);
CREATE INDEX idx_borrows_status ON borrows(status);

INSERT INTO membership_limits (tier, max_physical_books, max_digital_books, max_total_borrows, max_renewals, borrow_duration_days, daily_late_fee, max_fee_per_book, replacement_fee) VALUES
    ('FREE', 2, 3, 3, 1, 14, 0.50, 15.00, 25.00),
    ('PREMIUM', 5, 10, 12, 3, 21, 0.25, 10.00, 20.00),
    ('VIP', 10, 20, 25, 5, 30, 0.00, 0.00, 15.00);
