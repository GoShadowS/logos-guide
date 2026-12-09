package com.logos.navigator.navigation

import com.logos.navigator.data.model.NavNode
import com.logos.navigator.data.model.RouteAction
import com.logos.navigator.data.model.RouteInstruction
import java.time.DayOfWeek
import java.time.LocalDateTime
import kotlin.math.ceil

/**
 * Port of the site's transition estimates and bell-based crowd heuristic.
 * It is deliberately an estimate only; it does not observe real occupancy.
 */
object SiteTransitionTimeEstimator {
    data class Estimate(
        val baseSeconds: Int,
        val crowdSeconds: Int,
    ) {
        val totalSeconds: Int get() = baseSeconds + crowdSeconds
    }

    fun estimate(transferKind: String?, at: LocalDateTime): Estimate {
        val normalizedKind = transferKind?.lowercase() ?: return Estimate(0, 0)
        if (normalizedKind !in TRANSFER_KINDS) return Estimate(0, 0)
        val base = if (normalizedKind == LIFT) LIFT_BASE_SECONDS else STAIRS_BASE_SECONDS
        val crowd = if (isCrowdMoment(at)) CROWD_SECONDS[normalizedKind] ?: 0 else 0
        return Estimate(baseSeconds = base, crowdSeconds = crowd)
    }

    /** Route-progress distance includes synthetic floor-transition edges; those are not walking metres. */
    fun walkingDistanceMeters(totalDistanceMeters: Double, steps: List<RouteInstruction>): Double {
        val total = totalDistanceMeters.takeIf { it.isFinite() && it > 0.0 } ?: 0.0
        val transitionMeters = steps.asSequence()
            .filter { it.action in TRANSITION_ACTIONS }
            .sumOf { it.distanceMeters.takeIf { distance -> distance.isFinite() && distance > 0.0 } ?: 0.0 }
        return (total - transitionMeters).coerceAtLeast(0.0)
    }

    fun routeWalkingSeconds(
        walkingDistanceMeters: Double,
        walkingSpeedKmh: Double,
    ): Double {
        if (!walkingDistanceMeters.isFinite() || walkingDistanceMeters <= 0.0) return 0.0
        val speedMetersPerSecond = walkingSpeedKmh
            .takeIf { it.isFinite() && it > 0.0 }
            ?.div(3.6)
            ?: DEFAULT_WALKING_SPEED_METERS_PER_SECOND
        return walkingDistanceMeters / speedMetersPerSecond
    }

    fun routeSeconds(
        walkingDistanceMeters: Double,
        walkingSpeedKmh: Double,
        transferKind: String?,
        at: LocalDateTime,
    ): Double = routeWalkingSeconds(walkingDistanceMeters, walkingSpeedKmh) + estimate(transferKind, at).totalSeconds

    fun minutes(
        walkingDistanceMeters: Double,
        walkingSpeedKmh: Double,
        transferKind: String?,
        at: LocalDateTime,
    ): Int = ceil(routeSeconds(walkingDistanceMeters, walkingSpeedKmh, transferKind, at) / 60.0)
        .toInt()
        .coerceAtLeast(1)

    /**
     * Estimated time remaining. A transition edge contributes route progress but
     * is excluded from walking time; its fixed cost is charged until that edge ends.
     */
    fun remainingSeconds(
        totalDistanceMeters: Double,
        routeProgress: Float,
        walkingSpeedKmh: Double,
        route: List<NavNode>,
        steps: List<RouteInstruction>,
        at: LocalDateTime,
    ): Double {
        val total = totalDistanceMeters.takeIf { it.isFinite() && it > 0.0 } ?: 0.0
        val progress = routeProgress.takeIf { it.isFinite() }?.coerceIn(0f, 1f)?.toDouble() ?: 0.0
        val remainingDistance = (total * (1.0 - progress)).coerceAtLeast(0.0)
        val transitionSteps = steps.withIndex().filter { (_, step) -> step.action in TRANSITION_ACTIONS }
        val remainingTransitionMeters = transitionSteps.sumOf { (_, step) ->
            val edgeMeters = step.distanceMeters.takeIf { it.isFinite() && it > 0.0 } ?: 0.0
            if (edgeMeters == 0.0 || total == 0.0) {
                0.0
            } else {
                val startProgress = step.progress.takeIf { it.isFinite() }?.toDouble()?.coerceIn(0.0, 1.0) ?: 0.0
                val traversedMeters = ((progress - startProgress) * total).coerceIn(0.0, edgeMeters)
                edgeMeters - traversedMeters
            }
        }.coerceAtMost(remainingDistance)
        val walkingRemaining = (remainingDistance - remainingTransitionMeters).coerceAtLeast(0.0)
        val transferSeconds = transitionSteps.sumOf { (_, step) ->
            if (isTransitionPending(step, total, progress)) {
                estimate(routeTransferKind(route), at).totalSeconds.toDouble()
            } else {
                0.0
            }
        }
        return routeWalkingSeconds(walkingRemaining, walkingSpeedKmh) + transferSeconds
    }

    fun isCrowdMoment(at: LocalDateTime): Boolean {
        if (at.dayOfWeek == DayOfWeek.SUNDAY || (at.monthValue to at.dayOfMonth) in FIXED_HOLIDAYS) return false

        val schedule = if (at.dayOfWeek == DayOfWeek.MONDAY) MONDAY_BELLS else WEEKDAY_BELLS
        val minute = at.hour * 60 + at.minute
        if (schedule.any { minute >= it.start && minute < it.end }) return false
        if ((if (at.dayOfWeek == DayOfWeek.MONDAY) MONDAY_LUNCH else WEEKDAY_LUNCH)
                .any { minute >= it.start && minute < it.end }
        ) return true

        val next = schedule.firstOrNull { it.start > minute } ?: return false
        if (minute < schedule.first().start) return next.start - minute <= BEFORE_CLASS_CROWD_MINUTES
        return true
    }

    private fun isTransitionPending(step: RouteInstruction, total: Double, progress: Double): Boolean {
        val startProgress = step.progress.takeIf { it.isFinite() }?.toDouble()?.coerceIn(0.0, 1.0) ?: 0.0
        val edgeMeters = step.distanceMeters.takeIf { it.isFinite() && it > 0.0 } ?: 0.0
        val endProgress = if (total > 0.0) startProgress + edgeMeters / total else startProgress
        return progress < endProgress - PROGRESS_EPSILON
    }

    private fun routeTransferKind(route: List<NavNode>): String? {
        val (from, to) = route.zipWithNext().firstOrNull { (first, second) -> first.floor != second.floor } ?: return null
        if (from.elevatorGroup != null || to.elevatorGroup != null ||
            from.type.equals("elevator", ignoreCase = true) || to.type.equals("elevator", ignoreCase = true)
        ) return LIFT
        val stairGroup = from.stairsGroup ?: to.stairsGroup
        return when (stairGroup?.lowercase()?.replace('_', '-')) {
            STAIRS_WEST -> STAIRS_WEST
            STAIRS_NORTH -> STAIRS_NORTH
            STAIRS_MIDDLE -> STAIRS_MIDDLE
            else -> STAIRS_MIDDLE
        }
    }

    private data class Bell(val start: Int, val end: Int)

    private fun bell(startHour: Int, startMinute: Int, endHour: Int, endMinute: Int) = Bell(
        start = startHour * 60 + startMinute,
        end = endHour * 60 + endMinute,
    )

    private val MONDAY_BELLS = listOf(
        bell(9, 0, 9, 35),
        bell(9, 40, 11, 10),
        bell(11, 20, 12, 50),
        bell(13, 10, 14, 40),
        bell(15, 0, 16, 30),
    )
    private val WEEKDAY_BELLS = listOf(
        bell(9, 0, 10, 30),
        bell(10, 40, 12, 10),
        bell(12, 30, 14, 0),
        bell(14, 20, 15, 50),
    )
    private val MONDAY_LUNCH = listOf(bell(12, 50, 13, 10), bell(14, 40, 15, 0))
    private val WEEKDAY_LUNCH = listOf(bell(12, 10, 12, 30), bell(14, 0, 14, 20))

    private val FIXED_HOLIDAYS = setOf(
        1 to 1, 1 to 2, 1 to 3, 1 to 4, 1 to 5, 1 to 6, 1 to 7, 1 to 8,
        2 to 23,
        3 to 8,
        5 to 1, 5 to 9,
        6 to 12,
        11 to 4,
    )
    private val CROWD_SECONDS = mapOf(
        LIFT to 60,
        STAIRS_MIDDLE to 30,
        STAIRS_WEST to 15,
        STAIRS_NORTH to 15,
    )
    private val TRANSFER_KINDS = setOf(LIFT, STAIRS_WEST, STAIRS_MIDDLE, STAIRS_NORTH)
    private val TRANSITION_ACTIONS = setOf(RouteAction.STAIRS_UP, RouteAction.STAIRS_DOWN, RouteAction.ELEVATOR)

    private const val LIFT = "lift"
    private const val STAIRS_WEST = "stairs-west"
    private const val STAIRS_MIDDLE = "stairs-middle"
    private const val STAIRS_NORTH = "stairs-north"
    private const val LIFT_BASE_SECONDS = 45
    private const val STAIRS_BASE_SECONDS = 30
    private const val BEFORE_CLASS_CROWD_MINUTES = 10
    private const val DEFAULT_WALKING_SPEED_METERS_PER_SECOND = 1.25
    private const val PROGRESS_EPSILON = 1e-4
}
