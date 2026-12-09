package com.logos.navigator.navigation

import com.logos.navigator.data.model.NavNode
import com.logos.navigator.data.model.RouteAction
import com.logos.navigator.data.model.RouteInstruction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class SiteTransitionTimeEstimatorTest {
    @Test
    fun baseTransitionCostsMatchSiteEstimates() {
        val time = LocalDateTime.of(2026, 1, 15, 8, 0)
        assertEquals(45, SiteTransitionTimeEstimator.estimate("lift", time).baseSeconds)
        assertEquals(30, SiteTransitionTimeEstimator.estimate("stairs-west", time).baseSeconds)
        assertEquals(0, SiteTransitionTimeEstimator.estimate(null, time).totalSeconds)
    }

    @Test
    fun crowdCostsApplyBeforeClassButNotOnSundayOrFixedHoliday() {
        val beforeClass = LocalDateTime.of(2026, 1, 15, 8, 55)
        assertEquals(60, SiteTransitionTimeEstimator.estimate("lift", beforeClass).crowdSeconds)
        assertEquals(30, SiteTransitionTimeEstimator.estimate("stairs-middle", beforeClass).crowdSeconds)
        assertEquals(15, SiteTransitionTimeEstimator.estimate("stairs-west", beforeClass).crowdSeconds)
        assertEquals(15, SiteTransitionTimeEstimator.estimate("stairs-north", beforeClass).crowdSeconds)

        assertEquals(
            0,
            SiteTransitionTimeEstimator.estimate("lift", LocalDateTime.of(2026, 1, 18, 8, 55)).crowdSeconds,
        )
        assertEquals(
            0,
            SiteTransitionTimeEstimator.estimate("lift", LocalDateTime.of(2026, 1, 1, 8, 55)).crowdSeconds,
        )
    }

    @Test
    fun classAndLunchWindowsMatchSiteBellSchedule() {
        assertFalse(SiteTransitionTimeEstimator.isCrowdMoment(LocalDateTime.of(2026, 1, 15, 9, 10)))
        assertTrue(SiteTransitionTimeEstimator.isCrowdMoment(LocalDateTime.of(2026, 1, 15, 12, 15)))
        assertTrue(SiteTransitionTimeEstimator.isCrowdMoment(LocalDateTime.of(2026, 1, 15, 14, 15)))
        assertFalse(SiteTransitionTimeEstimator.isCrowdMoment(LocalDateTime.of(2026, 1, 15, 15, 0)))
        assertFalse(SiteTransitionTimeEstimator.isCrowdMoment(LocalDateTime.of(2026, 1, 12, 9, 10)))
        assertTrue(SiteTransitionTimeEstimator.isCrowdMoment(LocalDateTime.of(2026, 1, 12, 13, 0)))
    }

    @Test
    fun estimateAddsTransitionCostToWalkingTime() {
        val at = LocalDateTime.of(2026, 1, 15, 8, 0)
        assertEquals(8.0, SiteTransitionTimeEstimator.routeWalkingSeconds(10.0, 4.5), 0.001)
        assertEquals(
            145.0,
            SiteTransitionTimeEstimator.routeSeconds(
                walkingDistanceMeters = 125.0,
                walkingSpeedKmh = 4.5,
                transferKind = "lift",
                at = at,
            ),
            0.001,
        )
        assertEquals(
            3,
            SiteTransitionTimeEstimator.minutes(
                walkingDistanceMeters = 125.0,
                walkingSpeedKmh = 4.5,
                transferKind = "lift",
                at = at,
            ),
        )
    }

    @Test
    fun remainingEstimateExcludesTheFourMeterTransitionEdgeFromWalkingTime() {
        val route = listOf(
            NavNode(id = "lift-1", floor = 1, x = 0.0, y = 0.0, type = "elevator", elevatorGroup = "lift-main"),
            NavNode(id = "lift-2", floor = 2, x = 0.0, y = 0.0, type = "elevator", elevatorGroup = "lift-main"),
        )
        val transitionStep = RouteInstruction(
            action = RouteAction.ELEVATOR,
            distanceMeters = 4.0,
            targetFloor = 2,
            targetNodeId = "lift-2",
            progress = 0.6f,
        )
        val steps = listOf(transitionStep)
        assertEquals(6.0, SiteTransitionTimeEstimator.walkingDistanceMeters(10.0, steps), 0.001)
        val remaining = SiteTransitionTimeEstimator.remainingSeconds(
            totalDistanceMeters = 10.0,
            routeProgress = 0.4f,
            walkingSpeedKmh = 4.5,
            route = route,
            steps = steps,
            at = LocalDateTime.of(2026, 1, 15, 8, 55),
        )

        assertEquals(106.6, remaining, 0.001)
    }

    @Test
    fun remainingEstimateDropsTransitionCostAfterTheTransitionEdge() {
        val route = listOf(
            NavNode(id = "a", floor = 1, x = 0.0, y = 0.0, type = "corridor"),
            NavNode(id = "lift-1", floor = 1, x = 0.0, y = 4.0, type = "elevator", elevatorGroup = "lift-main"),
            NavNode(id = "lift-2", floor = 2, x = 0.0, y = 4.0, type = "elevator", elevatorGroup = "lift-main"),
            NavNode(id = "b", floor = 2, x = 0.0, y = 8.0, type = "corridor"),
        )
        val transitionStep = RouteInstruction(
            action = RouteAction.ELEVATOR,
            distanceMeters = 4.0,
            targetFloor = 2,
            targetNodeId = "lift-2",
            progress = 0.5f,
        )
        val now = LocalDateTime.of(2026, 1, 15, 8, 55)

        val before = SiteTransitionTimeEstimator.remainingSeconds(
            totalDistanceMeters = 20.0,
            routeProgress = 0.6f,
            walkingSpeedKmh = 4.5,
            route = route,
            steps = listOf(transitionStep),
            at = now,
        )
        val after = SiteTransitionTimeEstimator.remainingSeconds(
            totalDistanceMeters = 20.0,
            routeProgress = 0.8f,
            walkingSpeedKmh = 4.5,
            route = route,
            steps = listOf(transitionStep),
            at = now,
        )

        assertEquals(109.8, before, 0.001)
        assertEquals(3.2, after, 0.001)
    }

}
