package com.logos.navigator.navigation

import com.logos.navigator.data.model.FloorPlan
import com.logos.navigator.data.model.MapPoint
import com.logos.navigator.data.model.NavigationData
import com.logos.navigator.data.model.Room
import com.logos.navigator.data.model.RouteAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import kotlin.math.abs
import kotlin.math.hypot

class SiteIndoorRouterTest {
    @Test
    fun manualPointMustBeInsideRoomOrCirculationGeometry() {
        assertTrue(SiteIndoorRouter.isInsideCollege(floor = 1, x = 200.0, y = 168.0))
        assertTrue(SiteIndoorRouter.isInsideCollege(floor = 1, x = 110.0, y = 400.0))
        assertFalse(SiteIndoorRouter.isInsideCollege(floor = 1, x = 700.0, y = 500.0))
        assertFalse(SiteIndoorRouter.isInsideCollege(floor = 2, x = 700.0, y = 520.0))

        val plan = SiteIndoorRouter.plan(
            start = MapPoint(floor = 1, x = 700f, y = 500f),
            target = room("room_115", floor = 1, x = 200.0, y = 120.0),
            rooms = emptyList(),
            transition = SiteIndoorRouter.Transition.STAIRS,
        )
        assertNull(plan)
    }

    @Test
    fun routeLeavesRoomThroughItsMappedDoorAndStaysOrthogonal() {
        val start = MapPoint(floor = 1, x = 120f, y = 400f)
        val target = room("room_115", floor = 1, x = 200.0, y = 120.0)
        val plan = SiteIndoorRouter.plan(
            start = start,
            target = target,
            rooms = emptyList(),
            transition = SiteIndoorRouter.Transition.STAIRS,
            routeSession = 7L,
        )

        assertNotNull(plan)
        val route = plan!!.nodes
        assertEquals(start.x.toDouble(), route.first().x, 0.0)
        assertEquals(start.y.toDouble(), route.first().y, 0.0)
        assertEquals(1, route.last().floor)
        assertEquals("door", route.last().type)
        assertEquals(230.0, route.last().x, 0.0)
        assertEquals(156.0, route.last().y, 0.0)
        assertTrue(route.all { it.id.startsWith("site-route-7-") })
        assertTrue(route.zipWithNext().all { (from, to) ->
            from.floor == to.floor && (abs(from.x - to.x) < 1e-9 || abs(from.y - to.y) < 1e-9)
        })
    }

    @Test
    fun crossFloorRouteMarksTheSelectedLiftOrStairTransition() {
        val start = MapPoint(floor = 1, x = 200f, y = 168f)
        val target = room("room_214", floor = 2, x = 100.0, y = 60.0)
        val rooms = emptyList<Room>()

        val stairRoute = SiteIndoorRouter.plan(
            start = start,
            target = target,
            rooms = rooms,
            transition = SiteIndoorRouter.Transition.STAIRS,
        )
        assertNotNull(stairRoute)
        assertTrue(stairRoute!!.transferKind?.startsWith("stairs-") == true)
        assertEquals("stairs", stairRoute.nodes.last { it.floor == 1 }.type)
        assertEquals("stairs", stairRoute.nodes.first { it.floor == 2 }.type)

        val liftRoute = SiteIndoorRouter.plan(
            start = start,
            target = target,
            rooms = rooms,
            transition = SiteIndoorRouter.Transition.LIFT,
        )
        assertNotNull(liftRoute)
        assertEquals("lift", liftRoute!!.transferKind)
        assertEquals("elevator", liftRoute.nodes.last { it.floor == 1 }.type)
        assertEquals("elevator", liftRoute.nodes.first { it.floor == 2 }.type)

        val graph = SiteIndoorRouter.graphWithRouteTransitions(NavigationData(), liftRoute.nodes)
        val lowerLanding = liftRoute.nodes.last { it.floor == 1 }
        val upperLanding = liftRoute.nodes.first { it.floor == 2 }
        val transitionEdge = graph.edges.single { it.from == lowerLanding.id && it.to == upperLanding.id }
        assertEquals("elevator", transitionEdge.type)
        assertEquals(4.0, transitionEdge.weight, 0.0)

        val start = MapPoint(floor = 1, x = 200f, y = 168f)
        val destination = target.copy(x = liftRoute.nodes.last().x, y = liftRoute.nodes.last().y)
        val routeGraph = SiteIndoorRouter.graphWithRouteTransitions(
            NavigationData(
                floors = listOf(
                    FloorPlan(1, "1 этаж", "floors/floor_1.svg", 758, 552, 0.083333),
                    FloorPlan(2, "2 этаж", "floors/floor_2.svg", 767, 561, 0.083333),
                ),
            ),
            liftRoute.nodes,
        )
        val distances = RouteProgressCalculator.distances(routeGraph, liftRoute.nodes, start, destination)
        val steps = RouteStepGenerator.generate(
            graph = routeGraph,
            path = liftRoute.nodes,
            destinationName = target.name,
            totalDistanceMeters = distances.totalMeters,
        )
        assertEquals(4.0, steps.single { it.action == RouteAction.ELEVATOR }.distanceMeters, 0.0)
        assertEquals(
            distances.totalMeters - 4.0,
            SiteTransitionTimeEstimator.walkingDistanceMeters(distances.totalMeters, steps),
            1e-6,
        )
    }

    @Test
    fun routeInstructionsAndDistanceUseTheSameDoorToDoorPolyline() {
        val start = MapPoint(floor = 1, x = 120f, y = 400f)
        val target = room("room_115", floor = 1, x = 200.0, y = 120.0)
        val plan = SiteIndoorRouter.plan(
            start = start,
            target = target,
            rooms = emptyList(),
            transition = SiteIndoorRouter.Transition.STAIRS,
        )!!
        val graph = NavigationData(
            floors = listOf(
                FloorPlan(1, "1 этаж", "floors/floor_1.svg", 758, 552, 0.083333),
                FloorPlan(2, "2 этаж", "floors/floor_2.svg", 767, 561, 0.083333),
            ),
        )
        val routeGraph = SiteIndoorRouter.graphWithRouteTransitions(graph, plan.nodes)
        val finalDoor = plan.nodes.last()
        val destinationAtDoor = target.copy(x = finalDoor.x, y = finalDoor.y)
        val distances = RouteProgressCalculator.distances(routeGraph, plan.nodes, start, destinationAtDoor)
        val expectedMapLength = plan.nodes.zipWithNext().sumOf { (from, to) -> hypot(to.x - from.x, to.y - from.y) }
        val expectedMeters = expectedMapLength * 0.083333
        val steps = RouteStepGenerator.generate(
            graph = routeGraph,
            path = plan.nodes,
            destinationName = target.name,
            totalDistanceMeters = distances.totalMeters,
        )

        assertEquals(0.0, distances.startConnectorMeters, 0.0)
        assertEquals(0.0, distances.destinationConnectorMeters, 0.0)
        assertEquals(expectedMeters, distances.totalMeters, 1e-6)
        assertEquals(RouteAction.START, steps.first().action)
        assertTrue(steps.any { it.action == RouteAction.DOOR })
        assertEquals(RouteAction.ARRIVAL, steps.last().action)
        assertEquals(1f, steps.last().progress, 0f)
    }

    @Test
    fun assemblyHallRouteUsesOnlyItsFirstFloorEntranceAndOtherUnavailableRoomsStayClosed() {
        assertEquals("canteen", SiteIndoorRouter.siteRoomKeyForAppRoom("room_126"))
        assertEquals("meteorology-236", SiteIndoorRouter.siteRoomKeyForAppRoom("room_213"))
        assertEquals("academic-office", SiteIndoorRouter.siteRoomKeyForAppRoom("room_education_department"))
        assertEquals("electro-radio-230", SiteIndoorRouter.siteRoomKeyForAppRoom("room_230"))
        assertEquals("auditorium-104", SiteIndoorRouter.siteRoomKeyForAppRoom("room_104"))

        val assemblyHall = room("room_104", floor = 1, x = 683.0, y = 167.0)
        val firstFloorPlan = SiteIndoorRouter.plan(
            start = MapPoint(floor = 1, x = 200f, y = 168f),
            target = assemblyHall,
            rooms = emptyList(),
            transition = SiteIndoorRouter.Transition.STAIRS,
        )
        assertNotNull(firstFloorPlan)
        assertTrue(firstFloorPlan!!.nodes.all { it.floor == 1 })
        assertEquals("door", firstFloorPlan.nodes.last().type)
        assertEquals(610.0, firstFloorPlan.nodes.last().x, 0.0)
        assertEquals(168.0, firstFloorPlan.nodes.last().y, 0.0)

        val secondFloorPlan = SiteIndoorRouter.plan(
            start = MapPoint(floor = 2, x = 200f, y = 168f),
            target = assemblyHall,
            rooms = emptyList(),
            transition = SiteIndoorRouter.Transition.STAIRS,
        )
        assertNotNull(secondFloorPlan)
        assertTrue(secondFloorPlan!!.nodes.any { it.floor == 2 })
        assertEquals(1, secondFloorPlan.nodes.last().floor)
        assertEquals("door", secondFloorPlan.nodes.last().type)
        assertEquals(610.0, secondFloorPlan.nodes.last().x, 0.0)
        assertEquals(168.0, secondFloorPlan.nodes.last().y, 0.0)

        listOf(
            room("room_144", floor = 1, x = 100.0, y = 200.0, routeAvailable = false),
            room("room_161", floor = 1, x = 100.0, y = 200.0, routeAvailable = false),
            room("room_232", floor = 2, x = 100.0, y = 200.0, routeAvailable = false),
            room("room_233", floor = 2, x = 100.0, y = 200.0, routeAvailable = false),
            room("room_observation_2", floor = 2, x = 100.0, y = 200.0, routeAvailable = false),
        ).forEach { unavailable ->
            assertNull(
                SiteIndoorRouter.plan(
                    start = MapPoint(floor = unavailable.floor, x = 200f, y = 168f),
                    target = unavailable,
                    rooms = emptyList(),
                    transition = SiteIndoorRouter.Transition.STAIRS,
                ),
            )
        }
    }

    @Test
    fun splitRoomsUseTheirOwnSiteRegionsAndDoorways() {
        assertEquals("chemistry-biology-202", SiteIndoorRouter.siteRoomKeyForAppRoom("room_202"))
        assertEquals("assistant-202", SiteIndoorRouter.siteRoomKeyForAppRoom("room_202_lab_assistant"))
        assertEquals("biotech-lab-225", SiteIndoorRouter.siteRoomKeyForAppRoom("room_225"))
        assertEquals("practical-225", SiteIndoorRouter.siteRoomKeyForAppRoom("room_225_practical"))
        assertEquals("electro-radio-230", SiteIndoorRouter.siteRoomKeyForAppRoom("room_230"))
        assertEquals("assistant-230", SiteIndoorRouter.siteRoomKeyForAppRoom("room_230_lab_assistant"))

        val cases = listOf(
            Triple(room("room_202", 2, 117.0, 286.45), 86.0 to 263.0),
            Triple(room("room_202_lab_assistant", 2, 117.0, 355.75), 86.0 to 355.0),
            Triple(room("room_225", 2, 117.0, 488.5), 86.0 to 450.0),
            Triple(room("room_225_practical", 2, 117.0, 400.25), 86.0 to 398.0),
            Triple(room("room_230", 2, 307.35, 126.0), 317.0 to 156.0),
            Triple(room("room_230_lab_assistant", 2, 391.05, 126.0), 390.0 to 156.0),
            Triple(room("room_207", 2, 38.11, 511.18), 62.0 to 450.0),
        )

        cases.forEach { (target, expectedDoor) ->
            val plan = SiteIndoorRouter.plan(
                start = MapPoint(floor = 2, x = 200f, y = 168f),
                target = target,
                rooms = emptyList(),
                transition = SiteIndoorRouter.Transition.STAIRS,
                at = LocalDateTime.of(2026, 1, 15, 8, 0),
            )
            assertNotNull("${target.id} should route", plan)
            assertEquals(target.id, expectedDoor.first, plan!!.nodes.last().x, 0.0)
            assertEquals(target.id, expectedDoor.second, plan.nodes.last().y, 0.0)
        }
    }

    @Test
    fun fastestAllowedStairwayChangesWhenSiteCrowdSurchargeChanges() {
        val start = MapPoint(floor = 1, x = 250f, y = 160f)
        val target = room("room_202", floor = 2, x = 117.0, y = 286.45)
        val metersPerUnit = mapOf(1 to 0.08332894, 2 to 0.08334442)

        val quiet = SiteIndoorRouter.plan(
            start = start,
            target = target,
            rooms = emptyList(),
            transition = SiteIndoorRouter.Transition.ANY,
            walkingSpeedKmh = 4.5,
            at = LocalDateTime.of(2026, 1, 15, 8, 0),
            metersPerUnitByFloor = metersPerUnit,
        )
        val crowded = SiteIndoorRouter.plan(
            start = start,
            target = target,
            rooms = emptyList(),
            transition = SiteIndoorRouter.Transition.ANY,
            walkingSpeedKmh = 4.5,
            at = LocalDateTime.of(2026, 1, 15, 8, 55),
            metersPerUnitByFloor = metersPerUnit,
        )

        assertEquals("stairs-middle", quiet?.transferKind)
        assertEquals("stairs-west", crowded?.transferKind)
    }

    @Test
    fun cloakroomRouteCanUseTheSiteMappedHallEntrance() {
        val plan = SiteIndoorRouter.plan(
            start = MapPoint(floor = 1, x = 579f, y = 199f),
            target = room("room_cloakroom", floor = 1, x = 498.0, y = 210.5),
            rooms = emptyList(),
            transition = SiteIndoorRouter.Transition.STAIRS,
        )

        assertNotNull(plan)
        assertEquals(548.0, plan!!.nodes.last().x, 0.0)
        assertEquals(212.0, plan.nodes.last().y, 0.0)
    }

    private fun room(
        id: String,
        floor: Int,
        x: Double,
        y: Double,
        routeAvailable: Boolean = true,
    ) = Room(
        id = id,
        name = id,
        nameEn = id,
        number = null,
        floor = floor,
        category = "classroom",
        nodeId = "${id}_door",
        x = x,
        y = y,
        centerX = x,
        centerY = y,
        routeAvailable = routeAvailable,
    )
}
