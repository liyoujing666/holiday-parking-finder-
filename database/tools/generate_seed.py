#!/usr/bin/env python3
"""Generate deterministic demonstration seed SQL for 姑苏有位.

The parking lots, destinations, real-time free spaces and occupancy patterns in
this project are *demonstration data* created for the course project. They are
not official figures published by any operator or government agency.

Usage (from repository root):
    python database/tools/generate_seed.py
"""
from __future__ import annotations

import math
from datetime import date, timedelta
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]

# BCrypt(10) hashes of the documented demonstration passwords.
USER_HASHES = {
    "admin": "$2a$10$J1iQO8jIuHzUdbTzqwtUsugLas2e.xdw1og.229KgXqVHVp9eXK1K",
    "demo": "$2a$10$5RMbSBEm6UORyUZAguaGj.c12ZB9HrTFuznkggB1Gq8OeLkbAecpW",
    "lin": "$2a$10$5RMbSBEm6UORyUZAguaGj.c12ZB9HrTFuznkggB1Gq8OeLkbAecpW",
}


def q(value: str | None) -> str:
    if value is None:
        return "NULL"
    return "'" + str(value).replace("\\", "\\\\").replace("'", "''") + "'"


def b(value: bool) -> str:
    return "1" if value else "0"


# ---------------------------------------------------------------------------
# Destinations (GCJ-02 approximate landmark coordinates, for demonstration)
# ---------------------------------------------------------------------------
DESTINATIONS = [
    ("拙政园", "姑苏区", "东北街178号", 120.629200, 31.324100, "园林", "拙政园|苏州园林博物馆", "中国四大名园之一，节假日客流集中，建议同时比较外围换乘停车场。", 10),
    ("苏州博物馆", "姑苏区", "东北街204号", 120.627600, 31.324500, "文博", "苏博|苏州博物馆本馆", "紧邻拙政园，可与园林行程串联安排。", 20),
    ("平江路历史街区", "姑苏区", "平江路", 120.635900, 31.318900, "街区", "平江路|平江历史街区", "沿河历史街区，建议停在外围停车场再步行进入。", 30),
    ("狮子林", "姑苏区", "园林路23号", 120.628500, 31.322700, "园林", "狮子林|苏州园林", "靠近拙政园与苏州博物馆，片区停车资源较紧张。", 40),
    ("观前街", "姑苏区", "观前街", 120.624700, 31.311900, "商圈", "观前街|观前街步行街", "老城商业街区，可结合地铁与外围停车换乘。", 50),
    ("山塘街", "姑苏区", "山塘街", 120.601500, 31.321000, "街区", "七里山塘|山塘街历史街区", "傍晚及节假日客流较大，建议提前查看余位预测。", 60),
    ("留园", "姑苏区", "留园路338号", 120.594600, 31.318000, "园林", "留园|留园路", "中国四大名园之一，周边停车泊位有限。", 70),
    ("虎丘山风景名胜区", "姑苏区", "虎丘路北端", 120.577600, 31.339600, "园林", "虎丘|虎丘山|虎丘塔", "景点周边有南、北两处停车场，可比较后选择。", 80),
    ("寒山寺", "姑苏区", "枫桥路", 120.568500, 31.311500, "园林", "寒山寺|枫桥景区|枫桥", "节假日祈福与游览客流叠加，建议错峰到达。", 90),
    ("苏州中心", "工业园区", "苏绣路", 120.674600, 31.319600, "商圈", "苏州中心|苏州中心商场|东方之门", "大型商业综合体，泊位较多，节假日午后客流集中。", 100),
    ("金鸡湖景区", "工业园区", "金鸡湖", 120.681500, 31.315000, "湖滨", "金鸡湖|金鸡湖景区|湖滨大道", "环湖区域较分散，可优先比较湖西、李公堤等停车场。", 110),
    ("苏州乐园森林世界", "虎丘区", "象山路", 120.545000, 31.318000, "乐园", "苏州乐园|苏州乐园森林世界|森林世界", "大型主题乐园，节假日建议早到或选择就近备选停车场。", 120),
    ("狮山文化广场", "虎丘区", "狮山路", 120.560000, 31.303000, "文化", "狮山文化广场|狮山广场|苏州博物馆西馆|苏州科技馆", "文化场馆集中，广场停车场为优先选择。", 130),
    ("木渎古镇", "吴中区", "木渎镇山塘街", 120.522000, 31.262000, "古镇", "木渎|木渎古镇|严家花园", "古镇片区节假日午间客流较高。", 140),
    ("太湖国家旅游度假区", "吴中区", "环太湖大道", 120.490000, 31.225000, "度假", "太湖度假区|太湖国家旅游度假区|太湖游客中心", "自驾客流集中，建议出发前查询预测并准备备选目的地。", 150),
    ("同里古镇", "吴江区", "同里镇", 120.640000, 31.160000, "古镇", "同里|同里古镇|退思园", "水乡古镇客流集中在午间，北侧停车场可作为备选。", 160),
    ("苏州北站", "相城区", "南天成路", 120.641000, 31.421000, "交通", "高铁苏州北站|苏州北站|苏州北", "交通枢纽出行请预留进站与步行时间。", 170),
    ("阳澄湖半岛旅游度假区", "工业园区", "阳澄湖半岛", 120.778000, 31.378000, "度假", "阳澄湖半岛|阳澄湖半岛旅游度假区|比斯特苏州|比斯特购物村", "度假区与购物村共享片区路网，节假日午后车流增加。", 180),
    ("阳澄湖莲花岛", "相城区", "阳澄湖镇莲花岛", 120.747000, 31.468000, "湖滨", "莲花岛|阳澄湖莲花岛|阳澄湖", "需在码头附近停车后换乘，节假日请留意开放时间。", 190),
    ("周庄古镇", "昆山市", "周庄镇", 120.845000, 31.118000, "古镇", "周庄|周庄古镇|中国第一水乡", "热门水乡古镇，建议在游客中心与东侧停车场之间比较。", 200),
    ("虞山景区", "常熟市", "虞山", 120.730000, 31.668000, "园林", "虞山|虞山景区|虞山公园|虞山国家森林公园", "山林景区入口分散，可选择景区或东侧停车场。", 210),
    ("亭林园", "昆山市", "马鞍山东路", 120.958000, 31.386000, "园林", "亭林园|亭林公园|玉峰山", "城市园林景区，节假日建议比较东西两侧泊位。", 220),
    ("暨阳湖生态园", "张家港市", "暨阳湖", 120.558000, 31.885000, "湖滨", "暨阳湖|暨阳湖生态园|暨阳湖公园", "生态休闲目的地，可优先选择东侧停车场。", 230),
    ("沙溪古镇", "太仓市", "沙溪镇", 120.970000, 31.480000, "古镇", "沙溪|沙溪古镇|太仓沙溪", "古镇西侧停车场可作为游客中心的备选。", 240),
    ("上方山国家森林公园", "吴中区", "吴越路", 120.590500, 31.248500, "园林", "上方山|上方山国家森林公园|石湖", "山林游览建议早到，节假日出入口道路易缓行。", 250),
    ("甪直古镇", "吴中区", "甪直镇", 120.862000, 31.275000, "古镇", "甪直|甪直古镇|神州水乡第一镇", "古镇游客中心泊位较集中，节假日午间建议提前到达。", 260),
]

# ---------------------------------------------------------------------------
# Parking lots. Tuple keys documented by make_lot().
# ---------------------------------------------------------------------------
def make_lot(code, name, district, address, lng, lat, total, free, price, cap, hours,
             charging, accessible, guard, archetype, pressure, notice="", operator="", source=""):
    return {
        "code": code, "name": name, "district": district, "address": address,
        "lng": lng, "lat": lat, "total": total, "free": free, "price": price,
        "cap": cap, "hours": hours, "charging": charging, "accessible": accessible,
        "guard": guard, "archetype": archetype, "pressure": pressure,
        "notice": notice, "operator": operator or f"{district}停车服务点（演示）",
        "source": source or "项目初始化演示数据",
    }


LOTS = [
    make_lot("SZ-GS-001", "拙政园停车场", "姑苏区", "东北街178号东侧", 120.631000, 31.325400, 120, 18, 8, 60, "07:00-22:00", False, True, True, "garden", 0.98,
             "节假日 10:00—15:00 易饱和，建议同时比较北寺塔换乘停车场。", "拙政园片区停车服务点（演示）"),
    make_lot("SZ-GS-002", "平江路·白塔东路停车场", "姑苏区", "白塔东路65号附近", 120.637000, 31.319200, 168, 52, 6, 48, "00:00-24:00", True, True, True, "urban_mid", 0.88),
    make_lot("SZ-GS-003", "园林路停车楼", "姑苏区", "园林路18号", 120.627700, 31.321500, 96, 9, 7, 56, "07:00-22:00", True, True, True, "garden", 0.96,
             "泊位规模较小，节假日午间接近饱和。"),
    make_lot("SZ-GS-004", "观前街·碧凤坊停车场", "姑苏区", "碧凤坊与宫巷交叉口附近", 120.626000, 31.311000, 210, 73, 8, 64, "00:00-24:00", True, True, True, "urban_mid", 0.86),
    make_lot("SZ-GS-005", "山塘街·广济路停车场", "姑苏区", "广济路新民桥附近", 120.599500, 31.320500, 150, 38, 5, 40, "00:00-24:00", True, True, True, "ancient", 0.86),
    make_lot("SZ-GS-006", "留园停车场", "姑苏区", "留园路338号附近", 120.596000, 31.318800, 86, 12, 6, 48, "07:00-21:30", False, True, True, "garden", 0.88,
             "泊位较少，建议与山塘街·广济路停车场比较。"),
    make_lot("SZ-GS-007", "虎丘景区南停车场", "姑苏区", "虎丘路南段", 120.579000, 31.337500, 340, 96, 6, 48, "07:00-22:00", True, True, True, "garden", 0.86),
    make_lot("SZ-GS-008", "寒山寺·枫桥停车场", "姑苏区", "枫桥路与何山大桥交界附近", 120.570000, 31.310500, 160, 41, 5, 40, "07:30-21:30", True, True, True, "ancient", 0.82),
    make_lot("SZ-GS-009", "北寺塔换乘停车场", "姑苏区", "人民路北寺塔地铁站附近", 120.621500, 31.327000, 280, 116, 4, 32, "00:00-24:00", True, True, True, "urban_mid", 0.62,
             "可换乘地铁前往拙政园、平江路，适合节假日错峰停车。"),
    make_lot("SZ-GS-010", "东园停车场", "姑苏区", "白塔东路东园附近", 120.638500, 31.317500, 110, 34, 4, 32, "07:30-21:30", False, True, True, "garden", 0.70),
    make_lot("SZ-GS-011", "虎丘景区北停车场", "姑苏区", "虎丘路北段", 120.576200, 31.342800, 180, 24, 5, 40, "07:00-22:00", True, True, True, "garden", 0.78,
             "北入口泊位有限，节假日午间易紧张。"),
    make_lot("SZ-GY-001", "苏州中心停车场", "工业园区", "苏绣路苏州中心", 120.674700, 31.319400, 2800, 860, 8, 80, "00:00-24:00", True, True, True, "mall", 0.88,
             operator="苏州中心片区停车服务点（演示）"),
    make_lot("SZ-GY-002", "金鸡湖·湖西停车楼", "工业园区", "星港街湖西", 120.674800, 31.314800, 420, 132, 5, 40, "00:00-24:00", True, True, True, "lake", 0.84),
    make_lot("SZ-GY-003", "诚品书店停车场", "工业园区", "月廊街8号附近", 120.682000, 31.318800, 300, 65, 6, 60, "00:00-24:00", True, True, True, "mall", 0.80),
    make_lot("SZ-GY-004", "李公堤停车场", "工业园区", "李公堤南侧", 120.686500, 31.305800, 260, 88, 5, 40, "00:00-24:00", True, True, True, "lake", 0.80),
    make_lot("SZ-GY-005", "阳澄湖半岛·比斯特停车场", "工业园区", "阳澄湖半岛比斯特购物村附近", 120.778000, 31.377500, 800, 320, 5, 50, "00:00-24:00", True, True, True, "mall", 0.80),
    make_lot("SZ-HQ-001", "苏州乐园森林世界停车场", "虎丘区", "象山路苏州乐园森林世界附近", 120.545500, 31.318500, 1200, 410, 6, 50, "00:00-24:00", True, True, True, "theme", 0.90),
    make_lot("SZ-HQ-002", "狮山文化广场停车场", "虎丘区", "狮山路狮山文化广场附近", 120.560800, 31.303500, 600, 238, 5, 40, "00:00-24:00", True, True, True, "culture", 0.82),
    make_lot("SZ-WZ-001", "木渎古镇游客中心停车场", "吴中区", "木渎镇游客中心附近", 120.522500, 31.262500, 380, 142, 5, 40, "00:00-24:00", True, True, True, "ancient", 0.86),
    make_lot("SZ-WZ-002", "太湖度假区游客中心停车场", "吴中区", "环太湖大道太湖游客中心附近", 120.489500, 31.224800, 500, 210, 4, 32, "00:00-24:00", True, True, True, "lake", 0.80),
    make_lot("SZ-WZ-003", "上方山·吴越路停车场", "吴中区", "吴越路上方山附近", 120.591000, 31.247000, 450, 156, 4, 32, "00:00-24:00", True, True, True, "garden", 0.76),
    make_lot("SZ-WZ-004", "甪直古镇游客中心停车场", "吴中区", "甪直镇游客中心附近", 120.862500, 31.275500, 350, 168, 4, 32, "00:00-24:00", True, True, True, "ancient", 0.78),
    make_lot("SZ-WJ-001", "同里古镇游客中心停车场", "吴江区", "同里镇游客中心附近", 120.640500, 31.160500, 400, 152, 5, 40, "00:00-24:00", True, True, True, "ancient", 0.86),
    make_lot("SZ-WJ-002", "同里古镇北停车场", "吴江区", "同里镇北侧入口附近", 120.638000, 31.163000, 180, 92, 4, 32, "00:00-24:00", False, True, True, "ancient", 0.74),
    make_lot("SZ-XC-001", "苏州北站南广场停车场", "相城区", "南天成路苏州北站南广场", 120.641500, 31.420500, 680, 265, 6, 60, "00:00-24:00", True, True, True, "transit", 0.82),
    make_lot("SZ-XC-002", "阳澄湖莲花岛停车场", "相城区", "阳澄湖镇莲花岛码头附近", 120.747500, 31.468000, 450, 190, 5, 40, "07:30-21:30", True, True, True, "lake", 0.75),
    make_lot("SZ-XC-003", "苏州北站北广场停车场", "相城区", "南天成路苏州北站北广场", 120.642000, 31.423000, 320, 128, 5, 50, "00:00-24:00", True, True, True, "transit", 0.72),
    make_lot("SZ-CS-001", "虞山景区停车场", "常熟市", "虞山景区入口附近", 120.730500, 31.668500, 420, 175, 5, 40, "00:00-24:00", True, True, True, "garden", 0.82),
    make_lot("SZ-CS-002", "虞山景区东停车场", "常熟市", "虞山景区东入口附近", 120.733800, 31.666800, 240, 106, 4, 32, "07:30-21:30", True, True, True, "garden", 0.70),
    make_lot("SZ-KS-001", "周庄古镇游客中心停车场", "昆山市", "周庄镇游客中心附近", 120.845500, 31.118500, 600, 236, 5, 40, "00:00-24:00", True, True, True, "ancient", 0.86),
    make_lot("SZ-KS-002", "周庄古镇东停车场", "昆山市", "周庄镇东侧入口附近", 120.848500, 31.118000, 280, 106, 4, 32, "00:00-24:00", False, True, True, "ancient", 0.74),
    make_lot("SZ-KS-003", "亭林园停车场", "昆山市", "马鞍山东路亭林园附近", 120.958500, 31.386500, 240, 82, 5, 40, "07:00-22:00", True, True, True, "garden", 0.80),
    make_lot("SZ-KS-004", "亭林园西门停车场", "昆山市", "亭林园西门附近", 120.955000, 31.386000, 160, 73, 4, 32, "07:30-21:30", True, True, True, "garden", 0.68),
    make_lot("SZ-ZJG-001", "暨阳湖生态园停车场", "张家港市", "暨阳湖生态园附近", 120.558500, 31.885500, 300, 134, 4, 32, "00:00-24:00", True, True, True, "lake", 0.78),
    make_lot("SZ-ZJG-002", "暨阳湖东停车场", "张家港市", "暨阳湖东侧入口附近", 120.561500, 31.884500, 220, 102, 4, 32, "07:30-21:30", False, True, True, "lake", 0.66),
    make_lot("SZ-TC-001", "沙溪古镇游客中心停车场", "太仓市", "沙溪镇游客中心附近", 120.970500, 31.480500, 260, 112, 4, 32, "00:00-24:00", True, True, True, "ancient", 0.80),
    make_lot("SZ-TC-002", "沙溪古镇西停车场", "太仓市", "沙溪镇西侧入口附近", 120.967000, 31.480000, 180, 84, 4, 32, "07:30-21:30", False, True, True, "ancient", 0.68),
]


# ---------------------------------------------------------------------------
# Demonstration occupancy patterns. day_type: 1 holiday, 2 weekend, 3 workday
# Each entry: (base, [(peak_center, peak_width, amplitude), ...])
# The rates are generated reference curves for the course demo, not measured data.
# ---------------------------------------------------------------------------
PROFILES = {
    "garden": {
        1: (0.08, [(12.5, 3.0, 0.82), (10.0, 1.6, 0.20), (16.5, 2.5, 0.08)]),
        2: (0.07, [(13.0, 3.0, 0.72), (10.3, 1.6, 0.16), (16.5, 2.5, 0.06)]),
        3: (0.06, [(13.5, 2.5, 0.32), (10.5, 1.8, 0.08)]),
    },
    "ancient": {
        1: (0.08, [(12.8, 3.1, 0.68), (10.8, 1.8, 0.18), (17.5, 2.3, 0.12)]),
        2: (0.07, [(13.2, 3.0, 0.60), (11.0, 1.8, 0.16), (17.5, 2.3, 0.10)]),
        3: (0.06, [(13.5, 2.5, 0.28), (18.0, 2.2, 0.06)]),
    },
    "urban_mid": {
        1: (0.12, [(12.8, 3.8, 0.78), (18.5, 2.8, 0.25)]),
        2: (0.10, [(13.2, 3.8, 0.70), (18.5, 2.8, 0.22)]),
        3: (0.08, [(12.8, 3.2, 0.35), (18.2, 2.8, 0.22)]),
    },
    "mall": {
        1: (0.18, [(14.0, 3.8, 0.62), (19.5, 2.6, 0.28)]),
        2: (0.16, [(14.5, 3.8, 0.58), (19.5, 2.6, 0.26)]),
        3: (0.12, [(18.5, 2.8, 0.36), (12.5, 2.5, 0.18)]),
    },
    "lake": {
        1: (0.08, [(14.0, 3.6, 0.68), (18.5, 2.8, 0.22)]),
        2: (0.07, [(14.3, 3.6, 0.62), (18.5, 2.8, 0.20)]),
        3: (0.06, [(18.0, 2.5, 0.24), (14.0, 3.0, 0.14)]),
    },
    "theme": {
        1: (0.10, [(11.0, 2.2, 0.50), (14.0, 3.0, 0.56)]),
        2: (0.10, [(11.0, 2.2, 0.48), (14.0, 3.0, 0.54)]),
        3: (0.06, [(11.5, 3.0, 0.30), (18.0, 2.0, 0.10)]),
    },
    "culture": {
        1: (0.10, [(13.5, 3.2, 0.68), (10.5, 1.8, 0.18)]),
        2: (0.09, [(13.8, 3.2, 0.60), (10.7, 1.8, 0.16)]),
        3: (0.07, [(13.5, 2.8, 0.28), (18.5, 2.2, 0.10)]),
    },
    "transit": {
        1: (0.15, [(8.5, 1.8, 0.55), (14.0, 3.5, 0.35), (18.0, 2.5, 0.25)]),
        2: (0.14, [(9.0, 2.0, 0.50), (14.5, 3.5, 0.32), (18.0, 2.5, 0.22)]),
        3: (0.12, [(8.0, 1.8, 0.48), (17.8, 2.4, 0.32), (13.0, 3.0, 0.20)]),
    },
}


def occupancy(archetype: str, pressure: float, day_type: int, hour: int) -> float:
    base, peaks = PROFILES[archetype][day_type]
    shaped = sum(amp * math.exp(-0.5 * ((hour - center) / width) ** 2) for center, width, amp in peaks)
    rate = base + pressure * shaped
    return round(max(0.03, min(0.97, rate)), 4)


# ---------------------------------------------------------------------------
# Official holiday arrangements for 2026 and 2027 (General Office of the State Council).
# ---------------------------------------------------------------------------
def daterange(start: date, end: date):
    cur = start
    while cur <= end:
        yield cur
        cur += timedelta(days=1)


HOLIDAYS = []


def add_holiday(name: str, start: date, end: date, note: str):
    for d in daterange(start, end):
        HOLIDAYS.append((d, name, "HOLIDAY", note))


def add_adjusted(d: date, name: str, note: str):
    HOLIDAYS.append((d, name, "ADJUSTED_WORKDAY", note))


add_holiday("元旦", date(2026, 1, 1), date(2026, 1, 3), "放假调休，共3天")
add_adjusted(date(2026, 1, 4), "元旦调休", "调休上班")
add_holiday("春节", date(2026, 2, 15), date(2026, 2, 23), "放假调休，共9天")
add_adjusted(date(2026, 2, 14), "春节调休", "调休上班")
add_adjusted(date(2026, 2, 28), "春节调休", "调休上班")
add_holiday("清明节", date(2026, 4, 4), date(2026, 4, 6), "放假，共3天")
add_holiday("劳动节", date(2026, 5, 1), date(2026, 5, 5), "放假调休，共5天")
add_adjusted(date(2026, 5, 9), "劳动节调休", "调休上班")
add_holiday("端午节", date(2026, 6, 19), date(2026, 6, 21), "放假，共3天")
add_holiday("中秋节", date(2026, 9, 25), date(2026, 9, 27), "放假，共3天")
add_holiday("国庆节", date(2026, 10, 1), date(2026, 10, 7), "放假调休，共7天")
add_adjusted(date(2026, 9, 20), "国庆节调休", "调休上班")
add_adjusted(date(2026, 10, 10), "国庆节调休", "调休上班")

add_holiday("元旦", date(2027, 1, 1), date(2027, 1, 3), "放假，共3天")
add_holiday("春节", date(2027, 2, 5), date(2027, 2, 13), "放假调休，共9天")
add_adjusted(date(2027, 1, 31), "春节调休", "调休上班")
add_adjusted(date(2027, 2, 14), "春节调休", "调休上班")
add_holiday("清明节", date(2027, 4, 3), date(2027, 4, 5), "放假，共3天")
add_holiday("劳动节", date(2027, 5, 1), date(2027, 5, 5), "放假调休，共5天")
add_adjusted(date(2027, 5, 8), "劳动节调休", "调休上班")
add_holiday("端午节", date(2027, 6, 9), date(2027, 6, 9), "放假，共1天")
add_holiday("中秋节", date(2027, 9, 15), date(2027, 9, 15), "放假，共1天")
add_holiday("国庆节", date(2027, 10, 1), date(2027, 10, 7), "放假调休，共7天")
add_adjusted(date(2027, 9, 26), "国庆节调休", "调休上班")
add_adjusted(date(2027, 10, 9), "国庆节调休", "调休上班")
HOLIDAYS.sort(key=lambda x: x[0])


def build_data_sql() -> str:
    lines: list[str] = []
    a = lines.append
    a("-- ============================================================")
    a("-- 姑苏有位 · 基础初始化数据")
    a("-- 由 database/tools/generate_seed.py 生成；全部停车场、目的地坐标、实时余位与")
    a("-- 占用率模式均为课程项目演示数据，不代表任何官方实时信息。")
    a("-- 演示账号：admin / Admin@123，demo / Demo@123，lin / Demo@123")
    a("-- ============================================================")
    a("SET NAMES utf8mb4;")
    a("USE holiday_parking;")
    a("")
    a("-- 1. 用户（密码为 BCrypt 哈希）")
    a("INSERT INTO sys_user (id, username, password_hash, nickname, phone, role, status, created_at) VALUES")
    a(f"  (1, 'admin', {q(USER_HASHES['admin'])}, '运营管理员', NULL, 'ADMIN', 1, DATE_SUB(NOW(), INTERVAL 30 DAY)),")
    a(f"  (2, 'demo', {q(USER_HASHES['demo'])}, '小苏', NULL, 'USER', 1, DATE_SUB(NOW(), INTERVAL 12 DAY)),")
    a(f"  (3, 'lin', {q(USER_HASHES['lin'])}, '林女士', NULL, 'USER', 1, DATE_SUB(NOW(), INTERVAL 9 DAY));")
    a("")
    a("-- 2. 热门出行目的地（共 %d 个）" % len(DESTINATIONS))
    a("INSERT INTO destination (id, name, district, address, longitude, latitude, category, aliases, description, sort_order) VALUES")
    for idx, d in enumerate(DESTINATIONS, start=1):
        name, district, address, lng, lat, category, aliases, desc, order = d
        tail = ";" if idx == len(DESTINATIONS) else ","
        a(f"  ({idx}, {q(name)}, {q(district)}, {q(address)}, {lng:.6f}, {lat:.6f}, {q(category)}, {q(aliases)}, {q(desc)}, {order}){tail}")
    a("")
    a("-- 3. 停车场资源（共 %d 个，包含 total/free/price 等完整业务字段）" % len(LOTS))
    a("INSERT INTO parking_lot (id, code, name, district, address, longitude, latitude, total_spaces, free_spaces, price_per_hour, daily_cap, open_hours, has_charging, has_accessible, has_guard, operator, data_source, notice, status, created_at, updated_at) VALUES")
    for idx, lot in enumerate(LOTS, start=1):
        tail = ";" if idx == len(LOTS) else ","
        a("  ({id}, {code}, {name}, {district}, {address}, {lng:.6f}, {lat:.6f}, {total}, {free}, {price:.2f}, {cap:.2f}, {hours}, {charging}, {accessible}, {guard}, {operator}, {source}, {notice}, 'OPEN', DATE_SUB(NOW(), INTERVAL 20 DAY), DATE_SUB(NOW(), INTERVAL {mins} MINUTE)){tail}".format(
            id=idx, code=q(lot["code"]), name=q(lot["name"]), district=q(lot["district"]), address=q(lot["address"]),
            lng=lot["lng"], lat=lot["lat"], total=lot["total"], free=lot["free"], price=lot["price"], cap=lot["cap"],
            hours=q(lot["hours"]), charging=b(lot["charging"]), accessible=b(lot["accessible"]), guard=b(lot["guard"]),
            operator=q(lot["operator"]), source=q(lot["source"]), notice=q(lot["notice"]), mins=12 + idx * 5, tail=tail))
    a("")
    a("-- 4. 2026 / 2027 年官方放假与调休安排（显式登记日；普通周末和工作日由程序按规则推导）")
    a("INSERT INTO holiday_calendar (calendar_date, holiday_name, day_type, description) VALUES")
    for idx, (d, name, dtype, note) in enumerate(HOLIDAYS, start=1):
        tail = ";" if idx == len(HOLIDAYS) else ","
        a(f"  ('{d.isoformat()}', {q(name)}, '{dtype}', {q(note)}){tail}")
    a("")
    a("-- 5. 分时占用率模式样本：每个停车场 × 3 种日类型 × 24 小时")
    a("INSERT INTO occupancy_pattern (lot_id, day_type, hour_slot, occupancy_rate, sample_days, updated_at) VALUES")
    pattern_rows = []
    for idx, lot in enumerate(LOTS, start=1):
        for day_type in (1, 2, 3):
            sample_days = {1: 18 + (idx * 7) % 9, 2: 28 + (idx * 5) % 15, 3: 36 + (idx * 7) % 21}[day_type]
            for hour in range(24):
                rate = occupancy(lot["archetype"], lot["pressure"], day_type, hour)
                pattern_rows.append(f"  ({idx}, {day_type}, {hour}, {rate:.4f}, {sample_days}, DATE_SUB(NOW(), INTERVAL 1 DAY))")
    a(",\n".join(pattern_rows) + ";")
    a("")
    a("-- 6. 收藏")
    a("INSERT INTO favorite (user_id, lot_id, created_at) VALUES")
    a("  (2, 2, DATE_SUB(NOW(), INTERVAL 3 DAY)),")
    a("  (2, 13, DATE_SUB(NOW(), INTERVAL 2 DAY)),")
    a("  (2, 9, DATE_SUB(NOW(), INTERVAL 1 DAY)),")
    a("  (3, 8, DATE_SUB(NOW(), INTERVAL 2 DAY)),")
    a("  (3, 23, DATE_SUB(NOW(), INTERVAL 6 HOUR));")
    a("")
    a("-- 7. 余位上报：待审核 / 已采纳 / 未采纳三种状态")
    a("-- 已采纳的历史上报在当前登记值中有所体现；待审核记录不会改变 parking_lot.free_spaces")
    a("INSERT INTO parking_report (id, user_id, lot_id, reported_free, remark, status, reviewed_by, reviewed_at, review_note, created_at) VALUES")
    a("  (1, 2, 23, 152, '同里游客中心还有余位，入口通行顺畅。', 'APPROVED', 1, DATE_SUB(NOW(), INTERVAL 115 HOUR), '已核对，感谢分享。', DATE_SUB(NOW(), INTERVAL 120 HOUR)),")
    a("  (2, 3, 13, 132, '湖西停车楼空位较充足，入口较顺畅。', 'APPROVED', 1, DATE_SUB(NOW(), INTERVAL 20 HOUR), '与同时段信息一致，已更新。', DATE_SUB(NOW(), INTERVAL 22 HOUR)),")
    a("  (3, 2, 2, 60, '白塔东路停车场看起来还有不少车位。', 'REJECTED', 1, DATE_SUB(NOW(), INTERVAL 36 HOUR), '与同时段其他上报差异较大，暂未采纳。', DATE_SUB(NOW(), INTERVAL 40 HOUR)),")
    a("  (4, 3, 7, 999, '车位很多。', 'REJECTED', 1, DATE_SUB(NOW(), INTERVAL 25 HOUR), '上报数量超过该停车场总泊位，未采纳。', DATE_SUB(NOW(), INTERVAL 27 HOUR)),")
    a("  (5, 2, 1, 14, '东北街入口排队约十分钟，场内还有少量空位。', 'PENDING', NULL, NULL, '', DATE_SUB(NOW(), INTERVAL 25 MINUTE)),")
    a("  (6, 3, 13, 134, '地下车库空位较充足，入口无需长时间排队。', 'PENDING', NULL, NULL, '', DATE_SUB(NOW(), INTERVAL 12 MINUTE)),")
    a("  (7, 2, 3, 11, '园林路停车楼余位不多，进场需要稍等。', 'PENDING', NULL, NULL, '', DATE_SUB(NOW(), INTERVAL 7 MINUTE));")
    a("")
    return "\n".join(lines) + "\n"


def main():
    data_sql = build_data_sql()
    schema_sql = (ROOT / "01_schema.sql").read_text(encoding="utf-8")
    (ROOT / "02_seed_data.sql").write_text(data_sql, encoding="utf-8", newline="\n")
    combined = schema_sql.rstrip() + "\n\n" + data_sql
    (ROOT / "init.sql").write_text(combined, encoding="utf-8", newline="\n")
    print(f"destinations={len(DESTINATIONS)} lots={len(LOTS)} patterns={len(LOTS) * 72} holidays={len(HOLIDAYS)}")
    # quick sanity check for every destination having at least one nearby lot
    def dist(a, b):
        lng1, lat1, lng2, lat2 = map(math.radians, [a[0], a[1], b[0], b[1]])
        x = (lng2 - lng1) * math.cos((lat1 + lat2) / 2)
        y = lat2 - lat1
        return round(math.sqrt(x * x + y * y) * 6371 * 1000 * 1.25)
    print("nearby counts within 3000m:", [sum(1 for l in LOTS if dist((d[3], d[4]), (l["lng"], l["lat"])) <= 3000) for d in DESTINATIONS])
    print("min nearby count:", min(sum(1 for l in LOTS if dist((d[3], d[4]), (l["lng"], l["lat"])) <= 3000) for d in DESTINATIONS))


if __name__ == "__main__":
    main()
