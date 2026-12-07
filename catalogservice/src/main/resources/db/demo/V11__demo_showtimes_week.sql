-- Dev demo only (db/demo): lịch chiếu 7 ngày cho toàn bộ 86 cụm rạp, tính từ ngày migration chạy (giờ VN).
-- Quy tắc mô phỏng cách CGV xếp lịch:
--   * Mỗi cụm rạp mỗi ngày chọn 8–16 phim (tuỳ số phòng) bằng lấy mẫu có trọng số: phim mới ra mắt và phim
--     nổi bật nhiều suất hơn, phim chiếu lại ít suất hơn. Chỉ lấy phim ACTIVE có release_date <= ngày chiếu <= end_date.
--   * Mỗi phòng chạy 2–3 phim xen kẽ; suất đầu 08:30–10:30, suất cuối bắt đầu trước 23:00,
--     giữa hai suất 15–25 phút dọn phòng, giờ bắt đầu làm tròn 5 phút. end_time = start_time + thời lượng phim.
--   * Phòng IMAX/4DX/SCREENX ưu tiên bom tấn (hành động, viễn tưởng, phiêu lưu, hoạt hình); phòng 3D chiếu bản 3D cho các thể loại đó.
--   * Giá sàn: 2D 95k, 3D 115k, SCREENX 140k, 4DX 165k, IMAX 175k; Gold Class 250k, L'amour 220k, Premium 160k, Starium 120k.
--     Cuối tuần (tối T6, T7, CN) +20k; Thứ Tư vui vẻ 75k (phòng thường); suất trước 12h −15k, sau 22h30 −10k;
--     rạp ngoài Hà Nội/TP.HCM −10k. Làm tròn 5.000đ, tối thiểu 45.000đ.
--   * Phim nước ngoài có hỗ trợ lồng tiếng: khoảng một nửa suất trước 17h chiếu bản lồng tiếng.
--   * Suất hôm nay đã bắt đầu: COMPLETED; khoảng 0,4% suất tương lai: CANCELLED (giả lập bảo trì); còn lại SCHEDULED.
DO $$
DECLARE
    v_today      date := (now() AT TIME ZONE 'Asia/Ho_Chi_Minh')::date;
    v_day        date;
    v_cinema     record;
    v_room       record;
    v_lineup     uuid[];
    v_picks      uuid[];
    v_movie      record;
    v_slot       timestamp;
    v_last_start timestamp;
    v_start_tz   timestamptz;
    v_format     text;
    v_mode       text;
    v_lang       text;
    v_sub        text;
    v_price      numeric;
    v_status     text;
    v_seats      int;
    v_premium    boolean;
    v_metro      boolean;
    v_dow        int;
    v_n          int;
    v_pick       uuid;
BEGIN
    PERFORM setseed(0.2026);

    FOR i IN 0..6 LOOP
        v_day := v_today + i;
        v_dow := EXTRACT(ISODOW FROM v_day);   -- 1 = Thứ Hai ... 7 = Chủ Nhật

        FOR v_cinema IN
            SELECT c.id, rg.name AS region, (SELECT count(*) FROM rooms r WHERE r.cinema_id = c.id AND r.status = 'ACTIVE') AS room_count
            FROM cinemas c JOIN regions rg ON rg.id = c.region_id
            WHERE coalesce(c.status, 'ACTIVE') = 'ACTIVE'
            ORDER BY c.id
        LOOP
            CONTINUE WHEN v_cinema.room_count = 0;
            v_metro := v_cinema.region IN ('Hà Nội', 'Hồ Chí Minh');
            v_n := LEAST(16, 7 + v_cinema.room_count::int);

            -- Lineup của cụm rạp trong ngày: lấy mẫu không lặp, trọng số (Efraimidis–Spirakis).
            SELECT array_agg(id) INTO v_lineup FROM (
                SELECT m.id
                FROM movies m
                WHERE m.status = 'ACTIVE'
                  AND m.release_date <= v_day
                  AND (m.end_date IS NULL OR m.end_date >= v_day)
                ORDER BY -ln(greatest(random(), 1e-9)) / (
                    CASE
                        WHEN m.end_date = DATE '2027-02-28' AND m.release_date < v_today - 60 THEN 0.55       -- chiếu lại
                        WHEN v_day - m.release_date <= 10 THEN 6.0
                        WHEN v_day - m.release_date <= 24 THEN 4.5
                        WHEN v_day - m.release_date <= 40 THEN 3.0
                        ELSE 1.5
                    END * CASE WHEN m.is_featured THEN 1.6 ELSE 1.0 END
                )
                LIMIT v_n
            ) t;
            CONTINUE WHEN v_lineup IS NULL;

            FOR v_room IN
                SELECT r.id, r.name, r.format,
                       (SELECT count(*) FROM seats s WHERE s.room_id = r.id AND s.is_active) AS seats
                FROM rooms r
                WHERE r.cinema_id = v_cinema.id AND r.status = 'ACTIVE'
                ORDER BY r.name
            LOOP
                v_seats := v_room.seats;
                CONTINUE WHEN v_seats = 0;
                v_premium := v_room.format IN ('IMAX', '4DX', 'SCREENX');

                -- Mỗi phòng chạy 2–3 phim trong lineup; phòng định dạng đặc biệt ưu tiên bom tấn.
                SELECT array_agg(id) INTO v_picks FROM (
                    SELECT m.id
                    FROM movies m
                    WHERE m.id = ANY (v_lineup)
                    ORDER BY -ln(greatest(random(), 1e-9)) / (
                        CASE WHEN v_premium THEN
                            CASE WHEN EXISTS (SELECT 1 FROM movie_genres g WHERE g.movie_id = m.id AND g.genre_id IN (1, 2, 4, 7))
                                      AND m.country <> 'Việt Nam' THEN 4.0 ELSE 0.15 END
                        ELSE 1.0 END
                        * CASE WHEN m.end_date = DATE '2027-02-28' AND m.release_date < v_today - 60 THEN 0.6 ELSE 1.0 END
                    )
                    LIMIT 2 + (random() < 0.45)::int
                ) t;

                v_slot := v_day + time '08:30' + make_interval(mins => (floor(random() * 25) * 5)::int);
                v_last_start := v_day + time '23:00';

                WHILE v_slot <= v_last_start LOOP
                    v_pick := v_picks[1 + floor(random() * array_length(v_picks, 1))::int];
                    SELECT m.id, m.duration_minutes, m.language, m.subtitle, m.supported_modes, m.country,
                           EXISTS (SELECT 1 FROM movie_genres g WHERE g.movie_id = m.id AND g.genre_id IN (1, 2, 4, 7)) AS spectacle
                    INTO v_movie
                    FROM movies m
                    WHERE m.id = v_pick;

                    -- Định dạng suất chiếu theo phòng.
                    v_format := CASE
                        WHEN v_room.format = '3D' THEN CASE WHEN v_movie.spectacle THEN '3D' ELSE '2D' END
                        ELSE v_room.format
                    END;

                    -- Lồng tiếng cho phim nước ngoài có hỗ trợ, chủ yếu suất ban ngày.
                    IF v_movie.supported_modes LIKE '%DUBBED%' AND v_slot::time < time '17:00' AND random() < 0.5 THEN
                        v_mode := 'DUBBED'; v_lang := 'Tiếng Việt'; v_sub := NULL;
                    ELSE
                        v_mode := 'SUBTITLED'; v_lang := v_movie.language; v_sub := v_movie.subtitle;
                    END IF;

                    -- Giá sàn.
                    v_price := CASE
                        WHEN v_room.name LIKE '%Gold Class%' THEN 250000
                        WHEN v_room.name LIKE '%L''amour%' THEN 220000
                        WHEN v_room.name LIKE '%Premium%' THEN 160000
                        WHEN v_room.name LIKE '%Starium%' THEN 120000
                        WHEN v_format = 'IMAX' THEN 175000
                        WHEN v_format = '4DX' THEN 165000
                        WHEN v_format = 'SCREENX' THEN 140000
                        WHEN v_format = '3D' THEN 115000
                        ELSE 95000
                    END;
                    IF v_dow = 3 AND v_room.name LIKE '%(Standard)%' THEN
                        v_price := 75000;                                   -- Thứ Tư vui vẻ
                    ELSE
                        IF v_dow IN (6, 7) OR (v_dow = 5 AND v_slot::time >= time '17:00') THEN v_price := v_price + 20000; END IF;
                        IF v_slot::time < time '12:00' THEN v_price := v_price - 15000;
                        ELSIF v_slot::time >= time '22:30' THEN v_price := v_price - 10000; END IF;
                    END IF;
                    IF NOT v_metro THEN v_price := v_price - 10000; END IF;
                    v_price := greatest(45000, round(v_price / 5000) * 5000);

                    v_start_tz := v_slot AT TIME ZONE 'Asia/Ho_Chi_Minh';
                    v_status := CASE
                        WHEN v_start_tz <= now() THEN 'COMPLETED'
                        WHEN random() < 0.004 THEN 'CANCELLED'
                        ELSE 'SCHEDULED'
                    END;

                    INSERT INTO showtimes (id, movie_id, room_id, show_date, start_time, end_time, language,
                                           subtitle_language, format, viewing_mode, base_price, available_seats,
                                           status, created_at, updated_at)
                    VALUES (gen_random_uuid(), v_movie.id, v_room.id, v_day, v_start_tz,
                            v_start_tz + make_interval(mins => coalesce(v_movie.duration_minutes, 120)),
                            v_lang, v_sub, v_format, v_mode, v_price, v_seats, v_status, now(), now())
                    ON CONFLICT DO NOTHING;

                    -- Suất kế tiếp: hết phim + 15–25 phút dọn phòng, làm tròn lên 5 phút.
                    v_slot := v_slot + make_interval(mins => coalesce(v_movie.duration_minutes, 120) + 15 + (floor(random() * 3) * 5)::int);
                    v_slot := date_trunc('hour', v_slot) + make_interval(mins => (ceil(EXTRACT(MINUTE FROM v_slot) / 5) * 5)::int);
                END LOOP;
            END LOOP;
        END LOOP;
    END LOOP;
END $$;
