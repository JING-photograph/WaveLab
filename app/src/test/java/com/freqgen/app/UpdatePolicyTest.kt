package com.freqgen.app

import org.junit.Assert.*
import org.junit.Test

class UpdatePolicyTest {
    private val hour = 3_600_000L
    private val now = 1_800_000_000_000L

    @Test fun coldStartAndSuccessCooldown() {
        assertTrue(UpdatePolicy().checkDue(now))
        val policy = UpdatePolicy(checkedAt = now)
        assertFalse(policy.checkDue(now + 24 * hour - 1))
        assertTrue(policy.checkDue(now + 24 * hour))
        assertTrue(policy.checkDue(now - 1))
    }

    @Test fun failureRetriesOnlyAfterSixHours() {
        val policy = UpdatePolicy(checkedAt = now, failed = true)
        assertFalse(policy.checkDue(now + 6 * hour - 1))
        assertTrue(policy.checkDue(now + 6 * hour))
    }

    @Test fun closingKeepsBadgeButNeverRepeatsSameVersion() {
        val policy = UpdatePolicy(reminded = "1.0")
        assertFalse(policy.reminderDue("1.0"))
        assertTrue(policy.reminderDue("1.1"))
        assertTrue(policy.showBadge("1.0"))
    }

    @Test fun ignoreSurvivesCooldownButNewReleaseCanNotify() {
        val policy = UpdatePolicy(ignored = "1.0")
        assertFalse(policy.reminderDue("1.0"))
        assertFalse(policy.showBadge("1.0"))
        assertTrue(policy.reminderDue("1.1"))
    }

    @Test fun disabledMeansNoNetworkOrHints() {
        val policy = UpdatePolicy(enabled = false)
        assertFalse(policy.checkDue(now))
        assertFalse(policy.reminderDue("1.0"))
        assertFalse(policy.showBadge("1.0"))
    }
}
