-- ============================================================================
-- KỊCH BẢN NÂNG CẤP SUPABASE (BƯỚC 2 -> BƯỚC 4): STORAGE BUCKETS, RATINGS & RPC
-- Đồ án: Xây dựng ứng dụng Đọc truyện & Nghe truyện DrawnRealm
-- Project: https://gaambilmlozhhgomqxzg.supabase.co
--
-- HƯỚNG DẪN CHẠY (MỤC CHỜ PHÊ DUYỆT):
-- Mở Supabase Dashboard -> SQL Editor -> New Query -> Dán toàn bộ file này -> Run
-- ============================================================================

-- 1. BẢNG ĐÁNH GIÁ SAO (1 - 5 SAO) CHO TỪNG BỘ TRUYỆN (Bảng thứ 10 trong CSDL)
CREATE TABLE IF NOT EXISTS public.comic_ratings (
    user_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    comic_id INT NOT NULL REFERENCES public.comics(id) ON DELETE CASCADE,
    stars INT NOT NULL CHECK (stars BETWEEN 1 AND 5),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    PRIMARY KEY (user_id, comic_id)
);

CREATE INDEX IF NOT EXISTS idx_comic_ratings_comic_id ON public.comic_ratings(comic_id);

-- Cấp quyền truy cập Data API và bật Row Level Security (RLS) chuẩn bảo mật Supabase
GRANT SELECT ON TABLE public.comic_ratings TO anon, authenticated;
GRANT INSERT, UPDATE, DELETE ON TABLE public.comic_ratings TO authenticated;

ALTER TABLE public.comic_ratings ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "comic_ratings_select_all" ON public.comic_ratings;
DROP POLICY IF EXISTS "comic_ratings_insert_own" ON public.comic_ratings;
DROP POLICY IF EXISTS "comic_ratings_update_own" ON public.comic_ratings;
DROP POLICY IF EXISTS "comic_ratings_delete_own" ON public.comic_ratings;

CREATE POLICY "comic_ratings_select_all"
    ON public.comic_ratings FOR SELECT
    TO anon, authenticated
    USING (true);

CREATE POLICY "comic_ratings_insert_own"
    ON public.comic_ratings FOR INSERT
    TO authenticated
    WITH CHECK ((SELECT auth.uid()) = user_id);

CREATE POLICY "comic_ratings_update_own"
    ON public.comic_ratings FOR UPDATE
    TO authenticated
    USING ((SELECT auth.uid()) = user_id)
    WITH CHECK ((SELECT auth.uid()) = user_id);

CREATE POLICY "comic_ratings_delete_own"
    ON public.comic_ratings FOR DELETE
    TO authenticated
    USING ((SELECT auth.uid()) = user_id);

-- ============================================================================
-- 2. KHỞI TẠO 3 STORAGE BUCKETS CÔNG KHAI: avatars, covers, audios
-- ============================================================================
INSERT INTO storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
VALUES
    ('avatars', 'avatars', true, 5242880, ARRAY['image/jpeg', 'image/png', 'image/webp']),
    ('covers',  'covers',  true, 10485760, ARRAY['image/jpeg', 'image/png', 'image/webp']),
    ('audios',  'audios',  true, 52428800, ARRAY['audio/mpeg', 'audio/mp3', 'audio/wav', 'audio/mp4', 'audio/x-m4a'])
ON CONFLICT (id) DO UPDATE SET
    public = EXCLUDED.public,
    file_size_limit = EXCLUDED.file_size_limit,
    allowed_mime_types = EXCLUDED.allowed_mime_types;

-- Policies cho storage.objects (Lưu ý: upsert cần đủ SELECT + INSERT + UPDATE)
DROP POLICY IF EXISTS "drawnrealm_storage_public_read" ON storage.objects;
DROP POLICY IF EXISTS "drawnrealm_avatars_insert_own" ON storage.objects;
DROP POLICY IF EXISTS "drawnrealm_avatars_update_own" ON storage.objects;
DROP POLICY IF EXISTS "drawnrealm_avatars_delete_own" ON storage.objects;
DROP POLICY IF EXISTS "drawnrealm_admin_media_insert" ON storage.objects;
DROP POLICY IF EXISTS "drawnrealm_admin_media_update" ON storage.objects;
DROP POLICY IF EXISTS "drawnrealm_admin_media_delete" ON storage.objects;

-- Ai cũng có thể xem/nghe ảnh đại diện, ảnh bìa và file MP3 công khai
CREATE POLICY "drawnrealm_storage_public_read"
    ON storage.objects FOR SELECT
    TO anon, authenticated
    USING (bucket_id IN ('avatars', 'covers', 'audios'));

-- Người dùng đã đăng nhập chỉ được upload/cập nhật/xóa avatar trong thư mục UUID của chính mình
CREATE POLICY "drawnrealm_avatars_insert_own"
    ON storage.objects FOR INSERT
    TO authenticated
    WITH CHECK (
        bucket_id = 'avatars'
        AND ((storage.foldername(name))[1] = (SELECT auth.uid())::text OR public.is_admin())
    );

CREATE POLICY "drawnrealm_avatars_update_own"
    ON storage.objects FOR UPDATE
    TO authenticated
    USING (
        bucket_id = 'avatars'
        AND ((storage.foldername(name))[1] = (SELECT auth.uid())::text OR public.is_admin())
    )
    WITH CHECK (
        bucket_id = 'avatars'
        AND ((storage.foldername(name))[1] = (SELECT auth.uid())::text OR public.is_admin())
    );

CREATE POLICY "drawnrealm_avatars_delete_own"
    ON storage.objects FOR DELETE
    TO authenticated
    USING (
        bucket_id = 'avatars'
        AND ((storage.foldername(name))[1] = (SELECT auth.uid())::text OR public.is_admin())
    );

-- Chỉ tài khoản ADMIN được phép upload/sửa/xóa ảnh bìa truyện (covers) và file âm thanh (audios)
CREATE POLICY "drawnrealm_admin_media_insert"
    ON storage.objects FOR INSERT
    TO authenticated
    WITH CHECK (
        bucket_id IN ('covers', 'audios')
        AND public.is_admin()
    );

CREATE POLICY "drawnrealm_admin_media_update"
    ON storage.objects FOR UPDATE
    TO authenticated
    USING (
        bucket_id IN ('covers', 'audios')
        AND public.is_admin()
    )
    WITH CHECK (
        bucket_id IN ('covers', 'audios')
        AND public.is_admin()
    );

CREATE POLICY "drawnrealm_admin_media_delete"
    ON storage.objects FOR DELETE
    TO authenticated
    USING (
        bucket_id IN ('covers', 'audios')
        AND public.is_admin()
    );

-- ============================================================================
-- 3. HÀM RPC TĂNG LƯỢT XEM ATOMIC & TÍNH ĐIỂM ĐÁNH GIÁ TRUNG BÌNH (SECURITY INVOKER)
-- ============================================================================
CREATE OR REPLACE FUNCTION public.increment_comic_view(p_comic_id INT)
RETURNS INT
LANGUAGE plpgsql
SECURITY INVOKER
AS $$
DECLARE
    v_next INT;
BEGIN
    UPDATE public.comics
    SET view_count = view_count + 1
    WHERE id = p_comic_id
    RETURNING view_count INTO v_next;

    RETURN COALESCE(v_next, 0);
END;
$$;
