-- Repeatable catalog-only demo seed: 1,000 real ISBN-bearing books and 1-5 copies each.
-- Source: goodbooks-10k, pinned revision 6dd165b555a7b47b2dd36743a425776e641ff50c
-- https://github.com/zygmuntz/goodbooks-10k (CC BY-SA 4.0)
-- Requires psql and curl on the CLIENT machine, plus internet access.
-- Run after database/schema.sql from the repository root:
--   psql -h localhost -U lmsuser -d lmsdb -v ON_ERROR_STOP=1 -f data.sql
-- This script writes only categories, books, and book_copies. It deliberately
-- does not create users, members, staff, loans, or fines.

\set ON_ERROR_STOP on

BEGIN;

CREATE TEMP TABLE seed_book_source (
    book_id TEXT,
    goodreads_book_id TEXT,
    best_book_id TEXT,
    work_id TEXT,
    books_count TEXT,
    isbn TEXT,
    isbn13 TEXT,
    authors TEXT,
    original_publication_year TEXT,
    original_title TEXT,
    title TEXT,
    language_code TEXT,
    average_rating TEXT,
    ratings_count TEXT,
    work_ratings_count TEXT,
    work_text_reviews_count TEXT,
    ratings_1 TEXT,
    ratings_2 TEXT,
    ratings_3 TEXT,
    ratings_4 TEXT,
    ratings_5 TEXT,
    image_url TEXT,
    small_image_url TEXT
) ON COMMIT DROP;

CREATE TEMP TABLE seed_tag_source (
    tag_id TEXT,
    tag_name TEXT
) ON COMMIT DROP;

CREATE TEMP TABLE seed_book_tag_source (
    goodreads_book_id TEXT,
    tag_id TEXT,
    tag_count TEXT
) ON COMMIT DROP;

\copy seed_book_source FROM PROGRAM 'curl --fail --location --silent --show-error https://raw.githubusercontent.com/zygmuntz/goodbooks-10k/6dd165b555a7b47b2dd36743a425776e641ff50c/books.csv' WITH (FORMAT csv, HEADER true)
\copy seed_tag_source FROM PROGRAM 'curl --fail --location --silent --show-error https://raw.githubusercontent.com/zygmuntz/goodbooks-10k/6dd165b555a7b47b2dd36743a425776e641ff50c/tags.csv' WITH (FORMAT csv, HEADER true)
\copy seed_book_tag_source FROM PROGRAM 'curl --fail --location --silent --show-error https://raw.githubusercontent.com/zygmuntz/goodbooks-10k/6dd165b555a7b47b2dd36743a425776e641ff50c/book_tags.csv' WITH (FORMAT csv, HEADER true)

CREATE TEMP TABLE seed_category_map (
    tag_name TEXT PRIMARY KEY,
    category_name TEXT NOT NULL
) ON COMMIT DROP;

INSERT INTO seed_category_map (tag_name, category_name) VALUES
    ('adventure', 'Adventure'),
    ('biography', 'Biography'),
    ('classics', 'Classics'),
    ('children', 'Children''s Books'),
    ('comics', 'Graphic Novels'),
    ('graphic-novels', 'Graphic Novels'),
    ('fantasy', 'Fantasy'),
    ('historical-fiction', 'Historical Fiction'),
    ('history', 'History'),
    ('horror', 'Horror'),
    ('literature', 'Literary Fiction'),
    ('mystery', 'Mystery'),
    ('mystery-thriller', 'Mystery & Thriller'),
    ('non-fiction', 'Nonfiction'),
    ('philosophy', 'Philosophy'),
    ('poetry', 'Poetry'),
    ('romance', 'Romance'),
    ('science', 'Science'),
    ('science-fiction', 'Science Fiction'),
    ('short-stories', 'Short Stories'),
    ('young-adult', 'Young Adult');

-- Keep all mapped categories available, even if a future source revision
-- has no selected book whose top shelf maps to one of them.
INSERT INTO categories (name, description)
SELECT category_name,
       CASE category_name
           WHEN 'Adventure' THEN 'Adventure fiction and travel narratives.'
           WHEN 'Biography' THEN 'Biographies, memoirs, and life stories.'
           WHEN 'Classics' THEN 'Influential and widely recognized classic works.'
           WHEN 'Children''s Books' THEN 'Books primarily intended for children.'
           WHEN 'Graphic Novels' THEN 'Comics and graphic narrative collections.'
           WHEN 'Fantasy' THEN 'Fantasy fiction and imaginative worlds.'
           WHEN 'Historical Fiction' THEN 'Fiction set in a historical period.'
           WHEN 'History' THEN 'Historical nonfiction and related works.'
           WHEN 'Horror' THEN 'Horror and supernatural fiction.'
           WHEN 'Literary Fiction' THEN 'Literary fiction and general literature.'
           WHEN 'Mystery' THEN 'Mystery and detective fiction.'
           WHEN 'Mystery & Thriller' THEN 'Suspense, crime, and thriller fiction.'
           WHEN 'Nonfiction' THEN 'Nonfiction works across subject areas.'
           WHEN 'Philosophy' THEN 'Philosophy and philosophical writing.'
           WHEN 'Poetry' THEN 'Poetry and verse.'
           WHEN 'Romance' THEN 'Romance fiction.'
           WHEN 'Science' THEN 'Science and popular-science works.'
           WHEN 'Science Fiction' THEN 'Science-fiction and speculative fiction.'
           WHEN 'Short Stories' THEN 'Short-story collections.'
           WHEN 'Young Adult' THEN 'Books shelved as young-adult literature.'
       END
FROM (
    SELECT DISTINCT category_name FROM seed_category_map
    UNION SELECT 'Literary Fiction'
) AS seed_categories
ON CONFLICT (name) DO NOTHING;

-- ISBN-10 checksum: weighted digits (10 down to 1) must sum to a multiple of 11.
-- The source ISBNs are kept as text, preserving a possible terminal X.
CREATE TEMP TABLE seed_selected_books ON COMMIT DROP AS
WITH valid_rows AS (
    SELECT b.book_id::INTEGER AS source_book_id,
           b.goodreads_book_id::BIGINT AS goodreads_book_id,
           upper(btrim(b.isbn)) AS isbn,
           btrim(b.title) AS title,
           btrim(b.authors) AS author,
           CASE
               WHEN btrim(b.original_publication_year) ~ '^[0-9]+([.][0-9]+)?$'
               THEN trunc(btrim(b.original_publication_year)::NUMERIC)::INTEGER
               ELSE NULL
           END AS publication_year
    FROM seed_book_source AS b
    WHERE b.book_id ~ '^[0-9]+$'
      AND b.goodreads_book_id ~ '^[0-9]+$'
      AND b.isbn IS NOT NULL
      AND upper(btrim(b.isbn)) ~ '^[0-9]{9}[0-9X]$'
      AND b.title IS NOT NULL AND btrim(b.title) <> '' AND length(btrim(b.title)) <= 300
      AND b.authors IS NOT NULL AND btrim(b.authors) <> '' AND length(btrim(b.authors)) <= 300
      AND (
          SELECT sum((11 - digit.position) *
                     CASE substring(upper(btrim(b.isbn)) FROM digit.position FOR 1)
                         WHEN 'X' THEN 10
                         ELSE substring(upper(btrim(b.isbn)) FROM digit.position FOR 1)::INTEGER
                     END)
          FROM generate_series(1, 10) AS digit(position)
      ) % 11 = 0
), eligible_rows AS (
    SELECT *
    FROM valid_rows
    WHERE publication_year BETWEEN 1 AND 9999
), selected_rows AS (
    SELECT *
    FROM eligible_rows
    ORDER BY source_book_id
    LIMIT 1000
), tag_scores AS (
    SELECT bt.goodreads_book_id::BIGINT AS goodreads_book_id,
           category_map.category_name,
           sum(bt.tag_count::BIGINT) AS shelf_count
    FROM seed_book_tag_source AS bt
    JOIN seed_tag_source AS tag ON tag.tag_id = bt.tag_id
    JOIN seed_category_map AS category_map
      ON category_map.tag_name = lower(replace(btrim(tag.tag_name), '_', '-'))
    WHERE bt.goodreads_book_id ~ '^[0-9]+$'
      AND bt.tag_count ~ '^[0-9]+$'
    GROUP BY bt.goodreads_book_id::BIGINT, category_map.category_name
), ranked_categories AS (
    SELECT goodreads_book_id,
           category_name,
           row_number() OVER (
               PARTITION BY goodreads_book_id
               ORDER BY shelf_count DESC, category_name
           ) AS category_rank
    FROM tag_scores
)
SELECT selected.source_book_id,
       selected.goodreads_book_id,
       selected.isbn,
       selected.title,
       selected.author,
       selected.publication_year,
       coalesce(ranked.category_name, 'Literary Fiction') AS category_name,
       1 + (selected.source_book_id % 5) AS copy_count
FROM selected_rows AS selected
LEFT JOIN ranked_categories AS ranked
  ON ranked.goodreads_book_id = selected.goodreads_book_id
 AND ranked.category_rank = 1;

DO $$
DECLARE
    selected_count INTEGER;
    distinct_isbn_count INTEGER;
BEGIN
    SELECT count(*), count(DISTINCT isbn)
    INTO selected_count, distinct_isbn_count
    FROM seed_selected_books;

    IF selected_count <> 1000 OR distinct_isbn_count <> 1000 THEN
        RAISE EXCEPTION 'Expected 1,000 distinct ISBN-valid books; selected % rows and % distinct ISBNs',
            selected_count, distinct_isbn_count;
    END IF;
END;
$$;

INSERT INTO books (title, isbn, description, category_id, publication_year, author)
SELECT seeded.title,
       seeded.isbn,
       NULL,
       category.id,
       seeded.publication_year,
       seeded.author
FROM seed_selected_books AS seeded
JOIN categories AS category ON category.name = seeded.category_name
ON CONFLICT (isbn) DO UPDATE
SET title = EXCLUDED.title,
    category_id = EXCLUDED.category_id,
    publication_year = EXCLUDED.publication_year,
    author = EXCLUDED.author;

INSERT INTO book_copies (book_id, barcode, status)
SELECT book.id,
       'SEED-GB10K-' || seeded.isbn || '-' || lpad(copy_number.copy_no::TEXT, 2, '0'),
       'INCIRCULATION'
FROM seed_selected_books AS seeded
JOIN books AS book ON book.isbn = seeded.isbn
CROSS JOIN LATERAL generate_series(1, seeded.copy_count) AS copy_number(copy_no)
ON CONFLICT (barcode) DO NOTHING;

COMMIT;
