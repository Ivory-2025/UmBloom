package com.umbloom.app.ui.map

import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Point
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.view.MotionEvent
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import com.umbloom.app.R
import com.umbloom.app.data.Place
import com.umbloom.app.ui.theme.Brass
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.Projection
import org.osmdroid.views.overlay.Overlay
import kotlin.math.hypot

private const val PIN_ZOOM = 15.0     // below this, places are small dots
private const val LABEL_ZOOM = 16.2   // from this, pins also show their name

/** Draws the campus places, the user's position and the line to the chosen place. */
class CampusOverlay(context: Context, private val onTap: (Place?) -> Unit) : Overlay() {
    var places: List<Place> = emptyList()
    var selected: Place? = null
    var me: GeoPoint? = null
    var night = false

    /** The walking route to [selected]. Without it, a dotted straight line is drawn. */
    var route: List<GeoPoint> = emptyList()

    /** The part of the route that is behind the user, drawn in grey. */
    var walked: List<GeoPoint> = emptyList()

    /** The direction the user walks in, in degrees from north. */
    var heading: Float? = null

    private val dp = context.resources.displayMetrics.density
    private val icons: Map<PlaceGroup, Drawable> = PlaceGroup.entries.associateWith {
        ContextCompat.getDrawable(context, it.icon)!!.mutate()
    }

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shadow = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeWidth = 3 * dp
        pathEffect = DashPathEffect(floatArrayOf(1 * dp, 7 * dp), 0f)
    }
    private val routePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val label = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = 11.5f * context.resources.displayMetrics.scaledDensity
        typeface = ResourcesCompat.getFont(context, R.font.figtree_semibold)
    }
    private val point = Point()
    private val path = Path()

    override fun draw(canvas: Canvas, projection: Projection) {
        val zoom = projection.zoomLevel
        val chosen = selected

        if (walked.size > 1) drawRoute(canvas, projection, walked, 0xFF9AA5A0.toInt())
        if (route.size > 1) drawRoute(canvas, projection, route, if (night) Brass.toArgb() else 0xFF1E78D6.toInt())
        else me?.let { drawStraightLine(canvas, projection, it, chosen) }

        // The southernmost pins go last, so they sit in front of the ones behind them.
        val ordered = places.filter { it.code != chosen?.code }.sortedByDescending { it.lat }
        ordered.forEach { place ->
            val (x, y) = projection.at(place)
            if (zoom < PIN_ZOOM) drawDot(canvas, place, x, y) else drawPin(canvas, place, x, y, 13 * dp)
        }
        if (zoom >= LABEL_ZOOM) drawLabels(canvas, projection, ordered)

        me?.let { drawMe(canvas, projection, it) }
        chosen?.let {
            val (x, y) = projection.at(it)
            drawPin(canvas, it, x, y, 21 * dp)
        }
    }

    private fun Projection.at(place: Place): Pair<Float, Float> {
        toPixels(GeoPoint(place.lat, place.lng), point)
        return point.x.toFloat() to point.y.toFloat()
    }

    private fun drawDot(canvas: Canvas, place: Place, x: Float, y: Float) {
        fill.color = android.graphics.Color.WHITE
        canvas.drawCircle(x, y, 5.5f * dp, fill)
        fill.color = place.group.color.toArgb()
        canvas.drawCircle(x, y, 4 * dp, fill)
    }

    /** A round badge with a small point that touches the place itself. */
    private fun drawPin(canvas: Canvas, place: Place, x: Float, y: Float, radius: Float) {
        val big = radius > 15 * dp
        val centreY = pinCentreY(y, radius)

        shadow.color = 0x2E0B1F17
        canvas.drawOval(x - radius * 0.6f, y - 2.5f * dp, x + radius * 0.6f, y + 2.5f * dp, shadow)

        fill.color = if (big) Brass.toArgb() else android.graphics.Color.WHITE
        pinShape(x, y, centreY, radius)
        canvas.drawPath(path, fill)
        fill.color = place.group.color.toArgb()
        canvas.drawCircle(x, centreY, radius - 2 * dp, fill)

        val half = (radius * 0.56f).toInt()
        icons.getValue(place.group).apply {
            setBounds(x.toInt() - half, centreY.toInt() - half, x.toInt() + half, centreY.toInt() + half)
            draw(canvas)
        }
    }

    private fun pinCentreY(y: Float, radius: Float) = y - radius * 1.38f

    private fun pinShape(x: Float, y: Float, centreY: Float, radius: Float) {
        path.reset()
        path.addCircle(x, centreY, radius, Path.Direction.CW)
        path.moveTo(x - radius * 0.62f, centreY + radius * 0.75f)
        path.lineTo(x, y)
        path.lineTo(x + radius * 0.62f, centreY + radius * 0.75f)
        path.close()
    }

    /** Names under the pins. One that would cover a pin or another name is left out until there is room. */
    private fun drawLabels(canvas: Canvas, projection: Projection, ordered: List<Place>) {
        val used = places.mapTo(mutableListOf()) { place ->
            val (x, y) = projection.at(place)
            val radius = (if (place.code == selected?.code) 19 else 11) * dp
            val centreY = pinCentreY(y, radius)
            RectF(x - radius, centreY - radius, x + radius, y)
        }
        ordered.sortedBy { it.group == PlaceGroup.BUS }.forEach { place ->
            val (x, y) = projection.at(place)
            val text = place.shortName
            val half = label.measureText(text) / 2
            val base = y + 14 * dp
            val box = RectF(x - half - 3 * dp, base - 11 * dp, x + half + 3 * dp, base + 4 * dp)
            if (used.any { RectF.intersects(it, box) }) return@forEach
            used += box
            label.style = Paint.Style.STROKE
            label.strokeWidth = 3.5f * dp
            label.color = if (night) 0xFF10231C.toInt() else 0xF2FFFFFF.toInt()
            canvas.drawText(text, x, base, label)
            label.style = Paint.Style.FILL
            label.color = if (night) 0xFFF1EBDC.toInt() else 0xFF17211C.toInt()
            canvas.drawText(text, x, base, label)
        }
    }

    private fun drawRoute(canvas: Canvas, projection: Projection, points: List<GeoPoint>, color: Int) {
        path.reset()
        points.forEachIndexed { i, at ->
            projection.toPixels(at, point)
            if (i == 0) path.moveTo(point.x.toFloat(), point.y.toFloat())
            else path.lineTo(point.x.toFloat(), point.y.toFloat())
        }
        routePaint.strokeWidth = 9 * dp
        routePaint.color = if (night) 0xFF10231C.toInt() else android.graphics.Color.WHITE
        canvas.drawPath(path, routePaint)
        routePaint.strokeWidth = 5.5f * dp
        routePaint.color = color
        canvas.drawPath(path, routePaint)
    }

    private fun drawStraightLine(canvas: Canvas, projection: Projection, from: GeoPoint, to: Place?) {
        if (to == null) return
        projection.toPixels(from, point)
        val startX = point.x.toFloat()
        val startY = point.y.toFloat()
        val (x, y) = projection.at(to)
        line.color = if (night) Brass.toArgb() else to.group.color.toArgb()
        canvas.drawLine(startX, startY, x, y, line)
    }

    private fun drawMe(canvas: Canvas, projection: Projection, at: GeoPoint) {
        projection.toPixels(at, point)
        val x = point.x.toFloat()
        val y = point.y.toFloat()
        fill.color = 0x331E78D6
        canvas.drawCircle(x, y, 22 * dp, fill)
        heading?.let {
            fill.color = 0xFF1E78D6.toInt()
            canvas.save()
            canvas.rotate(it, x, y)
            path.reset()
            path.moveTo(x, y - 20 * dp)
            path.lineTo(x - 7.5f * dp, y - 8 * dp)
            path.lineTo(x + 7.5f * dp, y - 8 * dp)
            path.close()
            canvas.drawPath(path, fill)
            canvas.restore()
        }
        fill.color = android.graphics.Color.WHITE
        canvas.drawCircle(x, y, 9.5f * dp, fill)
        fill.color = 0xFF1E78D6.toInt()
        canvas.drawCircle(x, y, 7 * dp, fill)
    }

    override fun onSingleTapConfirmed(event: MotionEvent, mapView: MapView): Boolean {
        val projection = mapView.projection
        val pins = projection.zoomLevel >= PIN_ZOOM
        val hit = places
            .map { place ->
                val (x, y) = projection.at(place)
                val centreY = if (pins) pinCentreY(y, 13 * dp) else y
                place to hypot(event.x - x, event.y - centreY)
            }
            .filter { it.second <= 24 * dp }
            .minByOrNull { it.second }
        onTap(hit?.first)
        return true
    }
}
