package com.splitandmerge.mkvslice.ui.cleanup

import com.splitandmerge.mkvslice.data.db.entity.CleanupPatternEntity
import com.splitandmerge.mkvslice.domain.cleanup.DEFAULT_CLEANUP_PATTERNS
import com.splitandmerge.mkvslice.ui.rename.RegexStep
import com.splitandmerge.mkvslice.ui.rename.getRegexChainSteps

/** The rules that come with the app, in plain words: a name, and what they find. */
private val builtInWords = mapOf(
    "url_prefix" to ("Site names at the start" to "www.site.com -"),
    "resolution" to ("Resolution" to "2160p, 1080p, 720p"),
    "codec" to ("Video codec" to "x264, HEVC, AV1"),
    "audio" to ("Audio format" to "AAC, DTS, Atmos"),
    "source" to ("Source" to "BluRay, WEB-DL"),
    "hdr" to ("HDR words" to "HDR10, DV"),
    "markers" to ("Version words" to "Dual, repack, extended"),
    "release_group" to ("Group name at the end" to "-GROUP"),
    "dots_to_spaces" to ("Dots to spaces" to "Sample.Film becomes Sample Film"),
    "wrap_year" to ("Brackets around the year" to "2025 becomes (2025)"),
    "collapse_ws" to ("Extra spaces" to "Several spaces become one"),
    "trim_punct" to ("Signs at the end" to "Dashes, dots and lines")
)

private val shipped = DEFAULT_CLEANUP_PATTERNS.associateBy { it.id }

/** A name the user gave wins over the app's own words. */
internal fun ruleTitle(rule: CleanupPatternEntity): String =
    builtInWords[rule.id]?.first?.takeIf { rule.label == shipped[rule.id]?.label } ?: rule.label.ifEmpty { rule.regex }

/** What the rule finds. A changed rule shows its pattern, because the app's words no longer fit. */
internal fun ruleHint(rule: CleanupPatternEntity): String {
    val original = shipped[rule.id]
    if (original != null && original.regex == rule.regex && original.replacement == rule.replacement) {
        return builtInWords.getValue(rule.id).second
    }
    return patternText(rule)
}

internal fun patternText(rule: CleanupPatternEntity): String =
    if (rule.replacement.isEmpty()) rule.regex else "${rule.regex} → \"${rule.replacement}\""

/** What is wrong with a pattern, or null when it can be used. */
internal fun patternError(pattern: String): String? = try {
    Regex(pattern)
    null
} catch (e: Exception) {
    "This pattern can't be used: ${e.message?.lineSequence()?.first() ?: "it is not complete"}"
}

/** A name on its way through the rules, and what was done to get it. */
internal data class NameStep(val name: String, val what: String)

/** Only the steps that changed something, from the name as it is typed to the one that comes out. */
internal fun nameSteps(fileName: String, patterns: List<CleanupPatternEntity>): List<NameStep> {
    val base = baseOf(fileName)
    val steps = mutableListOf(NameStep(fileName, "Start"))
    if (base != fileName) steps += NameStep(base, "Ending set aside")
    val matched = matchedRules(fileName, patterns)
    matched.forEach { steps += NameStep(it.outputAfter, it.label) }
    val last = steps.last().name
    if (last.trim() != last) steps += NameStep(last.trim(), "Spaces at the ends removed")
    return steps
}

internal fun matchedRules(fileName: String, patterns: List<CleanupPatternEntity>): List<RegexStep> =
    getRegexChainSteps(baseOf(fileName), patterns).filter { it.didModify }

/** The words a rule found in the name it was given. */
internal fun foundText(step: RegexStep): String {
    val found = Regex(step.regex, RegexOption.IGNORE_CASE).findAll(step.inputBefore).map { it.value }.filter { it.isNotEmpty() }.distinct().toList()
    return if (found.all { it.isBlank() }) "Found spaces" else "Found " + found.filter { it.isNotBlank() }.joinToString { "\"${it.trim()}\"" }
}

/** Where in the typed name the rules find something to remove. */
internal fun removedRanges(fileName: String, patterns: List<CleanupPatternEntity>): List<IntRange> {
    val base = baseOf(fileName)
    val removing = patterns.filter { it.enabled && it.replacement.isEmpty() }
    return removing.flatMap { rule ->
        if (patternError(rule.regex) != null) emptyList()
        else Regex(rule.regex, RegexOption.IGNORE_CASE).findAll(base).filter { it.value.isNotBlank() }.map { it.range }.toList()
    }
}

/** The name with the ending it came with, or nothing when the rules leave nothing. */
internal fun withEnding(cleaned: String, fileName: String): String =
    if (cleaned.isEmpty()) "" else cleaned + fileName.removePrefix(baseOf(fileName))

private fun baseOf(fileName: String): String {
    val dot = fileName.lastIndexOf('.')
    return if (dot > 0) fileName.substring(0, dot) else fileName
}
