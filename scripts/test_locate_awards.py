#!/usr/bin/env python3
"""
locate_awards.py 의 순수 함수(장소·가게 선택)와 수상 목록 파일 테스트. DB 와 인증키가 필요 없다.

    python3 -m unittest discover -s scripts -p "test_*.py"
"""

import csv
import os
import sys
import unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

import locate_awards as la  # noqa: E402
import match_tourapi as mt  # noqa: E402


def spot(name, address="서울 가구 나로 1", group="FD6"):
    return la.Spot(name, address, 37.5, 127.0, group)


class PickSpotTest(unittest.TestCase):
    def test_same_name_in_same_sido_and_food_group_only(self):
        spots = [spot("가나식당", "부산 가구 나로 1"), spot("가나식당", group="PK6"), spot("가나식당"),
                 spot("가나식당별관")]
        self.assertEqual(la.pick_spot("가나식당", "서울", spots), (spots[2], ""))

    def test_several_or_none_are_not_picked(self):
        self.assertEqual(la.pick_spot("가나식당", "서울", [spot("가나식당"), spot("가나식당")]), (None, la.AMBIGUOUS))
        self.assertEqual(la.pick_spot("가나식당", "서울", [spot("다라식당")]), (None, la.NOT_FOUND))

    def test_full_name_and_district_narrow_several_results(self):
        spots = [spot("가나식당"), spot("가나식당 강남점", "서울 나구 다로 2")]
        self.assertEqual(la.pick_spot("가나식당", "서울", spots), (spots[0], ""))
        self.assertEqual(la.pick_spot("가나식당", "서울", spots, "서울특별시 나구"), (spots[1], ""))


class PickStoreTest(unittest.TestCase):
    def test_matches_list_name_or_kakao_name(self):
        stores = [mt.Candidate(1, "다라", 37.5, 127.0), mt.Candidate(2, "Gana", 37.5, 127.0)]
        self.assertEqual(la.pick_store("가나", spot("gana"), stores).store_id, 2)
        self.assertIsNone(la.pick_store("마바", spot("사아"), stores))


class AwardFileTest(unittest.TestCase):
    def test_columns_grades_and_no_duplicate_award(self):
        with open(la.CSV_PATH, encoding="utf-8", newline="") as f:
            reader = csv.DictReader(f)
            self.assertEqual(reader.fieldnames, la.FIELDS)
            rows = list(reader)
        allowed = {"MICHELIN": {"1", "2", "3", "BIB"}, "BLUE_RIBBON": {"1", "2", "3"}}
        for row in rows:
            self.assertIn(row["grade"], allowed[row["award_type"]], row["name"])
            self.assertTrue(row["source_url"].startswith("https://"), row["name"])
        keys = [(r["sido"], r["name"], r["award_type"], r["award_year"]) for r in rows]
        self.assertEqual(len(keys), len(set(keys)))


if __name__ == "__main__":
    unittest.main()
