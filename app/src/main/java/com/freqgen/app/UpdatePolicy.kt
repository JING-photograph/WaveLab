package com.freqgen.app

private const val HOUR = 3_600_000L

internal data class UpdatePolicy(
    val enabled: Boolean = true,
    val checkedAt: Long = 0,
    val failed: Boolean = false,
    val ignored: String? = null,
    val reminded: String? = null,
) {
    // A clock rollback should never suppress updates indefinitely.
    private fun elapsed(now: Long, since: Long, hours: Int) =
        since <= 0 || now < since || now - since >= hours * HOUR

    fun checkDue(now: Long) = enabled && elapsed(now, checkedAt, if (failed) 6 else 24)

    fun showBadge(version: String) = enabled && ignored != version

    fun reminderDue(version: String) = showBadge(version) && reminded != version
}
