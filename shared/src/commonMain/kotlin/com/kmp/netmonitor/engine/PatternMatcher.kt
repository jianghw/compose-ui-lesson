package com.kmp.netmonitor.engine

object PatternMatcher {

    fun matchesHost(pattern: String, host: String): Boolean {
        if (pattern.isEmpty() || pattern == "*") return true
        if (!pattern.contains("*")) return pattern == host

        return when {
            pattern.startsWith("*.") -> {
                val suffix = pattern.substring(2)
                host.endsWith("." + suffix)
            }
            pattern.endsWith(".*") -> {
                val prefix = pattern.dropLast(2)
                host.startsWith(prefix + ".")
            }
            else -> {
                val regex = pattern
                    .replace(".", "\\.")
                    .replace("*", ".*")
                    .toRegex()
                regex.matches(host)
            }
        }
    }

    fun matchesPath(pattern: String, path: String): Boolean {
        if (pattern.isEmpty() || pattern == "*") return true
        if (!pattern.contains("*")) return pattern == path

        val regexPattern = buildString {
            var i = 0
            while (i < pattern.length) {
                if (pattern[i] == '*') {
                    if (i + 1 < pattern.length && pattern[i + 1] == '*') {
                        append(".*")
                        i += 2
                    } else {
                        append("[^/]*")
                        i += 1
                    }
                } else {
                    val ch = pattern[i]
                    if (ch in setOf('.', '+', '?', '^', '$', '(', ')', '|', '[', ']', '{', '}', '\\')) {
                        append("\\")
                    }
                    append(ch)
                    i += 1
                }
            }
        }

        return regexPattern.toRegex().matches(path)
    }
}
