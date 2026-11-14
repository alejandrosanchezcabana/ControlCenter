package dev.controlcenter.launcher.notifications

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DotRuleTest {

    @Test
    fun `a normal notification earns a dot`() = assertTrue(DotRule.counts(ongoing = false, canShowBadge = true))

    @Test
    fun `ongoing notifications don't`() = assertFalse(DotRule.counts(ongoing = true, canShowBadge = true))

    @Test
    fun `channels with badges off don't`() = assertFalse(DotRule.counts(ongoing = false, canShowBadge = false))
}
