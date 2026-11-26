package com.example.engine.validation

import com.example.engine.model.ParameterDefinition

data class ValidationIssue(
    val severity: Severity,
    val message: String,
    val lineHint: Int? = null
) {
    enum class Severity { ERROR, WARNING }
}

data class ScriptValidationResult(
    val isValid: Boolean,
    val issues: List<ValidationIssue>
) {
    val errors: List<ValidationIssue> get() = issues.filter { it.severity == ValidationIssue.Severity.ERROR }
    val warnings: List<ValidationIssue> get() = issues.filter { it.severity == ValidationIssue.Severity.WARNING }
}

object ScriptValidator {

    private val forbiddenPatterns: List<Pair<Regex, String>> = listOf(
        Regex("""\bfetch\s*\(""") to "Network access via fetch() is blocked in the offline rendering sandbox.",
        Regex("""\bXMLHttpRequest\b""") to "Network access via XMLHttpRequest is blocked.",
        Regex("""\bWebSocket\b""") to "WebSocket connections are prohibited in wallpaper scripts.",
        Regex("""\bSeedscapeBridge\b|\bAndroidBridge\b""") to "Direct access to native Android bridges is forbidden.",
        Regex("""\blocalStorage\b|\bsessionStorage\b|\bindexedDB\b""") to "Browser storage APIs are blocked inside the sandbox.",
        Regex("""\bdocument\s*\.\s*cookie\b""") to "Cookie access is prohibited.",
        Regex("""\beval\s*\(""") to "Dynamic eval() execution is disallowed for safety.",
        Regex("""\bnew\s+Function\s*\(""") to "Dynamic Function() constructor is disallowed.",
        Regex("""\bimportScripts\s*\(""") to "External importScripts() is prohibited."
    )

    private val warningPatterns: List<Pair<Regex, String>> = listOf(
        Regex("""while\s*\(\s*true\s*\)""") to "Detected 'while (true)' loop — ensure an explicit exit condition to avoid render timeouts.",
        Regex("""\bMath\.random\s*\(""") to "Use the provided deterministic random() or p.random() instead of Math.random() so seeds reproduce identical artwork."
    )

    fun validateSource(sourceCode: String, parsedParams: List<ParameterDefinition>? = null): ScriptValidationResult {
        val issues = mutableListOf<ValidationIssue>()

        if (sourceCode.isBlank()) {
            issues.add(ValidationIssue(ValidationIssue.Severity.ERROR, "Script source code cannot be empty."))
            return ScriptValidationResult(false, issues)
        }

        if (sourceCode.length > 200_000) {
            issues.add(ValidationIssue(ValidationIssue.Severity.ERROR, "Script exceeds maximum safe size (200 KB)."))
        }

        // Check export signature
        val hasExport = Regex("""\bexport\s+default\b""").containsMatchIn(sourceCode) ||
            Regex("""\bmodule\.exports\s*=""").containsMatchIn(sourceCode)
        if (!hasExport) {
            issues.add(
                ValidationIssue(
                    ValidationIssue.Severity.ERROR,
                    "Script must export a plugin object using 'export default { ... }'."
                )
            )
        }

        // Check required metadata fields
        if (!Regex("""\bid\s*:\s*["'`][^"'`]+["'`]""").containsMatchIn(sourceCode)) {
            issues.add(ValidationIssue(ValidationIssue.Severity.ERROR, "Missing required string property: 'id'."))
        }
        if (!Regex("""\bname\s*:\s*["'`][^"'`]+["'`]""").containsMatchIn(sourceCode)) {
            issues.add(ValidationIssue(ValidationIssue.Severity.ERROR, "Missing required string property: 'name'."))
        }
        if (!Regex("""\brender\s*\(|\brender\s*:\s*function|\bsketch\s*\(|\bsketch\s*:\s*function""").containsMatchIn(sourceCode)) {
            issues.add(
                ValidationIssue(
                    ValidationIssue.Severity.ERROR,
                    "Missing required rendering function: define 'render({ ctx, width, height, params, seed, random })' or 'render({ p, ... })'."
                )
            )
        }

        // Check engine field validity if present
        val engineMatch = Regex("""\bengine\s*:\s*["'`]([^"'`]+)["'`]""").find(sourceCode)
        if (engineMatch != null) {
            val eng = engineMatch.groupValues[1].trim().lowercase()
            if (eng !in setOf("canvas2d", "p5", "p5js")) {
                issues.add(
                    ValidationIssue(
                        ValidationIssue.Severity.ERROR,
                        "Unsupported engine '$eng'. Supported engines are 'canvas2d' and 'p5'."
                    )
                )
            }
        } else {
            issues.add(
                ValidationIssue(
                    ValidationIssue.Severity.WARNING,
                    "No 'engine' specified; defaulting to 'canvas2d'."
                )
            )
        }

        // Security checks with approximate line numbers
        val lines = sourceCode.lines()
        for ((regex, msg) in forbiddenPatterns) {
            val matchLine = lines.indexOfFirst { regex.containsMatchIn(it) }
            if (matchLine >= 0) {
                issues.add(ValidationIssue(ValidationIssue.Severity.ERROR, msg, matchLine + 1))
            }
        }

        for ((regex, msg) in warningPatterns) {
            val matchLine = lines.indexOfFirst { regex.containsMatchIn(it) }
            if (matchLine >= 0) {
                issues.add(ValidationIssue(ValidationIssue.Severity.WARNING, msg, matchLine + 1))
            }
        }

        // Balanced braces quick syntax sanity check
        val braceBalance = checkBalancedDelimiters(sourceCode)
        if (braceBalance != null) {
            issues.add(ValidationIssue(ValidationIssue.Severity.ERROR, braceBalance))
        }

        // Validate parameter definitions if parsed
        parsedParams?.let { params ->
            val seenIds = mutableSetOf<String>()
            for (param in params) {
                if (!seenIds.add(param.id)) {
                    issues.add(
                        ValidationIssue(
                            ValidationIssue.Severity.ERROR,
                            "Duplicate parameter id '${param.id}'."
                        )
                    )
                }
                if (param.min > param.max) {
                    issues.add(
                        ValidationIssue(
                            ValidationIssue.Severity.ERROR,
                            "Parameter '${param.id}' has min (${param.min}) greater than max (${param.max})."
                        )
                    )
                }
                if (param.step <= 0.0) {
                    issues.add(
                        ValidationIssue(
                            ValidationIssue.Severity.WARNING,
                            "Parameter '${param.id}' should have a positive step value."
                        )
                    )
                }
            }
        }

        val hasErrors = issues.any { it.severity == ValidationIssue.Severity.ERROR }
        return ScriptValidationResult(isValid = !hasErrors, issues = issues)
    }

    private fun checkBalancedDelimiters(source: String): String? {
        var curly = 0
        var paren = 0
        var bracket = 0
        var inSingle = false
        var inDouble = false
        var inTemplate = false
        var inLineComment = false
        var inBlockComment = false
        var i = 0
        while (i < source.length) {
            val c = source[i]
            val next = source.getOrNull(i + 1)

            if (inLineComment) {
                if (c == '\n') inLineComment = false
                i++
                continue
            }
            if (inBlockComment) {
                if (c == '*' && next == '/') {
                    inBlockComment = false
                    i += 2
                    continue
                }
                i++
                continue
            }
            if (inSingle) {
                if (c == '\\') { i += 2; continue }
                if (c == '\'') inSingle = false
                i++
                continue
            }
            if (inDouble) {
                if (c == '\\') { i += 2; continue }
                if (c == '"') inDouble = false
                i++
                continue
            }
            if (inTemplate) {
                if (c == '\\') { i += 2; continue }
                if (c == '`') inTemplate = false
                i++
                continue
            }

            when {
                c == '/' && next == '/' -> { inLineComment = true; i += 2; continue }
                c == '/' && next == '*' -> { inBlockComment = true; i += 2; continue }
                c == '\'' -> inSingle = true
                c == '"' -> inDouble = true
                c == '`' -> inTemplate = true
                c == '{' -> curly++
                c == '}' -> curly--
                c == '(' -> paren++
                c == ')' -> paren--
                c == '[' -> bracket++
                c == ']' -> bracket--
            }
            if (curly < 0) return "Unexpected closing brace '}'."
            if (paren < 0) return "Unexpected closing parenthesis ')'."
            if (bracket < 0) return "Unexpected closing bracket ']'."
            i++
        }
        return when {
            curly != 0 -> "Unclosed curly brace '{' in script."
            paren != 0 -> "Unclosed parenthesis '(' in script."
            bracket != 0 -> "Unclosed bracket '[' in script."
            else -> null
        }
    }
}
