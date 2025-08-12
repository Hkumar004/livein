package com.livein.tenant.core.utils

import java.text.Normalizer
import java.util.Locale

object NameUtils {

    /**
     * Extracts initials from a full name.
     * - Handles middle names
     * - Handles hyphenated last names
     * - Removes accents and diacritics
     * - Ignores empty or null input
     */
    fun getInitials(name: String?): String {
        if (name.isNullOrBlank()) return ""

        // Normalize: remove accents & trim spaces
        val cleanName = Normalizer.normalize(name.trim(), Normalizer.Form.NFD)
            .replace("\\p{M}".toRegex(), "") // remove diacritics
            .replace("[^a-zA-Z\\s-]".toRegex(), "") // remove special chars except spaces & hyphens

        // Split by spaces and hyphens, keep only non-empty
        val parts = cleanName.split("[\\s-]+".toRegex())
            .filter { it.isNotBlank() }

        // Take first char of each part, uppercase
        return parts.joinToString("") { it.first().toString().uppercase(Locale.getDefault()) }
    }
}
