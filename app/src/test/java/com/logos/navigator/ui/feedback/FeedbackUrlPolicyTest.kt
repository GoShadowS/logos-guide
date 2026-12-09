package com.logos.navigator.ui.feedback

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedbackUrlPolicyTest {
    @Test
    fun allowsOnlyTheHttpsFeedbackEntryPageOnTheOfficialHost() {
        listOf(
            FeedbackUrlPolicy.ENTRY_URL,
            "https://LOGOS-GUIDE.RU:443/feedback",
        ).forEach { assertTrue("$it should be allowed", FeedbackUrlPolicy.allows(it)) }
    }

    @Test
    fun rejectsOtherPathsHostsPortsSchemesAndMalformedAuthorities() {
        listOf(
            "https://logos-guide.ru/",
            "https://logos-guide.ru/consent",
            "https://logos-guide.ru/feedback/",
            "https://logos-guide.ru/feedback?next=https://example.com",
            "https://logos-guide.ru/feedback#form",
            "http://logos-guide.ru/feedback",
            "https://www.logos-guide.ru/feedback",
            "https://logos-guide.ru.evil.example/feedback",
            "https://evil.example/logos-guide.ru/feedback",
            "https://logos-guide.ru@evil.example/feedback",
            "https://user@logos-guide.ru/feedback",
            "https://logos-guide.ru:8443/feedback",
            "https:/feedback",
            "javascript:alert(1)",
            "file:///feedback",
            "not a URL",
        ).forEach { assertFalse("$it should be rejected", FeedbackUrlPolicy.allows(it)) }
    }
}
