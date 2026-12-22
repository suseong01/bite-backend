#!/usr/bin/env python3
"""
seed_dummy.py 의 순수 함수(쿼터·데이터 생성·SQL 생성) 테스트. DB 와 docker 가 필요 없다.

    python3 -m unittest discover -s scripts -p "test_*.py"
"""

import os
import re
import sys
import tempfile
import unittest
from datetime import datetime, timedelta
from pathlib import Path

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

import seed_dummy as sd  # noqa: E402

ANCHOR = datetime(2026, 12, 21, 12, 0, 0)
ID_BASE = {"member": 1, "review": 1}


def fake_stores(per_sido: int = 600) -> list:
    """시도 4곳(각 3개 구)에 카테고리 1~9 를 섞은 가짜 가게."""
    stores = []
    sid = 1
    for sido in range(1, 5):
        for i in range(per_sido):
            region = sido * 10 + (i % 3)
            stores.append(sd.Store(sid, region, sido, 1 + (i % 9)))
            sid += 1
    return stores


class QuotaTest(unittest.TestCase):
    def test_big_cities_get_more_and_sum_is_close_to_target(self):
        regions = [
            sd.RegionStat(1, 100, "서울특별시", 14000), sd.RegionStat(2, 100, "서울특별시", 9000),
            sd.RegionStat(3, 200, "경기도", 14000), sd.RegionStat(4, 300, "전북특별자치도", 10000),
        ]  # fmt: skip
        # 실제처럼 기타 시도가 여럿이어야 기타 몫(25%)이 나뉜다
        regions += [sd.RegionStat(10 + i, 1000 + i, f"기타{i}도", 10000) for i in range(7)]
        quotas = sd.compute_quotas(regions, 1000)
        seoul = quotas[1] + quotas[2]
        gyeonggi = quotas[3]
        jeonbuk = quotas[4]
        self.assertGreater(seoul, gyeonggi)
        self.assertGreater(gyeonggi, jeonbuk)
        self.assertAlmostEqual(sum(quotas.values()), 1000, delta=15)

    def test_quota_never_exceeds_store_count(self):
        quotas = sd.compute_quotas([sd.RegionStat(1, 100, "서울특별시", 3)], 5000)
        self.assertEqual(quotas[1], 3)


class DatasetTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.stores = fake_stores()
        cls.scale = sd.Scale(members=400, hot_stores=len(cls.stores), event_stores=4)
        cls.data = sd.build_dataset(cls.scale, cls.stores, 7, ANCHOR, ID_BASE)
        cls.members = {m.id: m for m in cls.data.members}

    def test_deterministic_for_same_seed_and_different_for_other_seed(self):
        again = sd.build_dataset(self.scale, self.stores, 7, ANCHOR, ID_BASE)
        other = sd.build_dataset(self.scale, self.stores, 8, ANCHOR, ID_BASE)
        self.assertEqual(sd.to_sql(self.data), sd.to_sql(again))
        self.assertNotEqual(sd.to_sql(self.data), sd.to_sql(other))

    def test_member_review_pair_is_unique(self):
        pairs = [(r.member_id, r.store_id) for r in self.data.reviews]
        self.assertEqual(len(pairs), len(set(pairs)))

    def test_rating_is_in_range_with_one_decimal(self):
        for r in self.data.reviews:
            self.assertGreaterEqual(r.rating, 1.0)
            self.assertLessEqual(r.rating, 5.0)
            self.assertAlmostEqual(r.rating * 10, round(r.rating * 10), places=6)

    def test_content_and_menu_limits(self):
        for r in self.data.reviews:
            self.assertTrue(0 < len(r.content) <= 1000)
            self.assertLessEqual(len(r.menus), 3)
            for menu in r.menus:
                self.assertLessEqual(len(menu), 50)

    def test_email_and_nickname_are_unique_and_fit_columns(self):
        emails = [m.email for m in self.data.members]
        nicks = [m.nickname for m in self.data.members]
        self.assertEqual(len(emails), len(set(emails)))
        self.assertEqual(len(nicks), len(set(nicks)))
        self.assertTrue(all(len(n) <= 30 for n in nicks))
        self.assertTrue(all(re.fullmatch(r"seed\d{5}\.[a-z]{3}@dummy\.bite\.test", e) for e in emails))

    def test_ids_start_at_base_and_are_unique(self):
        ids = [m.id for m in self.data.members]
        self.assertEqual(ids, list(range(ID_BASE["member"], ID_BASE["member"] + len(ids))))
        rids = [r.id for r in self.data.reviews]
        self.assertEqual(len(rids), len(set(rids)))
        self.assertEqual(min(rids), ID_BASE["review"])

    def test_reviews_are_not_in_the_future_nor_before_joining(self):
        for r in self.data.reviews:
            member = self.members[r.member_id]
            self.assertLessEqual(r.created_at, ANCHOR)
            self.assertGreaterEqual(r.created_at, member.created_at)
            if member.withdrawn_at:
                self.assertLessEqual(r.created_at, member.withdrawn_at)

    def test_always_five_reviewers_only_give_five(self):
        fiv = {m.id for m in self.data.members if m.tag == "fiv"}
        self.assertTrue(fiv)
        for r in self.data.reviews:
            if r.member_id in fiv:
                self.assertEqual(r.rating, 5.0)

    def test_lurkers_have_no_reviews_but_follow_others(self):
        lur = {m.id for m in self.data.members if m.tag == "lur"}
        self.assertTrue(lur)
        self.assertFalse(any(r.member_id in lur for r in self.data.reviews))
        self.assertTrue(any(f.follower_id in lur for f in self.data.follows))

    def test_event_burst_stays_within_three_days_and_new_accounts(self):
        events = [m for m in self.data.members if m.tag == "evt"]
        self.assertEqual(len(events), self.scale.event_stores * sd.EVENT_ACCOUNTS_PER_STORE)
        event_ids = {m.id for m in events}
        by_store = {}
        for r in self.data.reviews:
            if r.member_id in event_ids:
                self.assertGreaterEqual(r.rating, 4.8)
                by_store.setdefault(r.store_id, []).append(r)
        self.assertEqual(len(by_store), self.scale.event_stores)
        for reviews in by_store.values():
            times = [r.created_at for r in reviews]
            self.assertLessEqual(max(times) - min(times), timedelta(days=3))
        per_member = {}
        for r in self.data.reviews:
            if r.member_id in event_ids:
                per_member[r.member_id] = per_member.get(r.member_id, 0) + 1
        self.assertTrue(all(n <= 3 for n in per_member.values()))

    def test_has_withdrawn_hidden_and_all_archetypes(self):
        self.assertTrue(any(m.status == "WITHDRAWN" for m in self.data.members))
        self.assertTrue(any(r.status == "HIDDEN" for r in self.data.reviews))
        tags = {m.tag for m in self.data.members}
        self.assertEqual(tags, {t for t, _ in sd.ARCHETYPES} | {"evt"})

    def test_experts_concentrate_on_one_category(self):
        store_cat = {s.id: s.category_id for s in self.stores}
        exp = {m.id: m for m in self.data.members if m.tag == "exp"}
        counts = {}
        for r in self.data.reviews:
            if r.member_id in exp:
                counts.setdefault(r.member_id, {}).setdefault(store_cat[r.store_id], 0)
                counts[r.member_id][store_cat[r.store_id]] += 1
        shares = [max(c.values()) / sum(c.values()) for c in counts.values() if sum(c.values()) >= 20]
        self.assertTrue(shares)
        self.assertGreater(sum(shares) / len(shares), 0.5)

    def test_follows_are_valid(self):
        ids = set(self.members)
        pairs = [(f.follower_id, f.following_id) for f in self.data.follows]
        self.assertEqual(len(pairs), len(set(pairs)))
        for a, b in pairs:
            self.assertNotEqual(a, b)
            self.assertIn(a, ids)
            self.assertIn(b, ids)
        for f in self.data.follows:
            self.assertLessEqual(f.created_at, ANCHOR)

    def test_followers_concentrate_on_influencers(self):
        counts = {}
        for f in self.data.follows:
            counts[f.following_id] = counts.get(f.following_id, 0) + 1
        inf = [counts.get(m.id, 0) for m in self.data.members if m.tag == "inf"]
        nor = [counts.get(m.id, 0) for m in self.data.members if m.tag == "nor"]
        self.assertGreater(sum(inf) / len(inf), 3 * (sum(nor) / len(nor)))

    def test_reviews_only_target_given_stores(self):
        store_ids = {s.id for s in self.stores}
        self.assertTrue(all(r.store_id in store_ids for r in self.data.reviews))

    def test_empty_stores_is_rejected(self):
        with self.assertRaises(ValueError):
            sd.build_dataset(self.scale, [], 1, ANCHOR, ID_BASE)


class SqlTest(unittest.TestCase):
    def test_string_escape(self):
        self.assertEqual(sd.sql_str("it's \\ ok"), "'it''s \\\\ ok'")

    def test_transaction_wrap_and_chunking(self):
        stores = fake_stores(200)
        data = sd.build_dataset(sd.Scale(300, len(stores), 2), stores, 3, ANCHOR, ID_BASE)
        sql = sd.to_sql(data)
        self.assertTrue(sql.startswith("SET NAMES utf8mb4;"))
        self.assertIn("START TRANSACTION;", sql)
        self.assertTrue(sql.rstrip().endswith("COMMIT;"))
        for table in ("member", "review", "review_menu", "member_follow"):
            self.assertIn(f"INSERT INTO {table} ", sql)
        self.assertLess(sql.index("INSERT INTO member "), sql.index("INSERT INTO review "))
        self.assertLess(sql.index("INSERT INTO review "), sql.index("INSERT INTO review_menu"))
        for stmt in sql.split("INSERT INTO ")[1:]:
            self.assertLessEqual(stmt.count("\n("), sd.INSERT_CHUNK)
        self.assertNotIn("password_hash) VALUES", sql)
        self.assertIn(", NULL, '", sql)  # 비밀번호 해시는 NULL

    def test_reset_only_targets_seed_members_and_deletes_children_first(self):
        sql = sd.reset_sql()
        self.assertIn("seed%@dummy.bite.test", sql)
        self.assertLess(sql.index("DELETE FROM reviewer_stat"), sql.index("DELETE FROM review WHERE"))
        self.assertLess(sql.index("DELETE FROM review WHERE"), sql.index("DELETE FROM member WHERE"))
        self.assertLess(sql.index("DELETE FROM member_follow WHERE follower_id"), sql.index("DELETE FROM member WHERE"))
        self.assertNotIn("DELETE FROM store WHERE", sql)
        for line in sql.splitlines():
            if line.startswith("DELETE"):
                self.assertIn("seed%@dummy.bite.test", line)

    def test_reset_also_clears_store_score_before_reviews_are_deleted(self):
        sql = sd.reset_sql()
        self.assertIn("DELETE FROM store_score", sql)
        self.assertLess(sql.index("DELETE FROM store_score"), sql.index("DELETE FROM review WHERE"))


class ScoresTest(unittest.TestCase):
    def setUp(self):
        self.stores = fake_stores(100)
        self.data = sd.build_dataset(sd.SCALES["small"], self.stores, 1, ANCHOR, ID_BASE)
        self.scores = sd.build_scores(self.data, self.stores, ANCHOR)

    def test_all_four_tables_are_filled(self):
        for table in ("reviewer_stat", "reviewer_expertise", "review_weight", "store_score"):
            self.assertTrue(self.scores[table], table)

    def test_only_visible_reviews_of_active_members_get_weight(self):
        members = {m.id: m for m in self.data.members}
        counted = [r for r in self.data.reviews if r.status == "VISIBLE" and members[r.member_id].status == "ACTIVE"]
        self.assertEqual(len(counted), len(self.scores["review_weight"]))

    def test_one_store_score_row_per_reviewed_store(self):
        members = {m.id: m for m in self.data.members}
        stores = {r.store_id for r in self.data.reviews if r.status == "VISIBLE" and members[r.member_id].status == "ACTIVE"}
        self.assertEqual(len(stores), len(self.scores["store_score"]))

    def test_scores_are_deterministic(self):
        again = sd.build_scores(self.data, self.stores, ANCHOR)
        self.assertEqual(self.scores, again)

    def test_to_sql_inserts_scores_after_reviews(self):
        sql = sd.to_sql(self.data, self.scores)
        self.assertLess(sql.index("INSERT INTO review "), sql.index("INSERT INTO review_weight"))
        self.assertLess(sql.index("INSERT INTO review_weight"), sql.index("INSERT INTO store_score"))
        self.assertNotIn("INSERT INTO store_score", sd.to_sql(self.data))


class RunHintTest(unittest.TestCase):
    def test_windows_uses_py_launcher_and_others_use_python3(self):
        from unittest import mock
        with mock.patch.object(sd.sys, "platform", "win32"):
            self.assertEqual("py -3 scripts/seed_dummy.py verify", sd.run_hint("verify"))
        with mock.patch.object(sd.sys, "platform", "darwin"):
            self.assertEqual("python3 scripts/seed_dummy.py verify", sd.run_hint("verify"))


class SnapshotTest(unittest.TestCase):
    def test_ids_are_written_relative_to_base_and_others_are_quoted(self):
        sql = sd.snapshot_select("review_weight", ["review_id", "weight", "calculated_at"], {"review_id": "r"},
                                 {"m": 10, "r": 500}, "review_id > 0", "review_id")
        self.assertIn("CONCAT('@rb+', review_id - 500)", sql)
        self.assertIn("QUOTE(weight)", sql)
        self.assertIn("QUOTE(calculated_at)", sql)
        self.assertIn("ORDER BY review_id", sql)

    def test_member_ids_use_member_base(self):
        sql = sd.snapshot_select("reviewer_stat", ["member_id"], {"member_id": "m"}, {"m": 10, "r": 500}, "1", "member_id")
        self.assertIn("CONCAT('@mb+', member_id - 10)", sql)

    def test_every_snapshot_table_has_a_scope_and_known_id_kinds(self):
        scopes = sd._seed_scope(None)
        for table, columns, kinds, scope_kind in sd.SNAPSHOT_TABLES:
            self.assertIn(scope_kind, scopes, table)
            self.assertTrue(set(kinds.values()) <= {"m", "r"}, table)

    def test_snapshot_covers_data_and_scores_in_fk_order(self):
        names = [t[0] for t in sd.SNAPSHOT_TABLES]
        self.assertEqual(["member", "review", "review_menu", "member_follow", "reviewer_stat", "reviewer_expertise",
                          "review_weight", "store_score"], names)

    def test_review_menu_snapshot_skips_auto_increment_id(self):
        columns = {t[0]: t[1] for t in sd.SNAPSHOT_TABLES}["review_menu"]
        self.assertEqual(["review_id", "menu_name"], columns)

    def test_read_snapshot_header_accepts_only_current_format(self):
        with tempfile.TemporaryDirectory() as tmp:
            new = Path(tmp) / "new.sql"
            new.write_text(sd.SNAPSHOT_HEADER + " members=425 reviews=7143\nSET NAMES utf8mb4;\n", encoding="utf-8")
            self.assertEqual((425, 7143), sd.read_snapshot_header(new))
            old = Path(tmp) / "old.sql"
            old.write_text("-- seed_dummy scores v2 members=1 reviews=2 fp=3\n", encoding="utf-8")
            self.assertIsNone(sd.read_snapshot_header(old))
            self.assertIsNone(sd.read_snapshot_header(Path(tmp) / "none.sql"))

    def test_snapshot_path_depends_on_scale_and_seed(self):
        self.assertNotEqual(sd.snapshot_path("small", 1), sd.snapshot_path("small", 2))
        self.assertNotEqual(sd.snapshot_path("small", 1), sd.snapshot_path("medium", 1))


class HotStoresTest(unittest.TestCase):
    def test_format_sorts_ids_and_parse_is_its_inverse(self):
        line = sd.format_hot_stores_line([30, 5, 12])
        self.assertEqual("-- hot_stores=5,12,30", line)
        self.assertEqual([5, 12, 30], sd.parse_hot_stores_line(line))
        self.assertEqual([5, 12, 30], sd.parse_hot_stores_line(line + "\n"))

    def test_parse_rejects_other_lines_empty_and_non_numeric(self):
        self.assertIsNone(sd.parse_hot_stores_line("-- seed_dummy scores v2 members=1 reviews=2 fp=3"))
        self.assertIsNone(sd.parse_hot_stores_line("-- hot_stores="))
        self.assertIsNone(sd.parse_hot_stores_line("-- hot_stores=1,x,3"))
        self.assertIsNone(sd.parse_hot_stores_line("SET NAMES utf8mb4;"))

    def test_read_finds_line_within_first_lines_and_ignores_missing_file(self):
        with tempfile.TemporaryDirectory() as tmp:
            path = Path(tmp) / "snap.sql"
            path.write_text("-- seed_dummy scores v2 members=1 reviews=2 fp=3\n"
                            + sd.format_hot_stores_line([7, 3]) + "\nSET NAMES utf8mb4;\n", encoding="utf-8")
            self.assertEqual([3, 7], sd.read_hot_stores(path))
            self.assertIsNone(sd.read_hot_stores(Path(tmp) / "none.sql"))
            old = Path(tmp) / "old.sql"  # 가게 목록이 없는 예전 형식
            old.write_text("-- seed_dummy scores v1 members=1 reviews=2 fp=3\nSET NAMES utf8mb4;\n", encoding="utf-8")
            self.assertIsNone(sd.read_hot_stores(old))

    def test_snapshot_header_is_v3_so_old_snapshots_do_not_match(self):
        self.assertTrue(sd.SNAPSHOT_HEADER.endswith("v3"))

    def test_same_hot_stores_give_same_dataset_even_if_other_stores_change(self):
        hot = fake_stores(100)
        a = sd.build_dataset(sd.SCALES["small"], hot, 1, ANCHOR, ID_BASE)
        b = sd.build_dataset(sd.SCALES["small"], list(reversed(hot)), 1, ANCHOR, ID_BASE)
        key = lambda d: [(r.id, r.member_id, r.store_id, r.rating) for r in d.reviews]  # noqa: E731
        self.assertEqual(key(a), key(b))

    def test_load_stores_by_ids_builds_in_query_and_skips_empty(self):
        class FakeDb:
            sql = ""

            def rows(self, sql):
                self.sql = sql
                return [["1070", "15", "3", "2"]]

        db = FakeDb()
        self.assertEqual([sd.Store(1070, 15, 3, 2)], sd.load_stores_by_ids(db, [1070, 9]))
        self.assertIn("s.id IN (1070, 9)", db.sql)
        self.assertEqual([], sd.load_stores_by_ids(db, []))


if __name__ == "__main__":
    unittest.main()
