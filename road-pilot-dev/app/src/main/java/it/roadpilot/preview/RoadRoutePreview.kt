package it.roadpilot.preview

import org.json.JSONArray
import kotlin.math.abs

/**
 * BRouter v1.7.10 mode 2 JSON export. These are route annotations, not movement instructions.
 * Coordinates are the validated engine geometry; an unknown command must never be shown as a turn.
 */
internal data class RoadRoutePreview(
    val geometry: List<PreviewGate.Point>,
    val hints: List<Hint>
) {
    internal enum class Turn {
        LEFT, SLIGHT_LEFT, SHARP_LEFT, RIGHT, SLIGHT_RIGHT, SHARP_RIGHT,
        KEEP_LEFT, KEEP_RIGHT, U_TURN, ROUNDABOUT, EXIT_LEFT, EXIT_RIGHT
    }

    internal data class Hint(val routeIndex: Int, val turn: Turn, val exitNumber: Int? = null)

    companion object {
        internal fun readHints(rows: JSONArray?, geometrySize: Int): List<Hint> {
            if (rows == null || geometrySize !in 2..40_000 || rows.length() > 5_000) return emptyList()
            val out = ArrayList<Hint>()
            var lastIndex = -1
            for (i in 0 until rows.length()) {
                val row = rows.optJSONArray(i) ?: return emptyList()
                val index = finiteInt(row, 0) ?: return emptyList()
                val code = finiteInt(row, 1) ?: return emptyList()
                if (index !in 0 until geometrySize || index < lastIndex) return emptyList()
                lastIndex = index
                val turn = when (code) {
                    2 -> Turn.LEFT
                    3 -> Turn.SLIGHT_LEFT
                    4 -> Turn.SHARP_LEFT
                    5 -> Turn.RIGHT
                    6 -> Turn.SLIGHT_RIGHT
                    7 -> Turn.SHARP_RIGHT
                    8 -> Turn.KEEP_LEFT
                    9 -> Turn.KEEP_RIGHT
                    10, 11, 15 -> Turn.U_TURN
                    13, 14 -> Turn.ROUNDABOUT
                    17 -> Turn.EXIT_LEFT
                    18 -> Turn.EXIT_RIGHT
                    else -> continue // continue, destination, unsupported or unknown manoeuvre
                }
                val exit = if (turn == Turn.ROUNDABOUT) {
                    val raw = finiteInt(row, 2) ?: return emptyList()
                    if (raw !in -32..32 || raw == 0) return emptyList()
                    abs(raw)
                } else null
                val hint = Hint(index, turn, exit)
                val previous = out.lastOrNull()
                if (previous?.routeIndex == index) {
                    if (previous != hint) return emptyList()
                    continue
                }
                out.add(hint)
            }
            return out.toList()
        }

        private fun finiteInt(row: JSONArray, index: Int): Int? {
            val value = (row.opt(index) as? Number)?.toDouble() ?: return null
            return value.toInt().takeIf { value.isFinite() && it.toDouble() == value }
        }
    }
}
