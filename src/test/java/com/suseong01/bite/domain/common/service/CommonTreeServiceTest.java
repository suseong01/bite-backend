package com.suseong01.bite.domain.common.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.suseong01.bite.domain.common.CommonTestFixtures;
import com.suseong01.bite.domain.common.dto.CommonCategoryChild;
import com.suseong01.bite.domain.common.dto.CommonCategoryListResponse;
import com.suseong01.bite.domain.common.dto.CommonCategoryNode;
import com.suseong01.bite.domain.common.dto.CommonRegionListResponse;
import com.suseong01.bite.domain.common.dto.CommonRegionNode;
import com.suseong01.bite.domain.common.dto.CommonCategoryRow;

/**
 * API-COMMON-001, API-COMMON-002 트리 조립(정렬·children)
 */
class CommonTreeServiceTest {

	@Test
	@DisplayName("카테고리 트리: 기본 카테고리 9종이 sort_order 순이고 특화가 없으면 children은 []")
	void categoryTreeWithoutSpecialty() {
		CategoryService service = new CategoryService(CommonTestFixtures::baseCategories);

		CommonCategoryListResponse response = service.getCategoryTree();

		assertThat(response.items()).hasSize(9);
		assertThat(response.items()).extracting(CommonCategoryNode::name)
			.containsExactly("한식", "중식", "일식", "양식", "분식", "카페", "패스트푸드", "주점", "기타");
		assertThat(response.items()).allSatisfy(node -> assertThat(node.children()).isEmpty());
	}

	@Test
	@DisplayName("카테고리 트리: 특화 카테고리는 대표 기본과 추가 허용 기본 아래에 붙는다")
	void categoryTreeWithSpecialty() {
		List<CommonCategoryRow> rows = new ArrayList<>(CommonTestFixtures.baseCategories());
		rows.add(CommonTestFixtures.category(11, "국밥", "SPECIALTY", 1, 1));
		rows.add(CommonTestFixtures.category(12, "냉면", "SPECIALTY", 1, 2));
		rows.add(CommonTestFixtures.category(21, "라멘", "SPECIALTY", 3, 1));
		CategoryService service = new CategoryService(() -> rows);

		CommonCategoryListResponse response = service.getCategoryTree();

		assertThat(response.items()).hasSize(9);
		assertThat(childNames(response, "한식")).containsExactly("국밥", "냉면", "라멘");
		assertThat(childNames(response, "일식")).containsExactly("라멘");
		assertThat(childNames(response, "분식")).containsExactly("국밥", "냉면", "라멘");
		assertThat(childNames(response, "기타")).containsExactly("국밥", "냉면", "라멘");
		assertThat(childNames(response, "중식")).isEmpty();
		assertThat(childNames(response, "주점")).isEmpty();
	}

	@Test
	@DisplayName("허용표: 특화 7종 × 기본 9종의 조합이 판정과 트리에서 같다")
	void specialtyAllowTable() {
		List<CommonCategoryRow> rows = new ArrayList<>(CommonTestFixtures.baseCategories());
		rows.add(CommonTestFixtures.category(11, "냉면", "SPECIALTY", 1, 1));
		rows.add(CommonTestFixtures.category(12, "국밥", "SPECIALTY", 1, 2));
		rows.add(CommonTestFixtures.category(13, "라멘", "SPECIALTY", 3, 3));
		rows.add(CommonTestFixtures.category(14, "오마카세", "SPECIALTY", 3, 4));
		rows.add(CommonTestFixtures.category(15, "돈카츠", "SPECIALTY", 3, 5));
		rows.add(CommonTestFixtures.category(16, "스페셜티 커피", "SPECIALTY", 6, 6));
		rows.add(CommonTestFixtures.category(17, "수제버거", "SPECIALTY", 7, 7));
		CategoryService service = new CategoryService(() -> rows);
		Map<Integer, Set<String>> expected = Map.of(
			11, Set.of("한식", "분식", "기타"),
			12, Set.of("한식", "분식", "기타"),
			13, Set.of("일식", "한식", "분식", "기타"),
			14, Set.of("일식", "한식", "양식", "기타"),
			15, Set.of("일식", "양식", "한식", "분식", "기타"),
			16, Set.of("카페", "기타"),
			17, Set.of("패스트푸드", "양식", "기타"));

		CommonCategoryListResponse response = service.getCategoryTree();

		expected.forEach((specialtyId, baseNames) -> response.items().forEach(base -> {
			boolean allowed = baseNames.contains(base.name());
			assertThat(service.isSpecialtyOf(specialtyId, base.categoryId()))
				.as("%s - %s", base.name(), specialtyId)
				.isEqualTo(allowed);
			assertThat(base.children().stream().filter(child -> child.categoryId() == specialtyId))
				.hasSize(allowed ? 1 : 0);
		}));
	}

	private static List<String> childNames(CommonCategoryListResponse response, String baseName) {
		return response.items().stream()
			.filter(node -> node.name().equals(baseName))
			.flatMap(node -> node.children().stream())
			.map(CommonCategoryChild::name)
			.toList();
	}

	@Test
	@DisplayName("기본·특화 카테고리 판별: 기본은 기본만, 특화는 특화만 true 이고 없는 ID·null 은 false")
	void baseAndSpecialtyCategoryChecks() {
		List<CommonCategoryRow> rows = new ArrayList<>(CommonTestFixtures.baseCategories());
		rows.add(CommonTestFixtures.category(21, "라멘", "SPECIALTY", 3, 1));
		CategoryService service = new CategoryService(() -> rows);

		assertThat(service.isBaseCategory(3)).isTrue();
		assertThat(service.isBaseCategory(21)).isFalse();
		assertThat(service.isBaseCategory(999)).isFalse();
		assertThat(service.isBaseCategory(null)).isFalse();
		assertThat(service.isSpecialtyCategory(21)).isTrue();
		assertThat(service.isSpecialtyCategory(3)).isFalse();
		assertThat(service.isSpecialtyCategory(999)).isFalse();
		assertThat(service.isSpecialtyCategory(null)).isFalse();
	}

	@Test
	@DisplayName("지역 존재 확인: 전국·시도·시군구는 true, 없는 ID·null 은 false")
	void existsRegionChecks() {
		RegionService service = new RegionService(CommonTestFixtures::regions);

		assertThat(service.existsRegion(1)).isTrue();
		assertThat(service.existsRegion(10)).isTrue();
		assertThat(service.existsRegion(100)).isTrue();
		assertThat(service.existsRegion(999)).isFalse();
		assertThat(service.existsRegion(null)).isFalse();
	}

	@Test
	@DisplayName("시도·시군구만 하위 지역이고 전국·없는 ID·null 은 아니다. FUNC-MYP-006")
	void subRegionChecks() {
		RegionService service = new RegionService(CommonTestFixtures::regions);

		assertThat(service.isSubRegion(10)).isTrue();
		assertThat(service.isSubRegion(100)).isTrue();
		assertThat(service.isSubRegion(1)).isFalse();
		assertThat(service.isSubRegion(999)).isFalse();
		assertThat(service.isSubRegion(null)).isFalse();
	}

	@Test
	@DisplayName("지역 트리: 전국 1개 아래 시도, 그 아래 시군구가 이름 가나다순이다")
	void regionTreeSortedByName() {
		RegionService service = new RegionService(CommonTestFixtures::regions);

		CommonRegionListResponse response = service.getRegionTree();

		assertThat(response.items()).hasSize(1);
		CommonRegionNode country = response.items().get(0);
		assertThat(country.regionId()).isEqualTo(1);
		assertThat(country.level()).isEqualTo("COUNTRY");
		assertThat(country.children()).extracting(CommonRegionNode::name)
			.containsExactly("경기도", "광주광역시", "부산광역시", "서울특별시", "세종특별자치시", "인천광역시", "전라남도");

		CommonRegionNode seoul = country.children().get(3);
		assertThat(seoul.level()).isEqualTo("SIDO");
		assertThat(seoul.children()).extracting(CommonRegionNode::name).containsExactly("강남구", "마포구");
		assertThat(seoul.children()).allSatisfy(gu -> {
			assertThat(gu.level()).isEqualTo("SIGUNGU");
			assertThat(gu.children()).isEmpty();
		});
	}
}
