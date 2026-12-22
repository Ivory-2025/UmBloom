package com.umbloom.app.ui.map

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import com.umbloom.app.R
import com.umbloom.app.data.Place
import com.umbloom.app.ui.theme.PinBus
import com.umbloom.app.ui.theme.PinCollege
import com.umbloom.app.ui.theme.PinFaculty
import com.umbloom.app.ui.theme.PinLandmark
import com.umbloom.app.ui.theme.PinOther
import com.umbloom.app.ui.theme.PinRecycling
import java.util.Locale

/** The kinds of place shown on the map, each with its filter name, pin colour and icon. */
enum class PlaceGroup(
    val filterName: String,
    val singleName: String,
    val color: Color,
    @param:DrawableRes val icon: Int
) {
    FACULTY("Faculties", "Faculty", PinFaculty, R.drawable.ic_map_faculty),
    COLLEGE("Colleges", "Residential college", PinCollege, R.drawable.ic_map_college),
    BUS("Bus stops", "Shuttle bus stop", PinBus, R.drawable.ic_map_bus),
    LANDMARK("Landmarks", "Landmark", PinLandmark, R.drawable.ic_map_landmark),
    RECYCLING("Recycling", "Recycling point", PinRecycling, R.drawable.ic_map_recycling),
    OTHER("Other", "Campus place", PinOther, R.drawable.ic_map_other)
}

val Place.group: PlaceGroup
    get() = when (type) {
        "faculty", "academy" -> PlaceGroup.FACULTY
        "residential_college" -> PlaceGroup.COLLEGE
        "bus_stop" -> PlaceGroup.BUS
        "landmark" -> PlaceGroup.LANDMARK
        else -> if (type.startsWith("recycling")) PlaceGroup.RECYCLING else PlaceGroup.OTHER
    }

private val shortForm = Regex("\\(([A-Za-z0-9]{2,8})\\)\\s*$")

/** A name short enough for a map label, such as "FSKTM", "KK8", "Law" or "Central Library". */
val Place.shortName: String
    get() = shortForm.find(name)?.groupValues?.get(1)
        ?: name.substringBefore(" (")
            .removePrefix("Bus stop - ")
            .removePrefix("Faculty of ")
            .removePrefix("Universiti Malaya ")

/** Matches the name, the code or the kind of place. */
fun Place.matches(query: String): Boolean {
    val q = query.trim()
    return name.contains(q, ignoreCase = true) ||
        code.contains(q, ignoreCase = true) ||
        group.singleName.contains(q, ignoreCase = true)
}

fun distanceText(metres: Double): String =
    if (metres < 995) "${(metres / 10).toInt() * 10} m"
    else String.format(Locale.US, "%.1f km", metres / 1000)
