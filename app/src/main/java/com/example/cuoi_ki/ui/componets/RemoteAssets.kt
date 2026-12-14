package com.example.cuoi_ki.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import coil3.compose.AsyncImage
import android.net.Uri

/**
 * Tất cả link ảnh dùng chung cho màn Home / thanh điều hướng.
 * Sau này chỉ cần sửa tên file (hoặc link) ở đây là đổi được toàn bộ.
 */
object AssetLinks {
    private const val BASE =
        "https://fcohsizpvtutziwiflub.supabase.co/storage/v1/object/public/private_assets/"

    // Bucket chứa ảnh truyện: đổi "comic_covers" thành đúng tên bucket của bạn
    private const val COMIC_BASE =
        "https://fcohsizpvtutziwiflub.supabase.co/storage/v1/object/public/truyen/"

    /** Ghép tên file với đường dẫn gốc của Supabase. */
    fun asset(fileName: String): String = BASE + fileName

    /** Ghép tên file với bucket truyện. */
    fun comic(path: String): String = COMIC_BASE + Uri.encode(path, "/")

    // ---- Icon chung ----
    const val BACK = BASE + "ic_back.png"        // mũi tên (xoay 180° để thành mũi tên →)
    const val SEARCH = BASE + "ic_search.png"
    const val HEART = BASE + "ic_heart.png"

    // ---- Icon thanh điều hướng ----
    const val NAV_HOME = BASE + "ic_nav_home.png"
    const val NAV_RECOMMEND = BASE + "ic_nav_recommend.png"
    const val NAV_LIBRARY = BASE + "ic_nav_library.png"
    const val NAV_PROFILE = BASE + "ic_nav_profile.png"
}

/** Icon tải từ link. Chưa có ảnh / đang lỗi thì hiện ô trắng mờ để thấy vị trí. */
@Composable
fun RemoteIcon(
    url: String,
    size: Dp,
    modifier: Modifier = Modifier,
    contentDescription: String? = null
) {
    AsyncImage(
        model = url,
        contentDescription = contentDescription,
        modifier = modifier.size(size),
        contentScale = ContentScale.Fit,
        placeholder = ColorPainter(Color.White.copy(alpha = 0.25f)),
        error = ColorPainter(Color.White.copy(alpha = 0.25f))
    )
}