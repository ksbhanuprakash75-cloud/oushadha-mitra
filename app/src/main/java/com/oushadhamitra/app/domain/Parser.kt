package com.oushadhamitra.app.domain
data class Parsed(val fields: Map<String, String>, val warnings: List<String>)

fun parse(text: String): Parsed {
    val fields = mutableMapOf<String, String>()
    val warnings = mutableListOf<String>()
    for (key in
        listOf(
            "Patient",
            "Medicine",
            "Dosage",
            "Frequency",
            "Interval minutes",
            "Times",
            "Start",
            "End",
            "Duration",
            "Food",
            "Instructions",
            "Dates",
            "Weekdays",
            "Offset minutes",
        )) {
        val matches =
            Regex("(?im)^[ \\t]*$key[ \\t]*:[ \\t]*(.*)$")
                .findAll(text)
                .map { it.groupValues[1].trim() }
                .toList()
        if (matches.size == 1 && matches.first().isNotEmpty()) fields[key] = matches.first()
        else if (matches.size > 1) warnings.add("Ambiguous $key — enter manually")
        else if (
            key in listOf("Patient", "Medicine", "Dosage", "Frequency", "Times", "Start", "End")
        )
            warnings.add("Missing $key")
    }
    if (fields["Frequency"] !in Mode.entries.map { it.name })
        warnings.add("Choose a verified recurrence. No timing assumed.")
    return Parsed(fields, warnings)
}
