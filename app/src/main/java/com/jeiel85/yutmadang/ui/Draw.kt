package com.jeiel85.yutmadang.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.jeiel85.yutmadang.core.CENTRE
import com.jeiel85.yutmadang.core.HOME
import com.jeiel85.yutmadang.core.PLACES
import kotlin.math.max
import kotlin.math.min

val PAPER = Color(0xFFF6EBD8)
val INK = Color(0xFF4A3524)
val WOOD = Color(0xFF7A5A3A)
/** The two sides' colours, for what is drawn about them besides their pieces. */
val SIDES = listOf(Color(0xFFE2701F), Color(0xFF2B2F9E))

/**
 * Where a place of the board is, in a square of side 1 (x to the right, y down). The starting corner is at the bottom right;
 * the way round goes up from it, along the top to the left, down, and back along the bottom.
 */
fun spot(place: Int): Offset {
    fun between(a: Offset, b: Offset, t: Float) = Offset(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t)
    val start = Offset(.9f, .9f); val first = Offset(.9f, .1f); val second = Offset(.1f, .1f); val third = Offset(.1f, .9f); val middle = Offset(.5f, .5f)
    return when (place) {
        in 1..5 -> between(start, first, place / 5f)
        in 6..10 -> between(first, second, (place - 5) / 5f)
        in 11..15 -> between(second, third, (place - 10) / 5f)
        in 16..19 -> between(third, start, (place - 15) / 5f)
        21, 22 -> between(first, middle, (place - 20) / 3f)
        CENTRE -> middle
        24, 25 -> between(middle, third, (place - 23) / 3f)
        26, 27 -> between(second, middle, (place - 25) / 3f)
        28, 29 -> between(middle, start, (place - 27) / 3f)
        else -> start
    }
}

/** What players call a place. */
fun named(place: Int) = when (place) {
    in 1..5 -> listOf("도", "개", "걸", "윷", "모")[place - 1]
    in 6..10 -> "뒷" + listOf("도", "개", "걸", "윷", "모")[place - 6]
    in 11..15 -> "찌" + listOf("도", "개", "걸", "윷", "모")[place - 11]
    in 16..19 -> "날" + listOf("도", "개", "걸", "윷")[place - 16]
    HOME -> "참먹이"
    21 -> "앞모도"; 22 -> "앞모개"; CENTRE -> "방"; 24 -> "속윷"; 25 -> "속모"
    26 -> "뒷모도"; 27 -> "뒷모개"; 28 -> "사려"; 29 -> "안찌"
    else -> ""
}

/** The corners and the middle are drawn larger: a piece standing there takes another way than one passing. */
fun large(place: Int) = place == 5 || place == 10 || place == 15 || place == HOME || place == CENTRE

/** The board in a square at `at`: the mat, the lines of the ways, and the places. */
fun DrawScope.board(mat: ImageBitmap, at: Offset, side: Float) {
    fun p(place: Int) = Offset(at.x + spot(place).x * side, at.y + spot(place).y * side)
    val round = CornerRadius(side * .05f)
    clipPath(Path().apply { addRoundRect(RoundRect(at.x, at.y, at.x + side, at.y + side, round)) }) {
        drawImage(mat, dstOffset = IntOffset(at.x.toInt(), at.y.toInt()), dstSize = IntSize(side.toInt() + 1, side.toInt() + 1))
    }
    drawRoundRect(WOOD.copy(alpha = .55f), at, Size(side, side), round, style = Stroke(side * .008f))
    val line = WOOD.copy(alpha = .5f); val thick = side * .007f
    val ring = (1..19) + HOME
    for (i in ring.indices) drawLine(line, p(ring[i]), p(ring[(i + 1) % ring.size]), thick)
    for (way in listOf(listOf(5, 21, 22, CENTRE, 24, 25, 15), listOf(10, 26, 27, CENTRE, 28, 29, HOME))) for (i in 0 until way.size - 1) drawLine(line, p(way[i]), p(way[i + 1]), thick)
    for (place in PLACES) {
        val r = side * (if (large(place)) .05f else .031f)
        drawCircle(Color(0xFFFFF7E4), r, p(place)); drawCircle(WOOD.copy(alpha = .75f), r, p(place), style = Stroke(side * .006f))
        if (large(place)) drawCircle(WOOD.copy(alpha = .45f), r * .68f, p(place), style = Stroke(side * .004f))
    }
    // The starting corner: a filled heart to its ring, where pieces come on and where they leave.
    drawCircle(WOOD.copy(alpha = .5f), side * .018f, p(HOME))
}

/** A picture drawn with its middle at a place, as wide as asked (its height follows), turned by some degrees. */
fun DrawScope.picture(image: ImageBitmap, middle: Offset, width: Float, turn: Float = 0f, alpha: Float = 1f) {
    val height = width * image.height / image.width
    rotate(turn, middle) {
        drawImage(image, dstOffset = IntOffset((middle.x - width / 2).toInt(), (middle.y - height / 2).toInt()), dstSize = IntSize(max(1, width.toInt()), max(1, height.toInt())), alpha = alpha)
    }
}

/** A soft shadow under a round piece. */
fun DrawScope.shade(middle: Offset, width: Float) = drawOval(Color.Black.copy(alpha = .16f), Offset(middle.x - width * .46f, middle.y - width * .34f), Size(width * .92f, width * .92f))

/** How large a piece is on a board of a given side: as large as the places allow without covering the next one. */
fun pieceOn(side: Float) = min(side * .115f, side * .16f * .8f)
