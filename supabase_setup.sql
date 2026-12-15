-- ============================================================================
-- KỊCH BẢN KHỞI TẠO CƠ SỞ DỮ LIỆU SUPABASE CHO ĐỒ ÁN: DRAWNREALM (CUỐI KÌ)
-- Đề tài: Xây dựng ứng dụng Đọc truyện & Nghe truyện (Kotlin + Jetpack Compose)
-- Cách chạy: Copy toàn bộ file này dán vào mục SQL Editor trên Supabase -> bấm Run
-- ============================================================================

-- 1. BẢNG HỒ SƠ NGƯỜI DÙNG (Liên kết tự động với auth.users của Supabase)
CREATE TABLE IF NOT EXISTS public.profiles (
    id UUID PRIMARY KEY REFERENCES auth.users(id) ON DELETE CASCADE,
    username TEXT UNIQUE NOT NULL,
    full_name TEXT NOT NULL DEFAULT '',
    email TEXT UNIQUE NOT NULL,
    phone TEXT NOT NULL DEFAULT '',
    bio TEXT NOT NULL DEFAULT 'Mê đọc truyện và nghe truyện mỗi ngày.',
    about TEXT NOT NULL DEFAULT 'Đang khám phá thế giới truyện trên DrawnRealm.',
    avatar_url TEXT NOT NULL DEFAULT '',
    role TEXT NOT NULL DEFAULT 'USER' CHECK (role IN ('USER', 'ADMIN')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Trigger tự động tạo dòng trong bảng profiles ngay khi người dùng Đăng ký tài khoản mới
CREATE OR REPLACE FUNCTION public.handle_new_user()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_username TEXT;
BEGIN
    v_username := COALESCE(
        NULLIF(TRIM(NEW.raw_user_meta_data->>'username'), ''),
        SPLIT_PART(NEW.email, '@', 1) || '_' || SUBSTR(NEW.id::TEXT, 1, 4)
    );

    INSERT INTO public.profiles (id, username, full_name, email, role)
    VALUES (
        NEW.id,
        v_username,
        COALESCE(NULLIF(TRIM(NEW.raw_user_meta_data->>'full_name'), ''), v_username),
        NEW.email,
        CASE WHEN LOWER(v_username) = 'admin' THEN 'ADMIN' ELSE 'USER' END
    )
    ON CONFLICT (id) DO NOTHING;

    RETURN NEW;
END;
$$;

REVOKE ALL ON FUNCTION public.handle_new_user() FROM PUBLIC, anon, authenticated;

DROP TRIGGER IF EXISTS on_auth_user_created ON auth.users;
CREATE TRIGGER on_auth_user_created
    AFTER INSERT ON auth.users
    FOR EACH ROW EXECUTE FUNCTION public.handle_new_user();

-- 2. BẢNG NHÓM DỊCH (Khớp màn TranslatorGroupScreen.kt)
CREATE TABLE IF NOT EXISTS public.translator_groups (
    id SERIAL PRIMARY KEY,
    name TEXT UNIQUE NOT NULL,
    specialty TEXT NOT NULL DEFAULT '',
    description TEXT NOT NULL DEFAULT '',
    avatar_url TEXT NOT NULL DEFAULT '',
    banner_url TEXT NOT NULL DEFAULT '',
    follower_count INT NOT NULL DEFAULT 0,
    like_count INT NOT NULL DEFAULT 0
);

-- 3. BẢNG THỂ LOẠI (Khớp các chip màu trên Figma & Comicdetailscreen.kt)
CREATE TABLE IF NOT EXISTS public.genres (
    id SERIAL PRIMARY KEY,
    name TEXT UNIQUE NOT NULL,
    color_hex TEXT NOT NULL DEFAULT '#3D578D'
);

-- 4. BẢNG TRUYỆN (Khớp Comic + RecommendInfo + ComicDetailScreen)
CREATE TABLE IF NOT EXISTS public.comics (
    id SERIAL PRIMARY KEY,
    title TEXT NOT NULL,
    author TEXT NOT NULL DEFAULT '',
    group_id INT REFERENCES public.translator_groups(id) ON DELETE SET NULL,
    group_name TEXT NOT NULL DEFAULT 'Mirori Team',
    description TEXT NOT NULL DEFAULT '',
    folder TEXT NOT NULL,
    cover_url TEXT NOT NULL DEFAULT '',
    banner_url TEXT NOT NULL DEFAULT '',
    genres TEXT[] NOT NULL DEFAULT '{}',
    status TEXT NOT NULL DEFAULT 'ONGOING' CHECK (status IN ('ONGOING', 'COMPLETED')),
    rating DOUBLE PRECISION NOT NULL DEFAULT 4.5,
    like_count INT NOT NULL DEFAULT 0,
    view_count INT NOT NULL DEFAULT 0,
    total_chapters INT NOT NULL DEFAULT 1,
    is_hero_banner BOOLEAN NOT NULL DEFAULT FALSE,
    is_recommended BOOLEAN NOT NULL DEFAULT TRUE,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 5. BẢNG CHƯƠNG TRUYỆN (Hỗ trợ cả Đọc ảnh truyện tranh + Đọc chữ + Nghe truyện Audio/TTS)
CREATE TABLE IF NOT EXISTS public.chapters (
    id SERIAL PRIMARY KEY,
    comic_id INT NOT NULL REFERENCES public.comics(id) ON DELETE CASCADE,
    chapter_number INT NOT NULL,
    title TEXT NOT NULL DEFAULT '',
    thumb_url TEXT NOT NULL DEFAULT '',
    page_urls TEXT[] NOT NULL DEFAULT '{}',
    text_content TEXT NOT NULL DEFAULT '',
    audio_url TEXT NOT NULL DEFAULT '',
    like_count INT NOT NULL DEFAULT 0,
    comment_count INT NOT NULL DEFAULT 0,
    published_date TEXT NOT NULL DEFAULT '05-05-2025',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (comic_id, chapter_number)
);

-- 6. BẢNG TIẾN ĐỘ ĐỌC / NGHE / BOOKMARK / THEO DÕI / YÊU THÍCH (Khớp LibraryScreen 3 tabs)
CREATE TABLE IF NOT EXISTS public.user_comic_progress (
    user_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    comic_id INT NOT NULL REFERENCES public.comics(id) ON DELETE CASCADE,
    last_chapter_number INT NOT NULL DEFAULT 1,
    read_chapters INT[] NOT NULL DEFAULT '{}',
    bookmarked_chapters INT[] NOT NULL DEFAULT '{}',
    is_favorite BOOLEAN NOT NULL DEFAULT FALSE,
    is_following BOOLEAN NOT NULL DEFAULT FALSE,
    notify_on BOOLEAN NOT NULL DEFAULT TRUE,
    last_audio_pos_ms BIGINT NOT NULL DEFAULT 0,
    last_read_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    PRIMARY KEY (user_id, comic_id)
);

-- 7. BẢNG THEO DÕI & THÍCH NHÓM DỊCH
CREATE TABLE IF NOT EXISTS public.user_group_follows (
    user_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    group_id INT NOT NULL REFERENCES public.translator_groups(id) ON DELETE CASCADE,
    is_following BOOLEAN NOT NULL DEFAULT FALSE,
    is_liked BOOLEAN NOT NULL DEFAULT FALSE,
    PRIMARY KEY (user_id, group_id)
);

-- 8. BẢNG BÌNH LUẬN 2 CẤP (Bình luận gốc + Phản hồi con)
CREATE TABLE IF NOT EXISTS public.comments (
    id SERIAL PRIMARY KEY,
    comic_id INT NOT NULL REFERENCES public.comics(id) ON DELETE CASCADE,
    chapter_number INT NOT NULL DEFAULT 1,
    user_id UUID REFERENCES public.profiles(id) ON DELETE SET NULL,
    user_name TEXT NOT NULL,
    parent_id INT REFERENCES public.comments(id) ON DELETE CASCADE,
    content TEXT NOT NULL,
    likes INT NOT NULL DEFAULT 0,
    dislikes INT NOT NULL DEFAULT 0,
    reply_count INT NOT NULL DEFAULT 0,
    created_at_text TEXT NOT NULL DEFAULT '2026/12/14 12:00',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 9. BẢNG REACTION LIKE / DISLIKE BÌNH LUẬN CỦA TỪNG USER
CREATE TABLE IF NOT EXISTS public.comment_reactions (
    user_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    comment_id INT NOT NULL REFERENCES public.comments(id) ON DELETE CASCADE,
    reaction TEXT NOT NULL CHECK (reaction IN ('LIKE', 'DISLIKE')),
    PRIMARY KEY (user_id, comment_id)
);

-- ============================================================================
-- TẠO INDEX TỐI ƯU HIỆU NĂNG TRUY VẤN
-- ============================================================================
CREATE INDEX IF NOT EXISTS idx_comics_group_id ON public.comics(group_id);
CREATE INDEX IF NOT EXISTS idx_chapters_comic_id ON public.chapters(comic_id);
CREATE INDEX IF NOT EXISTS idx_comments_comic_chapter ON public.comments(comic_id, chapter_number);
CREATE INDEX IF NOT EXISTS idx_comments_parent_id ON public.comments(parent_id);
CREATE INDEX IF NOT EXISTS idx_progress_user_id ON public.user_comic_progress(user_id);

-- ============================================================================
-- CẤP QUYỀN DATA API & CẤU HÌNH ROW LEVEL SECURITY (RLS) CHUẨN SUPABASE
-- ============================================================================
GRANT USAGE ON SCHEMA public TO anon, authenticated;
GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA public TO anon, authenticated;
GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA public TO anon, authenticated;

ALTER TABLE public.profiles ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.translator_groups ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.genres ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.comics ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.chapters ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.user_comic_progress ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.user_group_follows ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.comments ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.comment_reactions ENABLE ROW LEVEL SECURITY;

-- Hàm kiểm tra quyền ADMIN
CREATE OR REPLACE FUNCTION public.is_admin()
RETURNS BOOLEAN
LANGUAGE sql
STABLE
SECURITY INVOKER
AS $$
    SELECT EXISTS (
        SELECT 1 FROM public.profiles
        WHERE id = (SELECT auth.uid()) AND role = 'ADMIN'
    );
$$;

-- Xóa policy cũ nếu chạy lại script
DO $$
DECLARE
    pol RECORD;
BEGIN
    FOR pol IN SELECT policyname, tablename FROM pg_policies WHERE schemaname = 'public' LOOP
        EXECUTE format('DROP POLICY IF EXISTS %I ON public.%I', pol.policyname, pol.tablename);
    END LOOP;
END $$;

-- Policies cho profiles (Cho phép tra cứu username khi đăng nhập & sửa hồ sơ chính chủ / Admin)
CREATE POLICY "profiles_select_all" ON public.profiles FOR SELECT TO anon, authenticated USING (true);
CREATE POLICY "profiles_insert_own" ON public.profiles FOR INSERT TO authenticated WITH CHECK ((SELECT auth.uid()) = id OR public.is_admin());
CREATE POLICY "profiles_update_own" ON public.profiles FOR UPDATE TO authenticated USING ((SELECT auth.uid()) = id OR public.is_admin()) WITH CHECK ((SELECT auth.uid()) = id OR public.is_admin());
CREATE POLICY "profiles_delete_admin" ON public.profiles FOR DELETE TO authenticated USING (public.is_admin());

-- Policies cho dữ liệu truyện công khai (Ai cũng xem được, người đã đăng nhập có thể cập nhật tim/lượt xem, Admin toàn quyền CRUD)
CREATE POLICY "groups_select_all" ON public.translator_groups FOR SELECT TO anon, authenticated USING (true);
CREATE POLICY "groups_modify_auth" ON public.translator_groups FOR UPDATE TO authenticated USING (true) WITH CHECK (true);
CREATE POLICY "groups_admin_all" ON public.translator_groups FOR ALL TO authenticated USING (public.is_admin()) WITH CHECK (public.is_admin());

CREATE POLICY "genres_select_all" ON public.genres FOR SELECT TO anon, authenticated USING (true);
CREATE POLICY "genres_admin_all" ON public.genres FOR ALL TO authenticated USING (public.is_admin()) WITH CHECK (public.is_admin());

CREATE POLICY "comics_select_all" ON public.comics FOR SELECT TO anon, authenticated USING (true);
CREATE POLICY "comics_update_stats" ON public.comics FOR UPDATE TO authenticated USING (true) WITH CHECK (true);
CREATE POLICY "comics_insert_admin" ON public.comics FOR INSERT TO authenticated WITH CHECK (public.is_admin());
CREATE POLICY "comics_delete_admin" ON public.comics FOR DELETE TO authenticated USING (public.is_admin());

CREATE POLICY "chapters_select_all" ON public.chapters FOR SELECT TO anon, authenticated USING (true);
CREATE POLICY "chapters_update_stats" ON public.chapters FOR UPDATE TO authenticated USING (true) WITH CHECK (true);
CREATE POLICY "chapters_insert_admin" ON public.chapters FOR INSERT TO authenticated WITH CHECK (public.is_admin());
CREATE POLICY "chapters_delete_admin" ON public.chapters FOR DELETE TO authenticated USING (public.is_admin());

-- Policies cho Tiến độ cá nhân & Theo dõi nhóm (Chỉ chính chủ đọc/ghi dữ liệu của mình)
CREATE POLICY "progress_select_own" ON public.user_comic_progress FOR SELECT TO authenticated USING ((SELECT auth.uid()) = user_id);
CREATE POLICY "progress_insert_own" ON public.user_comic_progress FOR INSERT TO authenticated WITH CHECK ((SELECT auth.uid()) = user_id);
CREATE POLICY "progress_update_own" ON public.user_comic_progress FOR UPDATE TO authenticated USING ((SELECT auth.uid()) = user_id) WITH CHECK ((SELECT auth.uid()) = user_id);
CREATE POLICY "progress_delete_own" ON public.user_comic_progress FOR DELETE TO authenticated USING ((SELECT auth.uid()) = user_id);

CREATE POLICY "group_follows_select_own" ON public.user_group_follows FOR SELECT TO authenticated USING ((SELECT auth.uid()) = user_id);
CREATE POLICY "group_follows_insert_own" ON public.user_group_follows FOR INSERT TO authenticated WITH CHECK ((SELECT auth.uid()) = user_id);
CREATE POLICY "group_follows_update_own" ON public.user_group_follows FOR UPDATE TO authenticated USING ((SELECT auth.uid()) = user_id) WITH CHECK ((SELECT auth.uid()) = user_id);
CREATE POLICY "group_follows_delete_own" ON public.user_group_follows FOR DELETE TO authenticated USING ((SELECT auth.uid()) = user_id);

-- Policies cho Bình luận & Like/Dislike
CREATE POLICY "comments_select_all" ON public.comments FOR SELECT TO anon, authenticated USING (true);
CREATE POLICY "comments_insert_auth" ON public.comments FOR INSERT TO authenticated WITH CHECK ((SELECT auth.uid()) = user_id);
CREATE POLICY "comments_update_counts" ON public.comments FOR UPDATE TO authenticated USING (true) WITH CHECK (true);
CREATE POLICY "comments_delete_own_or_admin" ON public.comments FOR DELETE TO authenticated USING ((SELECT auth.uid()) = user_id OR public.is_admin());

CREATE POLICY "reactions_select_own" ON public.comment_reactions FOR SELECT TO authenticated USING ((SELECT auth.uid()) = user_id);
CREATE POLICY "reactions_insert_own" ON public.comment_reactions FOR INSERT TO authenticated WITH CHECK ((SELECT auth.uid()) = user_id);
CREATE POLICY "reactions_update_own" ON public.comment_reactions FOR UPDATE TO authenticated USING ((SELECT auth.uid()) = user_id) WITH CHECK ((SELECT auth.uid()) = user_id);
CREATE POLICY "reactions_delete_own" ON public.comment_reactions FOR DELETE TO authenticated USING ((SELECT auth.uid()) = user_id);

-- ============================================================================
-- NẠP DỮ LIỆU MẪU (SEED DATA) KHỚP 100% VỚI FIGMA & KHO ẢNH PUBLIC CỦA PARTNER
-- ============================================================================

INSERT INTO public.genres (name, color_hex) VALUES
    ('Phiêu lưu', '#26CA41'),
    ('Hành động', '#FF3B30'),
    ('Manhwa', '#E0DC2C'),
    ('Fantasy', '#9B4DFF'),
    ('Siêu nhiên', '#2D9CFF'),
    ('Webtoon', '#D946EF'),
    ('Shounen', '#B0B0C0')
ON CONFLICT (name) DO NOTHING;

INSERT INTO public.translator_groups (id, name, specialty, description, avatar_url, banner_url, follower_count, like_count) VALUES
    (1, 'JJay Team', 'Chuyên dịch manhwa',
     E'Fanpage: https://www.facebook.com/profile.php?id=100069582116680\nNếu yêu thích truyện team mình dịch thì mời mình ly cf nhé :3',
     'https://fcohsizpvtutziwiflub.supabase.co/storage/v1/object/public/truyen/The%20promised%20Neverland/The%20promised%20Neverland.png',
     'https://fcohsizpvtutziwiflub.supabase.co/storage/v1/object/public/truyen/howls%20moving%20castle/bia.png',
     425, 1500),
    (2, 'Mirori Team', 'Chuyên dịch Fantasy & Hành động',
     E'Nhóm dịch chính thức các bộ hành động giả tưởng hot nhất trên DrawnRealm.\nCập nhật chương mới kèm bản nghe Audio mỗi tuần!',
     'https://fcohsizpvtutziwiflub.supabase.co/storage/v1/object/public/truyen/Hiep%20si%20song%20vi%20ngay%20hom%20nay/Hiep%20si%20song%20vi%20ngay%20hom%20nay.png',
     'https://fcohsizpvtutziwiflub.supabase.co/storage/v1/object/public/truyen/Hiep%20si%20song%20vi%20ngay%20hom%20nay/bia.png',
     612, 3400)
ON CONFLICT (id) DO NOTHING;

SELECT setval('public.translator_groups_id_seq', (SELECT COALESCE(MAX(id), 1) FROM public.translator_groups));

INSERT INTO public.comics (
    id, title, author, group_id, group_name, description, folder, cover_url, banner_url,
    genres, status, rating, like_count, view_count, total_chapters, is_hero_banner, is_recommended
) VALUES
    (1, 'Howl''s Moving Castle', 'Diana Wynne Jones', 1, 'JJay Team',
     'Sophie - cô thợ làm mũ trẻ tuổi bị Phù thủy Hoang mạc biến thành một bà lão 90 tuổi. Trên hành trình tìm cách hóa giải lời nguyền, cô bước chân vào tòa lâu đài di động kỳ bí của pháp sư Howl và khám phá bí mật về trái tim gắn liền với ngọn lửa Calcifer.',
     'howls moving castle',
     'https://fcohsizpvtutziwiflub.supabase.co/storage/v1/object/public/truyen/howls%20moving%20castle/howls%20moving%20castle.png',
     'https://fcohsizpvtutziwiflub.supabase.co/storage/v1/object/public/truyen/howls%20moving%20castle/bia.png',
     ARRAY['Phiêu lưu', 'Fantasy'], 'COMPLETED', 4.9, 27000, 125000, 21, TRUE, TRUE),

    (2, 'The promised Neverland', 'Kaiu Shirai', 1, 'JJay Team',
     'Emma, Norman và Ray sống hạnh phúc tại trại trẻ mồ côi Grace Field House cho đến một đêm định mệnh, họ phát hiện sự thật kinh hoàng ẩn sau bức tường bao quanh trại trẻ và lên kế hoạch đào thoát không tưởng.',
     'The promised Neverland',
     'https://fcohsizpvtutziwiflub.supabase.co/storage/v1/object/public/truyen/The%20promised%20Neverland/The%20promised%20Neverland.png',
     'https://fcohsizpvtutziwiflub.supabase.co/storage/v1/object/public/truyen/The%20promised%20Neverland/bia.png',
     ARRAY['Phiêu lưu', 'Siêu nhiên', 'Shounen'], 'COMPLETED', 4.8, 21000, 110000, 181, TRUE, TRUE),

    (3, 'Blood on the tracks', 'Shuzo Oshimi', 1, 'JJay Team',
     'Một tác phẩm tâm lý nghẹt thở khắc họa mối quan hệ đầy ám ảnh và kiểm soát giữa cậu thiếu niên Seiichi Osabe và người mẹ tưởng chừng hoàn hảo của mình sau một biến cố trên vách núi.',
     'Blood on the tracks',
     'https://fcohsizpvtutziwiflub.supabase.co/storage/v1/object/public/truyen/Blood%20on%20the%20tracks/Blood%20on%20the%20tracks.png',
     'https://fcohsizpvtutziwiflub.supabase.co/storage/v1/object/public/truyen/Blood%20on%20the%20tracks/bia.png',
     ARRAY['Siêu nhiên', 'Shounen'], 'ONGOING', 4.6, 18000, 92000, 35, TRUE, TRUE),

    (4, 'The lost time August', 'Yamaguchi Tsubasa', 2, 'Mirori Team',
     'Mùa hè tháng Tám dừng lại trong khoảnh khắc giao thoa giữa ký ức và thực tại, nơi hai tâm hồn lạc lối tìm thấy ý nghĩa của thanh xuân qua từng trang nhật ký bị lãng quên.',
     'The lost time August',
     'https://fcohsizpvtutziwiflub.supabase.co/storage/v1/object/public/truyen/The%20lost%20time%20August/The%20lost%20time%20August.png',
     'https://fcohsizpvtutziwiflub.supabase.co/storage/v1/object/public/truyen/The%20lost%20time%20August/bia.png',
     ARRAY['Phiêu lưu', 'Webtoon'], 'ONGOING', 4.5, 15000, 81000, 24, TRUE, TRUE),

    (5, 'Forget me not', 'Kenji Tsuruta', 1, 'JJay Team',
     'Giữa những con kênh yên bình của thành phố Venice, nữ thám tử Mariel Imari nhận lời điều tra vụ án về bức tranh gia bảo bị đánh cắp và cuốn vào những kỷ niệm không thể phai mờ.',
     'Forget me not',
     'https://fcohsizpvtutziwiflub.supabase.co/storage/v1/object/public/truyen/Forget%20me%20not/Forget%20me%20not.png',
     'https://fcohsizpvtutziwiflub.supabase.co/storage/v1/object/public/truyen/Forget%20me%20not/bia.png',
     ARRAY['Phiêu lưu', 'Fantasy'], 'ONGOING', 4.4, 12000, 65000, 12, TRUE, TRUE),

    (6, 'Chainsaw Man', 'Tatsuki Fujimoto', 1, 'JJay Team',
     'Denji - chàng trai nghèo khổ mang món nợ khổng lồ hợp nhất cùng chú quỷ cưa Pochita để hồi sinh thành Chainsaw Man, bước vào những trận chiến đẫm máu của Cục Trị An Diệt Quỷ.',
     'Chainsaw Man',
     'https://fcohsizpvtutziwiflub.supabase.co/storage/v1/object/public/truyen/Chainsaw%20Man/Chainsaw%20Man.png',
     'https://fcohsizpvtutziwiflub.supabase.co/storage/v1/object/public/truyen/Chainsaw%20Man/bia.png',
     ARRAY['Hành động', 'Siêu nhiên', 'Shounen'], 'ONGOING', 4.9, 39800, 150000, 97, FALSE, TRUE),

    (7, 'Đại tượng vô hình', 'Kim Dong Hwa', 2, 'Mirori Team',
     'Bậc thầy ẩn mình giữa chốn đô thị phồn hoa, dùng trí tuệ và võ học thượng thừa phá giải những âm mưu ngầm đang đe dọa trật tự thế giới ngầm.',
     'Dai tuong vo hinh',
     'https://fcohsizpvtutziwiflub.supabase.co/storage/v1/object/public/truyen/Dai%20tuong%20vo%20hinh/Dai%20tuong%20vo%20hinh.png',
     'https://fcohsizpvtutziwiflub.supabase.co/storage/v1/object/public/truyen/Dai%20tuong%20vo%20hinh/bia.png',
     ARRAY['Hành động', 'Siêu nhiên', 'Manhwa'], 'ONGOING', 4.5, 10500, 58000, 498, FALSE, TRUE),

    (8, 'Hiệp Sĩ Sống Vì Ngày Hôm Nay', 'Lee Hyeon Min', 2, 'Mirori Team',
     '“Cậu là một thiên tài.” Những lời tôi nghe khi còn nhỏ thật độc hại. Ankrid mơ ước trở thành hiệp sĩ nhưng nhanh chóng nhận ra rằng đó là một giấc mơ viển vông. Anh ta ngủ ít hơn, chạy nhiều hơn và rèn luyện điên cuồng. Sau khi ngã xuống trên chiến trường, Ankrid mở mắt ra lần nữa và thấy mình đã quay trở lại buổi sáng của chính ngày hôm đó!',
     'Hiep si song vi ngay hom nay',
     'https://fcohsizpvtutziwiflub.supabase.co/storage/v1/object/public/truyen/Hiep%20si%20song%20vi%20ngay%20hom%20nay/Hiep%20si%20song%20vi%20ngay%20hom%20nay.png',
     'https://fcohsizpvtutziwiflub.supabase.co/storage/v1/object/public/truyen/Hiep%20si%20song%20vi%20ngay%20hom%20nay/bia.png',
     ARRAY['Phiêu lưu', 'Hành động', 'Manhwa', 'Fantasy', 'Siêu nhiên', 'Webtoon', 'Shounen'], 'ONGOING', 4.4, 33000, 142000, 43, FALSE, TRUE),

    (9, 'Máu lạnh', 'Park Jin Hwan', 2, 'Mirori Team',
     'Giữa vùng đất băng giá khắc nghiệt nơi kẻ mạnh nuốt chửng kẻ yếu, một kiếm khách vô danh thức tỉnh dòng máu cổ xưa để bảo vệ những người thân yêu cuối cùng.',
     'Mau lanh',
     'https://fcohsizpvtutziwiflub.supabase.co/storage/v1/object/public/truyen/Mau%20lanh/Mau%20lanh.png',
     'https://fcohsizpvtutziwiflub.supabase.co/storage/v1/object/public/truyen/Mau%20lanh/bia.png',
     ARRAY['Hành động', 'Manhwa', 'Siêu nhiên'], 'ONGOING', 4.6, 14200, 74000, 48, FALSE, TRUE)
ON CONFLICT (id) DO NOTHING;

SELECT setval('public.comics_id_seq', (SELECT COALESCE(MAX(id), 1) FROM public.comics));

-- Tạo sẵn 43 chương cho truyện số 8 (Hiệp Sĩ Sống Vì Ngày Hôm Nay) và 5 chương đầu cho tất cả các truyện khác
-- Mỗi chương đều có sẵn nội dung văn bản (text_content) để tính năng NGHE TRUYỆN (TTS Tiếng Việt) đọc mượt mà ngay lập tức!
DO $$
DECLARE
    c RECORD;
    chap_num INT;
    max_chap INT;
    pub_date TEXT;
BEGIN
    FOR c IN SELECT id, title, cover_url, total_chapters FROM public.comics LOOP
        max_chap := CASE WHEN c.id = 8 THEN 43 ELSE LEAST(c.total_chapters, 10) END;
        FOR chap_num IN 1..max_chap LOOP
            pub_date := CASE
                WHEN chap_num = 43 THEN '05-05-2025'
                WHEN chap_num = 42 THEN '28-04-2025'
                WHEN chap_num = 41 THEN '21-04-2025'
                WHEN chap_num = 40 THEN '13-04-2025'
                WHEN chap_num = 39 THEN '07-04-2025'
                WHEN chap_num = 38 THEN '03-04-2025'
                WHEN chap_num = 37 THEN '28-03-2025'
                ELSE TO_CHAR( DATE '2025-01-01' + (chap_num * 3), 'DD-MM-YYYY')
            END;

            INSERT INTO public.chapters (
                comic_id, chapter_number, title, thumb_url, text_content, audio_url, like_count, comment_count, published_date
            ) VALUES (
                c.id,
                chap_num,
                'Chương ' || chap_num,
                c.cover_url,
                'Bạn đang nghe ' || c.title || ', chương ' || chap_num || '. ' ||
                'Bầu trời buổi bình minh nhuốm một màu xám bạc lạnh lẽo trên doanh trại biên viễn. ' ||
                'Nhân vật chính hít một hơi thật sâu, cảm nhận rõ từng nhịp đập của trái tim sau vòng lặp sinh tử. ' ||
                'Không còn sự do dự của ngày hôm qua, thanh kiếm trong tay được siết chặt. ' ||
                'Từng bước di chuyển của kẻ địch phía bên kia sườn đồi đều đã in sâu trong ký ức. ' ||
                'Lần này, bằng mọi giá, anh nhất định sẽ vượt qua bức tường giới hạn của chính mình và mở ra con đường sống cho toàn đội!',
                '',
                34300 + (chap_num * 15),
                6,
                pub_date
            )
            ON CONFLICT (comic_id, chapter_number) DO NOTHING;
        END LOOP;
    END LOOP;
END $$;

-- Nạp sẵn các Bình luận & Phản hồi mẫu giống hệt Figma cho truyện Hiệp Sĩ Sống Vì Ngày Hôm Nay (Chương 1 & Chương 43)
INSERT INTO public.comments (id, comic_id, chapter_number, user_name, parent_id, content, likes, dislikes, reply_count, created_at_text) VALUES
    (1, 8, 43, 'Trường Nhật', NULL,
     'này đang giai đoạn chuyển giao này, lần này qua là khả năng sẽ bớt chết đi khá nhiều, main đến lúc gặp thg fapsu này chỉ gọi là mạnh hơn lính bth thôi chứ nhiều thứ còn yếu lắm',
     340, 3, 4, '2025/05/08 03:03'),
    (2, 8, 43, 'Marcus', NULL,
     'mấy thằng thành viên còn mạnh hơn main nhiều nên tụi nó ngạc nhiên khi main còn sống 🤣',
     18, 2, 0, '2025/02/11 10:14'),
    (3, 8, 43, 'Đậu đỏ', NULL, 'hay hay hay', 18, 2, 0, '2025/02/11 09:43'),
    (4, 8, 43, 'B7hgviugg B7hg', NULL, '=)) đúng thật main rất điên nhất trong nhóm', 56, 4, 0, '2025/02/11 08:00'),
    (5, 8, 43, 'Mtuan Nguyen', NULL, 'chương này vẽ đẹp quá, bản nghe audio cũng cuốn nữa!', 12, 0, 0, '2025/02/10 21:30'),
    -- 4 Phản hồi con (Replies) của bình luận số 1 (Khớp màn hình Bình luận phản hồi 42:242 trên Figma)
    (6, 8, 43, 'Meow Hana', 1, '@Trường Nhật đúng đúng nha bro, h đang hơi íu', 15, 0, 0, '2025/02/20 02:01'),
    (7, 8, 43, 'Minh Tran', 1, 'bro cmt đúng ý toi vl =)', 9, 0, 0, '2025/02/20 02:40'),
    (8, 8, 43, 'WeedApril', 1, 'lại chả die thêm chục lần ;)', 11, 1, 0, '2025/02/20 08:52'),
    (9, 8, 43, 'Fich', 1, 'bruh bruh lmao', 5, 0, 0, '2025/02/20 09:45')
ON CONFLICT (id) DO NOTHING;

SELECT setval('public.comments_id_seq', (SELECT COALESCE(MAX(id), 1) FROM public.comments));
