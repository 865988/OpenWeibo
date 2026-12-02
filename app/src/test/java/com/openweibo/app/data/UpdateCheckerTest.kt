package com.openweibo.app.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckerTest {

    @Test
    fun newerVersionsAreDetected() {
        assertTrue(UpdateChecker.isNewerVersion("v0.14.0", "0.13.0"))
        assertTrue(UpdateChecker.isNewerVersion("0.13.1", "0.13.0"))
        assertTrue(UpdateChecker.isNewerVersion("v1.0.0", "0.99.9"))
        assertTrue(UpdateChecker.isNewerVersion("v0.13.0.1", "0.13.0"))
    }

    @Test
    fun sameOrOlderVersionsAreNotNewer() {
        assertFalse(UpdateChecker.isNewerVersion("v0.13.0", "0.13.0"))
        assertFalse(UpdateChecker.isNewerVersion("0.12.9", "0.13.0"))
        assertFalse(UpdateChecker.isNewerVersion("v0.13.0", "v0.13.0"))
    }

    @Test
    fun downloadUrlValidationAllowsOnlyTrustedGitHubHttps() {
        assertTrue(
            UpdateChecker.isTrustedGitHubDownloadUrl(
                "https://github.com/865988/OpenWeibo/releases/download/v0.14.0/app-release.apk"
            )
        )
        assertTrue(
            UpdateChecker.isTrustedGitHubDownloadUrl(
                "https://objects.githubusercontent.com/github-production-release-asset/123"
            )
        )
        assertFalse(UpdateChecker.isTrustedGitHubDownloadUrl("http://github.com/865988/OpenWeibo"))
        assertFalse(UpdateChecker.isTrustedGitHubDownloadUrl("https://evilgithub.com/app.apk"))
        assertFalse(UpdateChecker.isTrustedGitHubDownloadUrl("https://example.com/app.apk"))
    }
}
