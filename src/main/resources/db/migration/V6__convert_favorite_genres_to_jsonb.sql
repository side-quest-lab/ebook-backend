ALTER TABLE users
    ALTER COLUMN favorite_genres TYPE JSONB
    USING CASE
        WHEN favorite_genres IS NULL OR favorite_genres = '' THEN '[]'::jsonb
        ELSE to_jsonb(string_to_array(favorite_genres, ','))
    END;

ALTER TABLE users
    ALTER COLUMN favorite_genres SET DEFAULT '[]'::jsonb;
