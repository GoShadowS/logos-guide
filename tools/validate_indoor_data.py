#!/usr/bin/env python3

from __future__ import annotations

import argparse
import json
import math
import re
import sys
import xml.etree.ElementTree as ET
from collections import deque
from pathlib import Path

NUMBER_RE = re.compile(r"[-+]?(?:\d*\.\d+|\d+\.?\d*)(?:[eE][-+]?\d+)?")
OPEN_ROUTE_ROLES = {"hall", "entrance", "stairs", "elevator", "restroom", "restricted"}
KNOWN_ROOM_EDGE_OVERLAPS = {
    ("room_149", frozenset(("1_corridor_central", "1_stairs_central"))),
}
EXPECTED_OFFICIAL_NUMBERS = {
    "104", "113", "114", "115", "118", "119", "120", "126", "138", "139",
    "141", "142", "144", "147", "148", "149", "159", "160", "161",
    "202", "207", "209", "211", "213", "214", "217", "222", "224", "225",
    "228", "229", "230", "232", "233",
}

def inside_box(x: float, y: float, floor: dict, tolerance: float = 0.01) -> bool:
    return (
        floor["viewBoxX"] - tolerance <= x <= floor["viewBoxX"] + floor["width"] + tolerance
        and floor["viewBoxY"] - tolerance <= y <= floor["viewBoxY"] + floor["height"] + tolerance
    )

def point_in_polygon(x: float, y: float, polygon: list[dict]) -> bool:
    inside = False
    previous = polygon[-1]
    for current in polygon:
        cross = (x - previous["x"]) * (current["y"] - previous["y"]) - (y - previous["y"]) * (current["x"] - previous["x"])
        on_segment = (
            abs(cross) <= 1e-7
            and min(previous["x"], current["x"]) <= x <= max(previous["x"], current["x"])
            and min(previous["y"], current["y"]) <= y <= max(previous["y"], current["y"])
        )
        if on_segment:
            return True
        if (current["y"] > y) != (previous["y"] > y):
            crossing_x = (previous["x"] - current["x"]) * (y - current["y"]) / (previous["y"] - current["y"]) + current["x"]
            if x < crossing_x:
                inside = not inside
        previous = current
    return inside

def distance_to_polygon_boundary(x: float, y: float, polygon: list[dict]) -> float:
    if len(polygon) < 2:
        return math.inf
    distances = []
    for start, end in zip(polygon, polygon[1:] + polygon[:1]):
        dx = end["x"] - start["x"]
        dy = end["y"] - start["y"]
        length_squared = dx * dx + dy * dy
        projection = 0.0 if length_squared == 0 else (
            (x - start["x"]) * dx + (y - start["y"]) * dy
        ) / length_squared
        projection = min(1.0, max(0.0, projection))
        nearest_x = start["x"] + projection * dx
        nearest_y = start["y"] + projection * dy
        distances.append(math.hypot(x - nearest_x, y - nearest_y))
    return min(distances)

def segment_crosses_polygon(start: dict, end: dict, polygon: list[dict]) -> bool:
    length = math.hypot(end["x"] - start["x"], end["y"] - start["y"])
    samples = max(2, math.ceil(length * 4))
    return any(
        point_in_polygon(
            start["x"] + (end["x"] - start["x"]) * step / samples,
            start["y"] + (end["y"] - start["y"]) * step / samples,
            polygon,
        )
        for step in range(1, samples)
    )

def reachable(start: str, edges: list[dict], node_ids: set[str], include_accessible: bool) -> set[str]:
    adjacency: dict[str, list[str]] = {node_id: [] for node_id in node_ids}
    for edge in edges:
        is_accessible = edge.get("requiresAccessibility") is True or edge.get("type", "").lower() == "elevator"
        if is_accessible and not include_accessible:
            continue
        adjacency[edge["from"]].append(edge["to"])
        if edge.get("bidirectional") is not False:
            adjacency[edge["to"]].append(edge["from"])
    seen = {start}
    queue = deque([start])
    while queue:
        current = queue.popleft()
        for target in adjacency[current]:
            if target not in seen:
                seen.add(target)
                queue.append(target)
    return seen

def fail(message: str) -> None:
    raise ValueError(message)

def main() -> int:
    parser = argparse.ArgumentParser(description="Проверка локальных данных этажей и навигации")
    parser.add_argument("--assets", type=Path, default=Path("app/src/main/assets"), help="Каталог Android assets")
    parser.add_argument(
        "--plans",
        type=Path,
        default=Path("maps_and_design"),
        help="Каталог эталонных SVG-планов (в APK не входят: карта рисуется из GeneratedFloorMaps.kt)",
    )
    args = parser.parse_args()
    try:
        graph = json.loads((args.assets / "navigation_graph.json").read_text(encoding="utf-8"))
        catalog = json.loads((args.assets / "rooms.json").read_text(encoding="utf-8"))
        floors = graph["floors"]
        floor_by_number = {floor["number"]: floor for floor in floors}
        if len(floor_by_number) != len(floors):
            fail("Повторяются номера этажей")

        svg_ids: dict[int, set[str]] = {}
        for floor in floors:
            if not floor.get("title") or not floor.get("titleEn"):
                fail(f"Нет RU/EN подписи у этажа {floor.get('number')}")
            svg_path = args.plans / floor["mapAsset"]
            root = ET.parse(svg_path).getroot()
            raw_view_box = root.get("viewBox", "")
            svg_view_box = [float(value) for value in NUMBER_RE.findall(raw_view_box)]
            expected_view_box = [floor["viewBoxX"], floor["viewBoxY"], floor["width"], floor["height"]]
            if len(svg_view_box) != 4 or any(abs(a - b) > 0.01 for a, b in zip(svg_view_box, expected_view_box)):
                fail(f"{svg_path}: viewBox={raw_view_box!r}, JSON={expected_view_box}")
            ids = [element.get("id") for element in root.iter() if element.get("id")]
            if len(ids) != len(set(ids)):
                fail(f"{svg_path}: повторяются SVG ID")
            svg_ids[floor["number"]] = set(ids)

        nodes = graph["nodes"]
        node_by_id = {node["id"]: node for node in nodes}
        if len(node_by_id) != len(nodes):
            fail("Повторяются ID узлов")
        if not nodes:
            fail("Граф пуст")
        for node in nodes:
            floor = floor_by_number.get(node["floor"])
            if floor is None or not node.get("name") or not node.get("nameEn") or not node.get("type"):
                fail(f"Некорректный или непереведённый узел {node.get('id')}")
            if not inside_box(node["x"], node["y"], floor):
                fail(f"Узел {node['id']} вне viewBox")
            if node.get("type", "").lower() == "elevator" and node.get("requiresAccessibility") is not True:
                fail(f"Узел лифта {node['id']} должен требовать доступный маршрут")

        edge_pairs: set[tuple[str, str, str]] = set()
        for edge in graph["edges"]:
            if edge["from"] not in node_by_id or edge["to"] not in node_by_id or edge["from"] == edge["to"]:
                fail(f"Неверная ссылка ребра {edge}")
            if not math.isfinite(edge["weight"]) or edge["weight"] <= 0:
                fail(f"Некорректный вес ребра {edge}")
            if edge.get("type", "").lower() == "elevator" and edge.get("requiresAccessibility") is not True:
                fail(f"Ребро лифта {edge['from']}—{edge['to']} должно требовать доступный маршрут")
            edge_key = (edge["from"], edge["to"], edge.get("type", ""))
            if edge_key in edge_pairs:
                fail(f"Повторяется ребро {edge['from']}—{edge['to']} типа {edge.get('type', '')}")
            edge_pairs.add(edge_key)

        areas = graph.get("restrictedAreas", [])
        for area in areas:
            floor = floor_by_number.get(area["floor"])
            if floor is None or not area.get("reasonEn") or not area.get("polygons"):
                fail(f"Некорректная или непереведённая закрытая область {area.get('id')}")
            for polygon in area["polygons"]:
                if len(polygon) < 3:
                    fail(f"У области {area['id']} менее трёх точек")
                for point in polygon:
                    if not inside_box(point["x"], point["y"], floor):
                        fail(f"Область {area['id']} выходит за viewBox")
                for node in nodes:
                    if node["floor"] == area["floor"] and point_in_polygon(node["x"], node["y"], polygon):
                        fail(f"Узел {node['id']} расположен внутри {area['id']}")
                for edge in graph["edges"]:
                    start, end = node_by_id[edge["from"]], node_by_id[edge["to"]]
                    if start["floor"] != area["floor"] or end["floor"] != area["floor"]:
                        continue
                    for step in range(1, 50):
                        ratio = step / 50
                        x = start["x"] + (end["x"] - start["x"]) * ratio
                        y = start["y"] + (end["y"] - start["y"]) * ratio
                        if point_in_polygon(x, y, polygon):
                            fail(f"Ребро {edge['from']}—{edge['to']} пересекает закрытую область {area['id']}")

        rooms = catalog["rooms"]
        room_by_id = {room["id"]: room for room in rooms}
        if len(room_by_id) != len(rooms):
            fail("Повторяются ID помещений")
        assembly_hall = room_by_id.get("room_104")
        if assembly_hall is not None:
            entrance_id = assembly_hall.get("nodeId")
            entrance = node_by_id.get(entrance_id)
            if not assembly_hall.get("route_available") or assembly_hall.get("floor") != 1:
                fail("Актовый зал 104 должен быть доступен только на первом этаже")
            if entrance_id != "1_door_104" or entrance is None:
                fail("У актового зала 104 должен быть отдельный входной узел первого этажа")
            if (
                entrance.get("floor") != 1
                or entrance.get("type") != "door"
                or entrance.get("roomId") != "room_104"
                or entrance.get("connectsRoom") != "room_104"
            ):
                fail("Входной узел актового зала 104 должен вести только в зал с первого этажа")
            if assembly_hall.get("doorNodeId") != entrance_id or assembly_hall.get("doorNodeIds") != [entrance_id]:
                fail("У актового зала 104 должен быть ровно один входной узел на первом этаже")
            linked_nodes = [
                node["id"] for node in nodes
                if node.get("roomId") == "room_104" or node.get("connectsRoom") == "room_104"
            ]
            if linked_nodes != [entrance_id]:
                fail("Актовый зал 104 должен иметь только один узел входа на первом этаже")
            entrance_edges = [edge for edge in graph["edges"] if entrance_id in (edge["from"], edge["to"])]
            if not entrance_edges or any(
                node_by_id[edge["from"]]["floor"] != 1 or node_by_id[edge["to"]]["floor"] != 1
                for edge in entrance_edges
            ):
                fail("Все проходы в актовый зал 104 должны вести к входу первого этажа")
        allowed_categories = {"classroom", "laboratory", "administrative", "medical", "common", "entrance"}
        official_numbers: set[str] = set()
        checked_access_nodes: set[str] = set()
        for room in rooms:
            floor = floor_by_number.get(room["floor"])
            if floor is None or any(not room.get(field) for field in ("name_ru", "name_en", "description_ru", "description_en")):
                fail(f"Нет этажа и полного RU/EN имени/описания у {room.get('id')}")
            if room.get("category") not in allowed_categories:
                fail(f"Неизвестная категория у {room['id']}: {room.get('category')}")
            if room.get("role", "").lower() == "elevator" and room.get("requiresAccessibility") is not True:
                fail(f"Помещение-лифт {room['id']} должно требовать доступный маршрут")
            for field in ("aliases_ru", "aliases_en"):
                if not isinstance(room.get(field), list):
                    fail(f"Поле {field} отсутствует/не список у {room['id']}")
            node_id = room.get("nodeId")
            if room.get("route_available"):
                if node_id not in node_by_id or node_by_id[node_id]["floor"] != room["floor"]:
                    fail(f"Маршрутизируемая комната {room['id']} не имеет узла на своём этаже")
                if room.get("x") is None or room.get("y") is None or not inside_box(room["x"], room["y"], floor):
                    fail(f"У маршрутизируемой комнаты {room['id']} нет корректных координат SVG")
            elif node_id is not None and (node_id not in node_by_id or node_by_id[node_id]["floor"] != room["floor"]):
                fail(f"Неверный необязательный узел у {room['id']}")
            x, y = room.get("x"), room.get("y")
            if (x is None) != (y is None):
                fail(f"Только одна координата задана у {room['id']}")
            if x is not None and not inside_box(x, y, floor):
                fail(f"Координата комнаты {room['id']} вне viewBox")
            polygons = room.get("polygons", [])
            legacy_polygon = room.get("polygon", [])
            if legacy_polygon:
                polygons = [*polygons, legacy_polygon]
            for polygon in polygons:
                if len(polygon) < 3:
                    fail(f"Контур {room['id']} содержит меньше трёх точек")
                for point in polygon:
                    if not inside_box(point["x"], point["y"], floor):
                        fail(f"Контур {room['id']} выходит за viewBox")
                if not room.get("route_available"):
                    if any(
                        node["floor"] == room["floor"] and point_in_polygon(node["x"], node["y"], polygon)
                        for node in nodes
                    ):
                        fail(f"Узел графа находится внутри немаршрутизируемого помещения {room['id']}")
            element_ids = list(room.get("svgElementIds", []))
            if room.get("svgElementId"):
                element_ids.append(room["svgElementId"])
            missing_ids = [ident for ident in element_ids if ident not in svg_ids[room["floor"]]]
            if missing_ids:
                fail(f"У {room['id']} отсутствуют SVG ID: {missing_ids}")
            door_ids = list(dict.fromkeys(room.get("doorNodeIds", [])))
            if room.get("doorNodeId") and room["doorNodeId"] not in door_ids:
                door_ids.append(room["doorNodeId"])
            if room.get("route_available") and room.get("nodeId") not in door_ids:
                fail(f"У маршрутизируемой комнаты {room['id']} nodeId не входит в список точек доступа")
            for door_id in door_ids:
                node = node_by_id.get(door_id)
                if node is None:
                    fail(f"У {room['id']} указан неизвестный door/access node {door_id}")
                if node["floor"] != room["floor"]:
                    fail(f"У {room['id']} точка доступа {door_id} находится на другом этаже")
                if not any(door_id in (edge["from"], edge["to"]) for edge in graph["edges"]):
                    fail(f"Точка доступа {door_id} у {room['id']} не связана с графом")
                checked_access_nodes.add(door_id)
                if node.get("type", "").lower() == "door":
                    if node.get("roomId") != room["id"] or node.get("connectsRoom") != room["id"]:
                        fail(f"Дверной узел {door_id} не связан с помещением {room['id']}")
                    polygons = list(room.get("polygons", []))
                    if room.get("polygon"):
                        polygons.append(room["polygon"])
                    if polygons:
                        boundary_distance = min(
                            distance_to_polygon_boundary(node["x"], node["y"], polygon)
                            for polygon in polygons
                        )
                        if boundary_distance > 1.5:
                            fail(
                                f"Дверной узел {door_id} расположен дальше 1.5 SVG-единицы "
                                f"от контура {room['id']} ({boundary_distance:.3f})"
                            )
                elif room["id"] == "room_hall_1" or room["id"].startswith("room_stairs_"):
                    # These records use a corridor/stairwell anchor as an access node, not a door.
                    expected_type = "hallway" if room["id"] == "room_hall_1" else "stairs"
                    if node.get("type", "").lower() != expected_type or room.get("nodeId") != door_id:
                        fail(f"Специальная зона {room['id']} должна ссылаться на свой узел типа {expected_type}")
                elif node.get("roomId") != room["id"] or node.get("connectsRoom") != room["id"]:
                    fail(f"Точка доступа {door_id} не связана с помещением {room['id']}")
            raw_number = room.get("number")
            if raw_number:
                official_numbers.update(value for value in re.findall(r"\d+", raw_number) if value in EXPECTED_OFFICIAL_NUMBERS)
            official_numbers.update(value for value in room.get("aliases_ru", []) if value in EXPECTED_OFFICIAL_NUMBERS)

        for edge in graph["edges"]:
            if edge.get("type", "").lower() != "corridor":
                continue
            start = node_by_id[edge["from"]]
            end = node_by_id[edge["to"]]
            if start["floor"] != end["floor"]:
                continue
            edge_nodes = frozenset((start["id"], end["id"]))
            for room in rooms:
                if room["floor"] != start["floor"] or room.get("role") in OPEN_ROUTE_ROLES:
                    continue
                if (room["id"], edge_nodes) in KNOWN_ROOM_EDGE_OVERLAPS:
                    continue
                polygons = list(room.get("polygons", []))
                if room.get("polygon"):
                    polygons.append(room["polygon"])
                for polygon in polygons:
                    if segment_crosses_polygon(start, end, polygon):
                        fail(f"Ребро коридора {start['id']}—{end['id']} проходит через помещение {room['id']}")

        missing_numbers = EXPECTED_OFFICIAL_NUMBERS - official_numbers
        extra_numbers = official_numbers - EXPECTED_OFFICIAL_NUMBERS
        if missing_numbers or extra_numbers:
            fail(f"Несовпадение утверждённых номеров: missing={sorted(missing_numbers)}, extra={sorted(extra_numbers)}")

        starts = [node["id"] for node in nodes if node.get("type") == "entrance"]
        if not starts:
            fail("Нет входного узла для проверки связности")
        for include_accessible in (False, True):
            all_reachable: set[str] = set()
            for start in starts:
                all_reachable |= reachable(start, graph["edges"], set(node_by_id), include_accessible)
            unreachable_rooms = [room["id"] for room in rooms if room.get("route_available") and room["nodeId"] not in all_reachable]
            if unreachable_rooms:
                mode = "доступный" if include_accessible else "обычный"
                fail(f"Недостижимы комнаты ({mode}): {unreachable_rooms}")

        print(f"OK: этажей={len(floors)}, помещений={len(rooms)}, узлов={len(nodes)}, рёбер={len(graph['edges'])}, закрытых областей={len(areas)}")
        print(f"Точек доступа проверено: {len(checked_access_nodes)} (этаж, связь с графом/комнатой и близость дверей к контуру)")
        print(f"Официальные номера проверены: {len(EXPECTED_OFFICIAL_NUMBERS)}")
        print("Неразмеченные/недоступные по геометрии:", ", ".join(room["id"] for room in rooms if not room.get("route_available")))
        return 0
    except (OSError, ET.ParseError, KeyError, TypeError, ValueError) as error:
        print(f"ERROR: {error}", file=sys.stderr)
        return 1

if __name__ == "__main__":
    raise SystemExit(main())
