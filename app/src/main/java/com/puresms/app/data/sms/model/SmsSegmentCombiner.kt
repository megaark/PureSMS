package com.puresms.app.data.sms.model

/** SMS segments are already in radio/provider order when supplied by Android's SMS intent API. */
fun combineSmsSegments(segments: List<String>): String = segments.joinToString(separator = "")
