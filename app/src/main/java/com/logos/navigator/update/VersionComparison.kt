package com.logos.navigator.update

private val versionPattern = Regex("^(\\d+)\\.(\\d+)\\.(\\d+)(?:-[A-Za-z0-9.-]+)?$")
private val apkAssetPattern = Regex("^logos-guide-(\\d+\\.\\d+\\.\\d+(?:-[A-Za-z0-9.-]+)?)\\.apk$")

internal data class VersionedApkAsset(val versionName: String, val assetName: String)

/**
 * Resolve the release APK from its tag when the tag is versioned, or from its exact APK asset
 * filename when legacy release tags such as "release" do not carry a comparable version.
 * Ambiguous or malformed metadata is rejected rather than being reported as "up to date".
 */
internal fun resolveVersionedApkAsset(tagName: String, assetNames: List<String>): VersionedApkAsset? {
    val tagVersion = tagName.removePrefix("v")
    if (parseVersion(tagVersion) != null) {
        val expectedAssetName = "logos-guide-$tagVersion.apk"
        return if (assetNames.count { it == expectedAssetName } == 1) {
            VersionedApkAsset(tagVersion, expectedAssetName)
        } else {
            null
        }
    }

    val candidates = assetNames.mapNotNull { assetName ->
        val match = apkAssetPattern.matchEntire(assetName) ?: return@mapNotNull null
        val versionName = match.groupValues[1]
        if (parseVersion(versionName) == null) null else VersionedApkAsset(versionName, assetName)
    }
    return candidates.singleOrNull()
}

internal fun isNewerVersion(candidate: String, current: String): Boolean {
    val candidateParts = parseVersion(candidate) ?: return false
    val currentParts = parseVersion(current) ?: return false

    for (index in candidateParts.indices) {
        if (candidateParts[index] != currentParts[index]) {
            return candidateParts[index] > currentParts[index]
        }
    }
    return false
}

private fun parseVersion(value: String): IntArray? {
    val match = versionPattern.matchEntire(value) ?: return null
    val parts = IntArray(3)
    for (index in 1..3) {
        parts[index - 1] = match.groupValues[index].toIntOrNull() ?: return null
    }
    return parts
}
