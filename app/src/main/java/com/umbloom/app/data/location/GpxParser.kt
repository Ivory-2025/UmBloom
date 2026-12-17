package com.umbloom.app.data.location

import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.InputStream
import java.time.Instant

object GpxParser {
    fun parse(input: InputStream): List<LocationSample> {
        val parser = Xml.newPullParser()
        parser.setInput(input, null)

        val out = mutableListOf<LocationSample>()
        var lat = 0.0
        var lng = 0.0
        var inPoint = false
        var readingTime = false

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "trkpt" -> {
                        inPoint = true
                        lat = parser.getAttributeValue(null, "lat").toDouble()
                        lng = parser.getAttributeValue(null, "lon").toDouble()
                    }
                    "time" -> readingTime = inPoint
                }
                XmlPullParser.TEXT -> if (readingTime) {
                    val t = Instant.parse(parser.text.trim()).toEpochMilli()
                    out += LocationSample(lat, lng, 5f, t)
                    readingTime = false
                }
                XmlPullParser.END_TAG -> if (parser.name == "trkpt") inPoint = false
            }
            event = parser.next()
        }
        return out
    }
}
