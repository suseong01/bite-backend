package com.suseong01.bite.domain.common;

import java.util.List;

import com.suseong01.bite.domain.common.dto.CommonCategoryRow;
import com.suseong01.bite.domain.common.dto.CommonRegionRow;

/**
 * common 도메인 테스트에서 쓰는 마스터 데이터 행(시드의 일부). DB 없이 서비스를 검증할 때 쓴다.
 */
public final class CommonTestFixtures {

	private CommonTestFixtures() {
	}

	public static CommonCategoryRow category(int id, String name, String kind, Integer parentId, int sortOrder) {
		return CommonCategoryRow.builder()
			.id(id)
			.name(name)
			.kind(kind)
			.parentId(parentId)
			.sortOrder(sortOrder)
			.build();
	}

	public static CommonRegionRow region(int id, String name, String level, Integer parentId) {
		return CommonRegionRow.builder()
			.id(id)
			.name(name)
			.level(level)
			.parentId(parentId)
			.sortOrder(0)
			.build();
	}

	/** 기본 카테고리 9종 (id 1~9) */
	public static List<CommonCategoryRow> baseCategories() {
		return List.of(
			category(1, "한식", "BASE", null, 1),
			category(2, "중식", "BASE", null, 2),
			category(3, "일식", "BASE", null, 3),
			category(4, "양식", "BASE", null, 4),
			category(5, "분식", "BASE", null, 5),
			category(6, "카페", "BASE", null, 6),
			category(7, "패스트푸드", "BASE", null, 7),
			category(8, "주점", "BASE", null, 8),
			category(9, "기타", "BASE", null, 9));
	}

	/** 전국 > 시도 > 시군구 일부. 이름 정렬을 검증하려고 일부러 가나다 순서를 섞어 둔다 */
	public static List<CommonRegionRow> regions() {
		return List.of(
			region(1, "전국", "COUNTRY", null),
			region(10, "서울특별시", "SIDO", 1),
			region(11, "부산광역시", "SIDO", 1),
			region(12, "경기도", "SIDO", 1),
			region(13, "세종특별자치시", "SIDO", 1),
			region(14, "광주광역시", "SIDO", 1),
			region(15, "전라남도", "SIDO", 1),
			region(16, "인천광역시", "SIDO", 1),
			region(100, "마포구", "SIGUNGU", 10),
			region(101, "강남구", "SIGUNGU", 10),
			region(110, "해운대구", "SIGUNGU", 11),
			region(120, "수원시", "SIGUNGU", 12),
			region(121, "여주시", "SIGUNGU", 12),
			region(130, "세종특별자치시", "SIGUNGU", 13),
			region(140, "광산구", "SIGUNGU", 14),
			region(141, "남구", "SIGUNGU", 14),
			region(150, "여수시", "SIGUNGU", 15),
			region(160, "서해구", "SIGUNGU", 16),
			region(161, "제물포구", "SIGUNGU", 16));
	}
}
