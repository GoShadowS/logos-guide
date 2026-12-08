package com.logos.navigator.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionComparisonTest {
    @Test
    fun releaseUpdateIsNewerThanPreviousOpenDoorsVersion() {
        assertTrue(isNewerVersion("1.1.0-release", "1.0.0-opendoors"))
    }

    @Test
    fun comparesNumericVersionComponents() {
        assertTrue(isNewerVersion("1.2.0-release", "1.1.9-release"))
        assertFalse(isNewerVersion("1.1.9-release", "1.2.0-release"))
    }

    @Test
    fun equalNumericVersionsDoNotTriggerAnUpdate() {
        assertFalse(isNewerVersion("1.1.0-release", "1.1.0-opendoors"))
    }

    @Test
    fun unversionedReleaseTagUsesItsSingleVersionedApkAsset() {
        val asset = resolveVersionedApkAsset(
            tagName = "release",
            assetNames = listOf(
                "logos-guide-1.2.0-release.apk",
                "logos-guide-1.2.0-release.apk.intoto.jsonl",
            ),
        )

        assertEquals(VersionedApkAsset("1.2.0-release", "logos-guide-1.2.0-release.apk"), asset)
        assertTrue(isNewerVersion(requireNotNull(asset).versionName, "1.1.0-release"))
    }

    @Test
    fun legacyReleaseAssetIsComparedInsteadOfTreatingUnversionedTagAsUpToDate() {
        val asset = resolveVersionedApkAsset(
            tagName = "release",
            assetNames = listOf("logos-guide-1.0.0-opendoors.apk"),
        )

        assertEquals(VersionedApkAsset("1.0.0-opendoors", "logos-guide-1.0.0-opendoors.apk"), asset)
        assertFalse(isNewerVersion(requireNotNull(asset).versionName, "1.1.0-release"))
    }

    @Test
    fun versionedReleaseTagRequiresItsExactApkAsset() {
        assertEquals(
            VersionedApkAsset("1.2.0-release", "logos-guide-1.2.0-release.apk"),
            resolveVersionedApkAsset(
                tagName = "v1.2.0-release",
                assetNames = listOf("logos-guide-1.2.0-release.apk"),
            ),
        )
        assertNull(
            resolveVersionedApkAsset(
                tagName = "1.2.0-release",
                assetNames = listOf("logos-guide-1.2.1-release.apk"),
            ),
        )
        assertNull(
            resolveVersionedApkAsset(
                tagName = "1.2.0-release",
                assetNames = listOf("logos-guide-1.2.0-release.apk", "logos-guide-1.2.0-release.apk"),
            ),
        )
    }

    @Test
    fun invalidOrAmbiguousReleaseAssetMetadataIsRejected() {
        assertNull(resolveVersionedApkAsset("release", listOf("logos-guide-latest.apk")))
        assertNull(
            resolveVersionedApkAsset(
                "release",
                listOf("logos-guide-1.2.0.apk", "logos-guide-2.0.0.apk"),
            ),
        )
    }

    @Test
    fun malformedVersionsAreNotConsideredNewer() {
        assertFalse(isNewerVersion("latest", "1.0.0-opendoors"))
        assertFalse(isNewerVersion("1.1.0-release", "unknown"))
    }
}
