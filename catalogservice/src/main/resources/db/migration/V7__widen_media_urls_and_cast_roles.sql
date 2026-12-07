-- Link ảnh dán từ Google/CDN thường dài hơn 255 ký tự: INSERT diễn viên/phim bị lỗi
-- "value too long for type character varying(255)". Nới các cột URL lên 2048.
ALTER TABLE movies ALTER COLUMN poster_url TYPE VARCHAR(2048);
ALTER TABLE movies ALTER COLUMN backdrop_url TYPE VARCHAR(2048);
ALTER TABLE movies ALTER COLUMN trailer_youtube_url TYPE VARCHAR(2048);
ALTER TABLE movie_casts ALTER COLUMN avatar_url TYPE VARCHAR(2048);

-- Enum RoleType có 9 giá trị nhưng CHECK ở V1 chỉ cho 4 (ACTOR/ACTRESS/... bị DB từ chối).
ALTER TABLE movie_casts DROP CONSTRAINT IF EXISTS movie_casts_role_type_check;
ALTER TABLE movie_casts ADD CONSTRAINT movie_casts_role_type_check CHECK (role_type IN (
    'DIRECTOR', 'LEAD', 'SUPPORTING', 'CAMEO', 'ACTOR', 'ACTRESS', 'PRODUCER', 'WRITER', 'COMPOSER'
));
