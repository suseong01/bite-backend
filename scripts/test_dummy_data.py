#!/usr/bin/env python3
"""
dummy_data.py 의 순수 함수(쿼터·데이터 생성·SQL 생성) 테스트. DB 와 docker 가 필요 없다.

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

import dummy_data as sd  # noqa: E402
import dummy_menus  # noqa: E402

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


class SpecialtyStoresTest(unittest.TestCase):
    """특화 가게를 리뷰가 몰리는 가게에 넣는 규칙과 인기도 하한(이슈 #151)."""

    SPECIALTIES = range(10, 17)

    def candidates(self, per: int, first_id: int = 10001) -> list:
        ids = iter(range(first_id, first_id + 7 * per))
        return [sd.Store(next(ids), 10 + (i % 3), 1 + (i % 4), 1, sp) for sp in self.SPECIALTIES for i in range(per)]

    def test_adds_only_the_missing_number_per_specialty_without_duplicates(self):
        hot = [sd.Store(1, 10, 1, 1), sd.Store(2, 10, 1, 1, 10), sd.Store(3, 10, 1, 1, 10)]
        candidates = [hot[1]] + [sd.Store(i, 10, 1, 1, 10) for i in (4, 5, 6)] + [sd.Store(7, 10, 1, 3, 12)]
        result = sd.add_specialty_stores(hot, candidates, 3)
        self.assertEqual([1, 2, 3, 4, 7], [s.id for s in result])  # 냉면은 1곳만 보충, 라멘은 후보가 1곳뿐이다
        self.assertEqual(result, sd.add_specialty_stores(hot, candidates, 3))

    def test_zero_or_already_enough_adds_nothing(self):
        hot = [sd.Store(2, 10, 1, 1, 10)]
        self.assertEqual(hot, sd.add_specialty_stores(hot, [sd.Store(4, 10, 1, 1, 10)], 1))
        self.assertEqual(hot, sd.add_specialty_stores(hot, [sd.Store(4, 10, 1, 1, 10)], 0))

    def test_every_scale_asks_for_specialty_stores(self):
        self.assertTrue(all(s.specialty_stores >= 20 for s in sd.SCALES.values()))

    def test_small_scale_gives_ten_national_candidates_per_specialty(self):
        scale = sd.SCALES["small"]
        stores = sd.add_specialty_stores(fake_stores(125), self.candidates(scale.specialty_stores),
                                         scale.specialty_stores)
        for seed in (1, 2, 3):
            data = sd.build_dataset(scale, stores, seed, ANCHOR, ID_BASE)
            self.assertEqual(data.reviews, sd.build_dataset(scale, stores, seed, ANCHOR, ID_BASE).reviews)
            _, stats = sd.build_scores_with_stats(data, stores, ANCHOR)
            counts = {sp: 0 for sp in self.SPECIALTIES}
            for s in stores:
                _, n, reviewers = stats.get(s.id, (0, 0, 0))
                if s.specialty_category_id and n >= sd.MIN_REVIEW_COUNT and reviewers >= sd.MIN_REVIEWER_COUNT:
                    counts[s.specialty_category_id] += 1
            self.assertGreaterEqual(min(counts.values()), 10, (seed, counts))

    def test_load_specialty_stores_limits_per_specialty_and_parses_rows(self):
        class FakeDb:
            sql = ""

            def rows(self, sql):
                self.sql = sql
                return [["7", "15", "3", "2", "12"]]

        db = FakeDb()
        self.assertEqual([sd.Store(7, 15, 3, 2, 12)], sd.load_specialty_stores(db, 20, 5))
        self.assertIn("PARTITION BY s.specialty_category_id", db.sql)
        self.assertIn("rn <= 20", db.sql)
        self.assertEqual([], sd.load_specialty_stores(None, 0, 5))


class StoreSelectionTest(unittest.TestCase):
    """시군구 최소 가게 수, 최소 리뷰 수, 수상 가게 연결(이슈 #159)."""

    def test_every_region_gets_the_minimum_unless_it_has_fewer_stores(self):
        regions = [sd.RegionStat(1, 100, "서울특별시", 5000), sd.RegionStat(2, 100, "서울특별시", 4)]
        quotas = sd.compute_quotas(regions, 5, 10)
        self.assertEqual((quotas[1], quotas[2]), (10, 4))

    def test_every_store_gets_the_minimum_reviews(self):
        stores = fake_stores(100)
        scale = sd.Scale(members=300, hot_stores=len(stores), event_stores=0, min_store_reviews=3)
        data = sd.build_dataset(scale, stores, 5, ANCHOR, ID_BASE)
        counts = {s.id: 0 for s in stores}
        for r in data.reviews:
            counts[r.store_id] += 1
        self.assertGreaterEqual(min(counts.values()), 3)
        pairs = [(r.member_id, r.store_id) for r in data.reviews]
        self.assertEqual(len(pairs), len(set(pairs)))

    def test_award_store_gets_far_more_reviews(self):
        stores = fake_stores(100)
        stores[0] = sd.Store(1, 10, 1, 1, awarded=True)
        data = sd.build_dataset(sd.Scale(300, len(stores), 0), stores, 5, ANCHOR, ID_BASE)
        count = sum(r.store_id == 1 for r in data.reviews)
        self.assertGreater(count, 2 * len(data.reviews) / len(stores))

    def test_award_store_is_found_by_name_and_address(self):
        class FakeDb:
            def rows(self, sql):
                return [["3", "가나", "다른 주소"], ["4", "가나", "서울 나로 1"]]

        rows = [{"store_name": "가나", "address": "서울 나로 1"}]
        self.assertEqual(sd.resolve_award_stores(FakeDb(), rows), {("가나", "서울 나로 1"): 4})


class AwardSqlTest(unittest.TestCase):
    ROWS = [{"store_name": "가", "address": "주소", "award_type": "MICHELIN", "grade": "1", "award_year": "2026"}] * 2

    def test_one_row_per_store_type_and_year_and_unknown_store_is_skipped(self):
        other = dict(self.ROWS[0], store_name="나")
        self.assertEqual(sd.build_award_rows([*self.ROWS, other], {("가", "주소"): 7}, 3),
                         ["(7, 'MICHELIN', '1', 2026, 3)"])

    def test_insert_and_reset_only_touch_seed_member_awards(self):
        data = sd.build_dataset(sd.Scale(50, 20, 0), fake_stores(5), 1, ANCHOR, ID_BASE)
        self.assertIn("INSERT IGNORE INTO store_award", sd.to_sql(data, awards=["(7, 'MICHELIN', '1', 2026, 1)"]))
        sql = sd.reset_sql()
        self.assertIn("DELETE FROM store_award WHERE created_by IN", sql)
        self.assertLess(sql.index("DELETE FROM store_award"), sql.index("DELETE FROM member WHERE"))


class ContentTest(unittest.TestCase):
    def test_josa_follows_final_consonant(self):
        self.assertEqual([sd.josa(w, "이", "가") for w in ("짬뽕", "파스타", "BLT")], ["이", "가", "가"])

    def test_low_rating_never_gets_praise(self):
        rng = __import__("random").Random(1)
        for _ in range(300):
            text = sd._content(rng, 2.0, ["파스타"], [])
            self.assertFalse(any(word in text for word in ("또 들를", "실물이 좋", "추천", "최고")), text)


class MenuTest(unittest.TestCase):
    def test_name_comes_before_specialty_and_category(self):
        self.assertIn("닭갈비", dummy_menus.menu_board("춘천닭갈비", 1))
        self.assertIn("돼지국밥", dummy_menus.menu_board("가나돼지국밥", 1, 10))
        self.assertIn("물냉면", dummy_menus.menu_board("가나옥", 1, 10))
        self.assertEqual(dummy_menus.menu_board("가나", 99), dummy_menus.CATEGORY_MENUS[9])

    def test_award_cuisine_comes_first(self):
        self.assertIn("우동", dummy_menus.menu_board("교다이야", 1, cuisine="우동"))
        self.assertIn("김치찌개", dummy_menus.menu_board("가나", 1, cuisine="한식"))

    def test_reviews_only_use_menus_of_the_store(self):
        stores = [sd.Store(i, 10, 1, 1, name="가나횟집") for i in range(1, 40)]
        data = sd.build_dataset(sd.Scale(100, len(stores), 0), stores, 5, ANCHOR, ID_BASE)
        board = set(dummy_menus.menu_board("가나횟집", 1))
        self.assertTrue(all(set(r.menus) <= board for r in data.reviews))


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


class PhotoTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.stores = fake_stores()
        scale = sd.Scale(members=400, hot_stores=len(cls.stores), event_stores=4)
        cls.data = sd.build_dataset(scale, cls.stores, 7, ANCHOR, ID_BASE)
        cls.photos = sd.build_photos(cls.data, cls.stores, 7)
        cls.by_review = {}
        for p in cls.photos:
            cls.by_review.setdefault(p.review_id, []).append(p)
        cls.reviews = {r.id: r for r in cls.data.reviews}
        cls.category = {s.id: s.category_id for s in cls.stores}

    def test_at_least_95_percent_of_reviews_have_photos(self):
        self.assertGreaterEqual(len(self.by_review) / len(self.data.reviews), 0.95)

    def test_each_review_has_one_to_seven_photos_with_sequential_order(self):
        for review_id, rows in self.by_review.items():
            self.assertTrue(1 <= len(rows) <= 7, review_id)
            self.assertEqual(list(range(1, len(rows) + 1)), [p.sort_order for p in rows])

    def test_photo_keys_are_unique_in_a_review_and_exist_in_manifest(self):
        known = self.manifest_keys()
        for review_id, rows in self.by_review.items():
            keys = [p.image_key for p in rows]
            self.assertEqual(len(keys), len(set(keys)), review_id)
            self.assertTrue(set(keys) <= known, keys)

    def test_photos_show_the_menu_of_the_review(self):
        by_menu = sd.menu_photo_keys()
        for review_id, rows in self.by_review.items():
            review = self.reviews[review_id]
            pool = {k for m in (review.menus or [review.subject]) for k in by_menu.get(m, [])}
            if pool:
                self.assertTrue({p.image_key for p in rows} <= pool, review.menus)

    def test_every_menu_belongs_to_a_photo_group(self):
        boards = [*dummy_menus.CATEGORY_MENUS.values(), *dummy_menus.SPECIALTY_MENUS.values(),
                  *[b for _, b in dummy_menus.NAME_MENUS], *dummy_menus.CUISINE_MENUS.values()]
        self.assertEqual({m for b in boards for m in b} - set(sd.menu_photo_keys()), set())

    @staticmethod
    def manifest_keys():
        import json
        return {i["key"] for i in json.loads(sd.PHOTO_MANIFEST_PATH.read_text(encoding="utf-8"))["images"]}

    def test_photo_belongs_to_review_member_and_store_and_is_taken_before_review(self):
        for p in self.photos:
            review = self.reviews[p.review_id]
            self.assertEqual((review.member_id, review.store_id), (p.member_id, p.store_id))
            self.assertLess(p.taken_at, review.created_at)
            self.assertEqual(review.created_at, p.created_at)

    def test_photos_are_deterministic_and_do_not_change_reviews(self):
        again = sd.build_photos(self.data, self.stores, 7)
        self.assertEqual(self.photos, again)
        self.assertNotEqual(self.photos, sd.build_photos(self.data, self.stores, 8))
        scale = sd.Scale(members=400, hot_stores=len(self.stores), event_stores=4)
        rebuilt = sd.build_dataset(scale, self.stores, 7, ANCHOR, ID_BASE)
        self.assertEqual(self.data.reviews, rebuilt.reviews)  # 사진 생성이 리뷰 난수열을 건드리지 않는다

    def test_manifest_has_every_key_the_seed_can_use(self):
        used = {k for keys in sd.menu_photo_keys().values() for k in keys}
        used |= {k for keys in sd.category_photo_keys().values() for k in keys}
        self.assertTrue(used <= self.manifest_keys())

    def test_every_photo_is_under_the_shared_menu_folder(self):
        for key in self.manifest_keys():
            self.assertRegex(key, r"^dummy/menu/[a-z]+/\d{2}\.jpg$")

    def test_every_category_has_fallback_photos(self):
        by_category = sd.category_photo_keys()
        self.assertEqual(set(sd.CATEGORY_MENUS), set(by_category))
        self.assertIn(sd.PHOTO_FALLBACK_CATEGORY, by_category)

    def test_small_snapshot_uses_only_manifest_keys(self):
        import re
        sql = sd.snapshot_path("small", sd.DEFAULT_SEED).read_text(encoding="utf-8")
        used = set(re.findall(r"'(dummy/[^']+)'", sql))
        self.assertTrue(used)
        self.assertEqual(set(), used - self.manifest_keys())

    def test_to_sql_inserts_photos_after_reviews_with_geo_verified(self):
        self.data.photos = self.photos
        try:
            sql = sd.to_sql(self.data)
        finally:
            self.data.photos = []
        self.assertIn("INSERT INTO review_photo (review_id, member_id, store_id, image_key, sort_order, geo_verified, "
                      "taken_at, created_at) VALUES", sql)
        self.assertLess(sql.index("INSERT INTO review_menu"), sql.index("INSERT INTO review_photo"))
        self.assertLess(sql.index("INSERT INTO review_photo"), sql.index("INSERT INTO member_follow"))
        self.assertNotIn("INSERT INTO review_photo", sd.to_sql(self.data))  # 사진이 없으면 문장도 없다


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


class Bite100Test(unittest.TestCase):
    def test_sql_file_uses_the_same_year_as_the_script(self):
        path = Path(__file__).resolve().parent.parent / sd.BITE100_SQL
        self.assertIn(f"SET @year := {sd.BITE100_YEAR};", path.read_text(encoding="utf-8"))

    def test_reset_clears_seed_awards_before_reviews_are_deleted(self):
        sql = sd.reset_sql()
        self.assertLess(sql.index("DELETE FROM bite100_award"), sql.index("DELETE FROM review WHERE"))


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
            self.assertEqual("py -3 scripts/dummy_data.py verify", sd.run_hint("verify"))
        with mock.patch.object(sd.sys, "platform", "darwin"):
            self.assertEqual("python3 scripts/dummy_data.py verify", sd.run_hint("verify"))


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
        self.assertEqual(["member", "review", "review_menu", "review_photo", "member_follow", "store_award",
                          "reviewer_stat", "reviewer_expertise", "review_weight", "store_score", "ranking", "trend_keyword"], names)

    def test_ranking_tables_are_sorted_by_primary_key_for_stable_snapshots(self):
        self.assertEqual("ranking_type, ranking_date, region_id, category_id, rank_no", sd.SNAPSHOT_ORDER_BY["ranking"])
        self.assertEqual("trend_date, region_id, rank_no", sd.SNAPSHOT_ORDER_BY["trend_keyword"])

    def test_ranking_dates_line_roundtrip(self):
        from datetime import date
        line = sd.format_ranking_dates_line([date(2026, 12, 22), date(2026, 12, 21)])
        self.assertEqual("-- ranking_dates=2026-12-21,2026-12-22", line)
        self.assertEqual([date(2026, 12, 21), date(2026, 12, 22)], sd.parse_ranking_dates_line(line))
        self.assertIsNone(sd.parse_ranking_dates_line("-- hot_stores=1,2"))
        self.assertIsNone(sd.parse_ranking_dates_line("-- ranking_dates=2026-13-40"))

    def test_review_menu_snapshot_skips_auto_increment_id(self):
        columns = {t[0]: t[1] for t in sd.SNAPSHOT_TABLES}["review_menu"]
        self.assertEqual(["review_id", "menu_name"], columns)

    def test_review_photo_snapshot_skips_auto_increment_id_and_uses_relative_ids(self):
        table = {t[0]: t for t in sd.SNAPSHOT_TABLES}["review_photo"]
        self.assertNotIn("id", table[1])
        self.assertEqual({"review_id": "r", "member_id": "m"}, table[2])
        self.assertEqual("review_id, sort_order", sd.SNAPSHOT_ORDER_BY["review_photo"])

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

    def test_snapshot_header_is_v6_so_old_snapshots_do_not_match(self):
        self.assertTrue(sd.SNAPSHOT_HEADER.endswith("v6"))
        with tempfile.TemporaryDirectory() as tmp:
            v4 = Path(tmp) / "v4.sql"  # 사진이 없는 이전 형식은 쓰지 않고 새로 생성한다
            v4.write_text("-- dummy_data snapshot v4 members=425 reviews=7143\nSET NAMES utf8mb4;\n", encoding="utf-8")
            self.assertIsNone(sd.read_snapshot_header(v4))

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
                return [["1070", "15", "3", "2", "NULL"], ["1071", "15", "3", "2", "14"]]

        db = FakeDb()
        self.assertEqual([sd.Store(1070, 15, 3, 2), sd.Store(1071, 15, 3, 2, 14)],
                         sd.load_stores_by_ids(db, [1070, 9]))
        self.assertIn("s.id IN (1070, 9)", db.sql)
        self.assertEqual([], sd.load_stores_by_ids(db, []))


class RankingsTest(unittest.TestCase):
    """build_rankings: 후보 기준, 지역·카테고리 범위, Top 개수, 정렬, 전날 흔들기, 트렌드, 키워드."""

    TODAY = datetime(2026, 12, 21, 12, 0, 0)  # 기준일 12-21, 트렌드 기간은 12-14 00:00 ~ 12-21 00:00 미만

    @staticmethod
    def parse(rows):
        import ast
        return [ast.literal_eval(r.replace("NULL", "None")) for r in rows]

    @staticmethod
    def member(mid, status="ACTIVE"):
        return sd.Member(mid, "nor", f"m{mid}@x", f"n{mid}", status, datetime(2026, 1, 1), None)

    def review(self, rid, mid, sid, day, status="VISIBLE", menus=()):
        return sd.Review(rid, mid, sid, 4.0, "c", status, day, list(menus))

    def stats(self, ids, score=4.0, n=12, reviewers=12):
        return {sid: (score, n, reviewers) for sid in ids}

    def rank(self, data, stores, store_stats, anchor=None):
        return sd.build_rankings(data, stores, store_stats, anchor or self.TODAY)

    def rows_of(self, out, kind, day=None):
        rows = [r for r in self.parse(out["ranking"]) if r[0] == kind]
        return [r for r in rows if day is None or r[1] == day]

    def test_dates_are_yesterday_then_today(self):
        self.assertEqual([datetime(2026, 12, 20).date(), datetime(2026, 12, 21).date()], sd.ranking_dates(self.TODAY))

    def test_only_stores_with_enough_reviews_and_reviewers_are_candidates(self):
        stores = [sd.Store(i, 20, 2, 3) for i in (1, 2, 3, 4)]
        stat = {1: (4.0, 10, 8), 2: (4.9, 9, 9), 3: (4.8, 12, 7), 4: (4.1, 30, 30)}
        today = self.rows_of(self.rank(sd.Dataset([], [], []), stores, stat), "REALTIME", "2026-12-21")
        self.assertEqual({1, 4}, {r[5] for r in today})

    def test_store_appears_in_national_sido_and_sigungu_for_all_and_own_category(self):
        stores = [sd.Store(1, 20, 2, 3)]
        today = self.rows_of(self.rank(sd.Dataset([], [], []), stores, self.stats([1])), "REALTIME", "2026-12-21")
        self.assertEqual({(1, 0), (1, 3), (2, 0), (2, 3), (20, 0), (20, 3)}, {(r[2], r[3]) for r in today})
        self.assertTrue(all(r[4] == 1 for r in today))

    def test_specialty_store_is_also_ranked_in_its_specialty_on_both_days(self):
        # 전날 후보에서 빠지지 않는 가게를 고른다(_previous_candidates 는 가게 id 로 정해진다)
        sid = next(i for i in range(1, 50) if sd._previous_candidates({i: (4.0, 30)}))
        out = self.rank(sd.Dataset([], [], []), [sd.Store(sid, 20, 2, 3, 12)], self.stats([sid], n=30, reviewers=30))
        expected = {(region, category) for region in (1, 2, 20) for category in (0, 3, 12)}
        for day in ("2026-12-20", "2026-12-21"):
            rows = self.rows_of(out, "REALTIME", day)
            self.assertEqual(expected, {(r[2], r[3]) for r in rows})
            self.assertEqual(len(expected), len(rows))

    def test_keeps_only_top_100_per_combination(self):
        stores = [sd.Store(i, 20, 2, 3) for i in range(1, 151)]
        today = self.rows_of(self.rank(sd.Dataset([], [], []), stores, self.stats(range(1, 151))), "REALTIME",
                             "2026-12-21")
        national = [r for r in today if (r[2], r[3]) == (1, 0)]
        self.assertEqual(100, len(national))
        self.assertEqual(list(range(1, 101)), [r[4] for r in national])

    def test_ties_break_by_review_count_then_higher_store_id(self):
        stores = [sd.Store(i, 20, 2, 3) for i in (1, 2, 3, 4)]
        stat = {1: (4.0, 12, 12), 2: (4.0, 20, 20), 3: (4.0, 12, 12), 4: (4.5, 10, 10)}
        today = self.rows_of(self.rank(sd.Dataset([], [], []), stores, stat), "REALTIME", "2026-12-21")
        national = sorted((r for r in today if (r[2], r[3]) == (1, 0)), key=lambda r: r[4])
        self.assertEqual([4, 2, 3, 1], [r[5] for r in national])

    def test_previous_day_is_a_deterministic_shake_of_today(self):
        stores = [sd.Store(i, 20, 2, 3) for i in range(1, 61)]
        stat = {i: (round(3.0 + i / 40, 3), 10 + i % 7, 10 + i % 7) for i in range(1, 61)}
        first = self.rank(sd.Dataset([], [], []), stores, stat)
        self.assertEqual(first, self.rank(sd.Dataset([], [], []), stores, stat))
        top = lambda day: {r[5]: r[4] for r in self.rows_of(first, "REALTIME", day) if (r[2], r[3]) == (1, 0)}
        today, yesterday = top("2026-12-21"), top("2026-12-20")
        self.assertTrue(yesterday)
        self.assertTrue(set(today) - set(yesterday), "전날 후보에서 빠져 오늘 신규로 보이는 가게가 있어야 한다")
        moved = [sid for sid in set(today) & set(yesterday) if today[sid] != yesterday[sid]]
        self.assertTrue(moved, "순위가 달라진 가게가 있어야 한다")
        for sid in yesterday:
            self.assertIn(sid, today)
        for row in self.rows_of(first, "REALTIME", "2026-12-20"):
            self.assertGreaterEqual(row[7], sd.MIN_REVIEW_COUNT)
            self.assertTrue(1.0 <= row[6] <= 5.0)

    def test_trend_counts_recent_visible_active_reviews_only(self):
        stores = [sd.Store(1, 20, 2, 3), sd.Store(2, 20, 2, 4)]
        members = [self.member(1), self.member(2, "WITHDRAWN")]
        day = datetime(2026, 12, 18, 10)
        reviews = [
            self.review(1, 1, 1, day), self.review(2, 1, 1, day), self.review(3, 1, 2, day),
            self.review(4, 1, 1, day, status="HIDDEN"),            # 숨김
            self.review(5, 2, 1, day),                             # 탈퇴 회원
            self.review(6, 1, 2, datetime(2026, 12, 21, 9)),       # 기준일 0시 이후라 제외
            self.review(7, 1, 2, datetime(2026, 12, 13, 23)),      # 기간 시작 전이라 제외
        ]
        out = self.rank(sd.Dataset(members, reviews, []), stores, self.stats([1, 2]))
        trend = self.rows_of(out, "TREND", "2026-12-21")
        national = sorted((r for r in trend if r[2] == 1), key=lambda r: r[4])
        self.assertEqual([(1, 2), (2, 1)], [(r[5], r[7]) for r in national])
        self.assertTrue(all(r[3] == 0 for r in trend))
        self.assertEqual({1, 2, 20}, {r[2] for r in trend})

    def test_trend_keeps_top_10_per_region(self):
        stores = [sd.Store(i, 20, 2, 3) for i in range(1, 16)]
        members = [self.member(1)]
        reviews = [self.review(i, 1, i, datetime(2026, 12, 18, 10)) for i in range(1, 16)]
        out = self.rank(sd.Dataset(members, reviews, []), stores, self.stats(range(1, 16)))
        national = [r for r in self.rows_of(out, "TREND") if r[2] == 1]
        self.assertEqual(10, len(national))
        self.assertEqual(list(range(15, 5, -1)), [r[5] for r in sorted(national, key=lambda r: r[4])])

    def test_keywords_need_three_reviews_and_merge_spacing_and_case(self):
        stores = [sd.Store(1, 20, 2, 3)]
        members = [self.member(1)]
        day = datetime(2026, 12, 18, 10)
        reviews = [
            self.review(1, 1, 1, day, menus=["돈코츠라멘"]),
            self.review(2, 1, 1, day, menus=["돈 코츠 라멘"]),
            self.review(3, 1, 1, day, menus=["돈코츠라멘", "돈코츠 라멘"]),  # 한 리뷰는 같은 키워드를 한 번만 센다
            self.review(4, 1, 1, day, menus=["Ramen", "ramen"]),
            self.review(5, 1, 1, day, menus=["우동"]),
            self.review(6, 1, 1, day, menus=["우동"]),
        ]
        out = self.rank(sd.Dataset(members, reviews, []), stores, self.stats([1]))
        keywords = self.parse(out["trend_keyword"])
        national = sorted((k for k in keywords if k[1] == 1), key=lambda k: k[2])
        self.assertEqual([("돈코츠라멘", 3)], [(k[4], k[6]) for k in national])  # 가장 많이 쓰인 표기
        self.assertTrue(all(k[0] == "2026-12-21" and k[3] == "MENU" and k[5] is None for k in keywords))
        self.assertEqual({1, 2, 20}, {k[1] for k in keywords})

    def test_to_sql_clears_same_dates_before_inserting_rankings(self):
        stores = [sd.Store(1, 20, 2, 3)]
        data = sd.Dataset([self.member(1)], [], [])
        scores = self.rank(data, stores, self.stats([1]))
        sql = sd.to_sql(data, scores, sd.ranking_dates(self.TODAY))
        self.assertIn("DELETE FROM ranking WHERE ranking_date IN ('2026-12-20', '2026-12-21');", sql)
        self.assertIn("DELETE FROM trend_keyword WHERE trend_date IN ('2026-12-20', '2026-12-21');", sql)
        self.assertLess(sql.index("DELETE FROM ranking"), sql.index("INSERT INTO ranking "))
        self.assertTrue(sql.rstrip().endswith("COMMIT;"))
        self.assertNotIn("DELETE FROM ranking", sd.to_sql(data))

    def test_reset_removes_seed_store_rankings_and_keywords_before_scores(self):
        sql = sd.reset_sql()
        self.assertIn("DELETE FROM ranking WHERE store_id IN", sql)
        self.assertLess(sql.index("DELETE FROM trend_keyword"), sql.index("DELETE FROM ranking WHERE"))
        self.assertLess(sql.index("DELETE FROM ranking WHERE"), sql.index("DELETE FROM review WHERE"))
        for line in sql.splitlines():
            if line.startswith("DELETE FROM ranking") or line.startswith("DELETE FROM trend_keyword"):
                self.assertIn("seed%@dummy.bite.test", line)


if __name__ == "__main__":
    unittest.main()
