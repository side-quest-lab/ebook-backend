CREATE TABLE categories (
    id VARCHAR(255) PRIMARY KEY,
    name VARCHAR(255) NOT NULL UNIQUE,
    icon VARCHAR(255),
    book_count INT DEFAULT 0,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

CREATE TABLE books (
    id VARCHAR(255) PRIMARY KEY,
    title VARCHAR(500) NOT NULL,
    author VARCHAR(255) NOT NULL,
    cover_url TEXT,
    description TEXT,
    isbn VARCHAR(20),
    page_count INT,
    published_date DATE,
    publisher VARCHAR(255),
    language VARCHAR(10) DEFAULT 'en',
    rating DECIMAL(3,2) DEFAULT 0,
    rating_count INT DEFAULT 0,
    formats TEXT,
    status VARCHAR(50) DEFAULT 'available',
    available_copies INT DEFAULT 0,
    total_copies INT DEFAULT 0,
    pdf_url TEXT,
    audio_url TEXT,
    duration_minutes INT,
    narrator VARCHAR(255),
    shelf_location VARCHAR(100),
    summary TEXT,
    key_points TEXT,
    is_featured BOOLEAN DEFAULT false,
    is_trending BOOLEAN DEFAULT false,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

CREATE TABLE book_categories (
    book_id VARCHAR(255) REFERENCES books(id),
    category_id VARCHAR(255) REFERENCES categories(id),
    PRIMARY KEY (book_id, category_id)
);

CREATE TABLE reviews (
    id VARCHAR(255) PRIMARY KEY,
    book_id VARCHAR(255) NOT NULL REFERENCES books(id),
    user_id VARCHAR(255) NOT NULL REFERENCES users(id),
    user_name VARCHAR(255) NOT NULL,
    user_avatar_url TEXT,
    rating INT NOT NULL CHECK (rating BETWEEN 1 AND 5),
    content TEXT,
    helpful_count INT DEFAULT 0,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

CREATE TABLE banners (
    id VARCHAR(255) PRIMARY KEY,
    title VARCHAR(255) NOT NULL,
    subtitle TEXT,
    image_url TEXT NOT NULL,
    book_id VARCHAR(255) REFERENCES books(id),
    action_url TEXT,
    display_order INT DEFAULT 0,
    is_active BOOLEAN DEFAULT true,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

CREATE INDEX idx_books_status ON books(status);
CREATE INDEX idx_books_is_featured ON books(is_featured);
CREATE INDEX idx_books_is_trending ON books(is_trending);
CREATE INDEX idx_reviews_book_id ON reviews(book_id);
CREATE INDEX idx_reviews_user_id ON reviews(user_id);
CREATE INDEX idx_banners_is_active ON banners(is_active);
