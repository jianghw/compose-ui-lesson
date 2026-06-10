package com.kmp.netmonitor.engine

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PatternMatcherTest {

    // --- matchesHost 测试 ---

    @Test
    fun wildcardPrefix_matchesSubdomain() {
        assertTrue(PatternMatcher.matchesHost("*.example.com", "sub.example.com"))
    }

    @Test
    fun wildcardPrefix_matchesDeepSubdomain() {
        assertTrue(PatternMatcher.matchesHost("*.example.com", "a.b.example.com"))
    }

    @Test
    fun wildcardPrefix_notMatchesRootDomain() {
        assertFalse(PatternMatcher.matchesHost("*.example.com", "example.com"))
    }

    @Test
    fun wildcardPrefix_notMatchesDifferentDomain() {
        assertFalse(PatternMatcher.matchesHost("*.example.com", "evil.com"))
    }

    @Test
    fun wildcardSuffix_matchesAnyPrefix() {
        assertTrue(PatternMatcher.matchesHost("api.*", "api.example.com"))
    }

    @Test
    fun exactMatch_sameHost() {
        assertTrue(PatternMatcher.matchesHost("api.example.com", "api.example.com"))
    }

    @Test
    fun exactMatch_differentHost() {
        assertFalse(PatternMatcher.matchesHost("api.example.com", "other.example.com"))
    }

    @Test
    fun bareStar_matchesEverything() {
        assertTrue(PatternMatcher.matchesHost("*", "anything.com"))
    }

    // --- matchesPath 测试 ---

    @Test
    fun exactPath_match() {
        assertTrue(PatternMatcher.matchesPath("/api/users", "/api/users"))
    }

    @Test
    fun exactPath_noMatch() {
        assertFalse(PatternMatcher.matchesPath("/api/users", "/api/posts"))
    }

    @Test
    fun singleWildcard_match() {
        assertTrue(PatternMatcher.matchesPath("/api/*/detail", "/api/users/detail"))
    }

    @Test
    fun singleWildcard_noMatch() {
        assertFalse(PatternMatcher.matchesPath("/api/*/detail", "/api/users/list"))
    }

    @Test
    fun doubleWildcard_match() {
        assertTrue(PatternMatcher.matchesPath("/api/**", "/api/v1/users/123"))
    }

    @Test
    fun doubleWildcard_matchRoot() {
        assertTrue(PatternMatcher.matchesPath("/**", "/anything/at/all"))
    }

    @Test
    fun bareStarPath_matchesEverything() {
        assertTrue(PatternMatcher.matchesPath("*", "/any/path"))
    }

    @Test
    fun emptyPattern_matchesEverything() {
        assertTrue(PatternMatcher.matchesPath("", "/any/path"))
    }

    @Test
    fun emptyPatternHost_matchesEverything() {
        assertTrue(PatternMatcher.matchesHost("", "any.host.com"))
    }
}
