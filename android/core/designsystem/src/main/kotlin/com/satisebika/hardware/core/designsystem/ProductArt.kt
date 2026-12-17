package com.satisebika.hardware.core.designsystem

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Drawn pictures for products that have no photo yet, so every card shows what it is.
 * They are simple flat drawings on a 64 x 64 grid, in the brand palette.
 */
enum class ArtKind(internal val shapes: List<Pair<String, Long>>, val tint: Color) {
    CEMENT(
        listOf(
            "M14 10h36l5 46H9z" to 0xFFE8D9B5, "M14 10h36v7H14z" to 0xFFD2BE92,
            "M11 30h42v11H11z" to 0xFFF26B1D, "M24 46h16v4H24z" to 0xFFB9A57A,
        ),
        Color(0xFFFFF1E8),
    ),
    CEMENT_NAVY(
        listOf(
            "M14 10h36l5 46H9z" to 0xFFE3E6EC, "M14 10h36v7H14z" to 0xFFC9CED8,
            "M11 30h42v11H11z" to 0xFF14213D, "M24 46h16v4H24z" to 0xFFAEB5C2,
        ),
        Color(0xFFFFF1E8),
    ),
    ROD(
        listOf(
            "M4 42L48 4l3 3L7 45z" to 0xFF9CA3AF, "M6 48L50 10l3 3L9 51z" to 0xFF6B7280,
            "M10 54L54 16l3 3L13 57z" to 0xFF4B5563, "M24 24l9 9-3 3-9-9z" to 0xFFF26B1D,
        ),
        Color(0xFFEEF1F6),
    ),
    CHIPS(
        listOf(
            "M10 46l8-10 10 4 2 12-14 2z" to 0xFF9CA3AF, "M30 50l6-14 12 2 4 12-10 4z" to 0xFF6B7280,
            "M20 34l8-12 10 6-2 10H22z" to 0xFFD1D5DB, "M40 34l6-10 8 6-2 8z" to 0xFFB0B6BE,
        ),
        Color(0xFFF1EFEA),
    ),
    COMMODE(
        listOf(
            "M20 8h24v18H20z" to 0xFFFFFFFF, "M20 8h24v4H20z" to 0xFFCBD5E1,
            "M14 28h36c0 12-8 20-18 20S14 40 14 28z" to 0xFFFFFFFF, "M18 29h28c0 8-6 13-14 13S18 37 18 29z" to 0xFFE2E8F0,
            "M26 48h12l2 8H24z" to 0xFFF1F5F9,
        ),
        Color(0xFFE6F1FB),
    ),
    FITTINGS(
        listOf(
            "M8 18h22a12 12 0 0 1 12 12v26H32V30a2 2 0 0 0-2-2H8z" to 0xFF9CA3AF, "M5 15h5v16H5z" to 0xFF6B7280,
            "M29 53h16v5H29z" to 0xFF6B7280, "M44 8h12v6H44z" to 0xFFD4A017, "M48 14h4v10h-4z" to 0xFFA87F0C,
        ),
        Color(0xFFE6F1FB),
    ),
    PIPES(
        listOf(
            "M6 18h50v8H6z" to 0xFFE5E7EB, "M6 30h50v8H6z" to 0xFFD1D5DB, "M6 42h50v8H6z" to 0xFF9CA3AF,
            "M54 18h4v8h-4zM54 30h4v8h-4zM54 42h4v8h-4z" to 0xFF6B7280,
        ),
        Color(0xFFE6F1FB),
    ),
    TANK(
        listOf(
            "M14 18h36v34a5 5 0 0 1-5 5H19a5 5 0 0 1-5-5z" to 0xFF1F2937, "M22 10h20v8H22z" to 0xFF374151,
            "M14 30h36v3H14zM14 42h36v3H14z" to 0xFF4B5563, "M18 22h4v28h-4z" to 0xFF374151,
        ),
        Color(0xFFE6F1FB),
    ),
    TOOLS(
        listOf(
            "M30 6h4v36h-4z" to 0xFFA16207, "M22 40h20l-4 18H26z" to 0xFF6B7280,
            "M46 8l4 2-14 30-4-2z" to 0xFF92400E, "M42 5l12 6-3 5-12-6z" to 0xFF9CA3AF,
        ),
        Color(0xFFE3F4EA),
    ),
    BOX(
        listOf(
            "M10 22l22-10 22 10v26L32 58 10 48z" to 0xFFE8D9B5, "M32 32l22-10v26L32 58z" to 0xFFD2BE92,
            "M10 22l22 10 22-10-22-10z" to 0xFFF1E6CC, "M27 30l5 2v6l-5-2z" to 0xFFF26B1D,
        ),
        Color(0xFFFFF1E8),
    ),
    ;

    companion object {
        /** The picture for a product: by its id first (the shop's own products), then its category. */
        fun forProduct(productId: String, categoryId: String?): ArtKind {
            val id = productId.lowercase()
            return when {
                id == "ultratech-cement" -> CEMENT_NAVY
                "cement" in id -> CEMENT
                "rod" in id || "steel" in id -> ROD
                "chip" in id || "stone" in id || "sand" in id -> CHIPS
                "commode" in id || "pan" in id -> COMMODE
                "tank" in id -> TANK
                "fitting" in id || "tap" in id || "valve" in id -> FITTINGS
                "pipe" in id -> PIPES
                "tool" in id || "spray" in id || "farm" in id -> TOOLS
                else -> forCategory(categoryId)
            }
        }

        fun forCategory(categoryId: String?): ArtKind = when (categoryId) {
            "construction" -> CEMENT
            "sanitary" -> COMMODE
            "farming" -> TOOLS
            else -> BOX
        }
    }
}

private val vectors = mutableMapOf<ArtKind, ImageVector>()

private fun ArtKind.vector(): ImageVector = vectors.getOrPut(this) {
    ImageVector.Builder(name = "art_$name", defaultWidth = 64.dp, defaultHeight = 64.dp, viewportWidth = 64f, viewportHeight = 64f)
        .apply {
            shapes.forEach { (d, color) ->
                addPath(pathData = addPathNodes(d), fill = SolidColor(Color(color)))
            }
        }
        .build()
}

/** The drawing alone, scaled to [modifier]'s size. */
@Composable
fun ProductArt(kind: ArtKind, modifier: Modifier = Modifier) {
    val vector = remember(kind) { kind.vector() }
    Image(vector, contentDescription = null, modifier = modifier)
}

/** The drawing centred on its soft tint, as on product cards and list rows. */
@Composable
fun ArtTile(kind: ArtKind, modifier: Modifier = Modifier, artSize: Dp = 40.dp, corner: Dp = 12.dp) {
    Box(modifier.background(kind.tint, RoundedCornerShape(corner)), contentAlignment = Alignment.Center) {
        ProductArt(kind, Modifier.size(artSize))
    }
}

/** Fills its parent with the tint and centres the drawing (for photo slots with no photo). */
@Composable
fun ArtFill(kind: ArtKind, artSize: Dp, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().background(kind.tint), contentAlignment = Alignment.Center) {
        ProductArt(kind, Modifier.size(artSize))
    }
}
