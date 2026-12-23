#!/usr/bin/env python3
"""
match_tourapi.py 의 순수 함수(이름 정규화·연결·응답 해석) 테스트. DB 와 인증키가 필요 없다.

    python3 -m unittest discover -s scripts -p "test_*.py"
"""

import json
import os
import sys
import unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

import match_tourapi as mt  # noqa: E402

LAT, LNG = 37.5, 127.0
METER = 1 / 111_195  # 위도 1m


def place(title, content_id="1"):
    return mt.Place(content_id, title, LAT, LNG, "", "")


def grid(*stores):
    cells = {}
    for store_id, name, meters in stores:
        lat = LAT + meters * METER
        cells.setdefault(mt.cell(lat, LNG), []).append(mt.Candidate(store_id, name, lat, LNG))
    return cells


def body(items, total, code="0000"):
    return json.dumps({"response": {"header": {"resultCode": code},
                                    "body": {"items": items, "totalCount": total}}})


class NameTest(unittest.TestCase):
    def test_removes_company_note_symbols_and_branch_suffix(self):
        self.assertEqual(mt.normalize_name("(주)Ab & C (본관) 강남점"), "ab앤c강남")

    def test_keys_include_name_without_spaced_branch(self):
        self.assertIn("가나식당", mt.name_keys("가나식당 만수점"))
        self.assertNotIn("", mt.name_keys("가나 반점"))


class MatchTest(unittest.TestCase):
    def test_same_name_wins_over_nearer_partial_name(self):
        matches = mt.match_places([place("가나식당")], grid((1, "가나", 5), (2, "가나식당", 60)))
        self.assertEqual([(m.store_id, m.exact) for m in matches], [(2, True)])

    def test_distance_limits(self):
        self.assertEqual(mt.match_places([place("가나식당")], grid((1, "가나식당", 130))), [])
        self.assertEqual(mt.match_places([place("가나식당")], grid((1, "가나", 70))), [])

    def test_one_store_is_used_once(self):
        matches = mt.match_places([place("가나식당", "1"), place("가나식당", "2")], grid((1, "가나식당", 5)))
        self.assertEqual(len(matches), 1)


class ParseTest(unittest.TestCase):
    def test_reads_items_and_skips_missing_coordinates(self):
        items = {"item": [
            {"contentid": "1", "title": "가", "mapx": "127.0", "mapy": "37.5", "firstimage": "u", "cpyrhtDivCd": "Type3"},
            {"contentid": "2", "title": "나", "mapx": "", "mapy": ""},
        ]}
        places, total = mt.parse_page(body(items, 2))
        self.assertEqual((total, [(p.content_id, p.license_type) for p in places]), (2, [("1", "Type3")]))

    def test_empty_items_and_error_code(self):
        self.assertEqual(mt.parse_page(body("", 0)), ([], 0))
        with self.assertRaises(ValueError):
            mt.parse_page(body("", 0, "22"))


if __name__ == "__main__":
    unittest.main()
