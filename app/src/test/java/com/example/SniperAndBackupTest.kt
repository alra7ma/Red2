package com.example

import com.example.data.MonitorRepository
import com.example.model.MonitorTarget
import com.example.model.SniperRule
import com.example.util.LocalBackupHelper
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SniperAndBackupTest {

    @Test
    fun `sniper rule disabled or empty conditions never triggers`() {
        assertFalse(SniperRule(enabled = true, targetCount = null, minJumpDelta = null).hasCondition)
        assertFalse(SniperRule(enabled = true, targetCount = 0, minJumpDelta = -1).hasCondition)
        assertTrue(SniperRule(enabled = true, targetCount = 100).hasCondition)
        assertTrue(SniperRule(enabled = true, minJumpDelta = 5).hasCondition)

        assertNull(
            MonitorRepository.evaluateSniperRule(
                rule = SniperRule(enabled = false, targetCount = 100, minJumpDelta = 5),
                previousCount = 90,
                newCount = 120,
                delta = 30,
            )
        )
        assertNull(
            MonitorRepository.evaluateSniperRule(
                rule = SniperRule(enabled = true, targetCount = null, minJumpDelta = null),
                previousCount = 90,
                newCount = 120,
                delta = 30,
            )
        )
    }

    @Test
    fun `sniper rule triggers on target threshold crossing and repeat increase only`() {
        val rule = SniperRule(enabled = true, targetCount = 200)

        // Crossing from below 200 to >= 200
        val crossed = MonitorRepository.evaluateSniperRule(rule, previousCount = 195, newCount = 200, delta = 5)
        assertNotNull(crossed)
        assertTrue(crossed!!.contains("200"))

        // Subsequent increase above target triggers
        val increasedAgain = MonitorRepository.evaluateSniperRule(rule, previousCount = 200, newCount = 204, delta = 4)
        assertNotNull(increasedAgain)

        // Unchanged reading above target does NOT repeatedly ring
        val unchanged = MonitorRepository.evaluateSniperRule(rule, previousCount = 204, newCount = 204, delta = 0)
        assertNull(unchanged)

        // Decrease while still above target does NOT trigger target rule
        val decreased = MonitorRepository.evaluateSniperRule(rule, previousCount = 210, newCount = 205, delta = -5)
        assertNull(decreased)

        // Baseline reading already >= target triggers
        val baseline = MonitorRepository.evaluateSniperRule(rule, previousCount = null, newCount = 210, delta = 0)
        assertNotNull(baseline)
    }

    @Test
    fun `sniper rule triggers on sudden jump delta and combines reasons`() {
        val jumpOnlyRule = SniperRule(enabled = true, minJumpDelta = 10)

        assertNull(MonitorRepository.evaluateSniperRule(jumpOnlyRule, previousCount = null, newCount = 150, delta = 0))
        assertNull(MonitorRepository.evaluateSniperRule(jumpOnlyRule, previousCount = 150, newCount = 158, delta = 8))

        val jumped = MonitorRepository.evaluateSniperRule(jumpOnlyRule, previousCount = 150, newCount = 160, delta = 10)
        assertNotNull(jumped)
        assertTrue(jumped!!.contains("+10"))

        val combinedRule = SniperRule(enabled = true, targetCount = 155, minJumpDelta = 10)
        val combined = MonitorRepository.evaluateSniperRule(combinedRule, previousCount = 148, newCount = 160, delta = 12)
        assertNotNull(combined)
        assertTrue(combined!!.contains("155"))
        assertTrue(combined.contains("+12"))
    }

    @Test
    fun `local backup parse rejects blank input and constants remain consistent`() {
        assertNull(LocalBackupHelper.parse(""))
        assertNull(LocalBackupHelper.parse("   "))
        assertTrue(MonitorTarget.AVAILABLE_INTERVALS_SECONDS.contains(60))
    }
}
