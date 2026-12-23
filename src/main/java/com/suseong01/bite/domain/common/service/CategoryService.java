package com.suseong01.bite.domain.common.service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

import com.suseong01.bite.domain.common.dto.CommonCategoryChild;
import com.suseong01.bite.domain.common.dto.CommonCategoryListResponse;
import com.suseong01.bite.domain.common.dto.CommonCategoryNode;
import com.suseong01.bite.domain.common.dto.CommonCategoryRow;
import com.suseong01.bite.domain.common.mapper.CategoryMapper;

import lombok.RequiredArgsConstructor;

/**
 * 카테고리 마스터 조회(서버 메모리 캐시). FUNC-COMMON-001, API-COMMON-001
 */
@Service
@RequiredArgsConstructor
public class CategoryService {

	private static final String KIND_BASE = "BASE";
	private static final String KIND_SPECIALTY = "SPECIALTY";

	private final CategoryMapper categoryMapper;

	/**
	 * {@code @Cacheable} 은 프록시를 거쳐야 적용되므로 판정 메서드는 self 로 트리를 읽는다.
	 * 스프링 없이 만든 객체는 자기 자신을 쓴다.
	 */
	private CategoryService self = this;

	@Autowired
	void setSelf(@Lazy CategoryService self) {
		this.self = self;
	}

	/**
	 * 기본 카테고리와 그 기본에서 허용되는 특화 카테고리를 트리로 돌려준다. 특화가 없으면 children 은 []
	 * 대표 기본(parent_id)과 추가 허용 기본에 모두 붙으므로 같은 특화가 여러 기본에 나올 수 있다. FUNC-COMMON-002
	 */
	@Cacheable("categoryTree")
	public CommonCategoryListResponse getCategoryTree() {
		// selectAll 이 sort_order, id 순으로 돌려주므로 순서를 그대로 유지한다
		List<CommonCategoryRow> rows = categoryMapper.selectAll();

		List<CommonCategoryRow> specialties = rows.stream()
			.filter(row -> KIND_SPECIALTY.equals(row.getKind()) && row.getParentId() != null)
			.toList();

		List<CommonCategoryNode> items = rows.stream()
			.filter(row -> KIND_BASE.equals(row.getKind()))
			.map(base -> CommonCategoryNode.builder()
				.categoryId(base.getId())
				.name(base.getName())
				.children(specialties.stream()
					.filter(specialty -> isAllowed(specialty, base))
					.map(specialty -> CommonCategoryChild.builder()
						.categoryId(specialty.getId())
						.name(specialty.getName())
						.build())
					.toList())
				.build())
			.toList();
		return CommonCategoryListResponse.builder().items(items).build();
	}

	/**
	 * 기본 카테고리 이름 → ID. 업태 매핑(FUNC-COMMON-001)이 쓴다
	 */
	@Cacheable("baseCategories")
	public Map<String, Integer> findBaseCategoryIdsByName() {
		Map<String, Integer> idsByName = new HashMap<>();
		for (CommonCategoryRow row : categoryMapper.selectAll()) {
			if (KIND_BASE.equals(row.getKind())) {
				idsByName.put(row.getName(), row.getId());
			}
		}
		return Map.copyOf(idsByName);
	}

	private static boolean isAllowed(CommonCategoryRow specialty, CommonCategoryRow base) {
		return base.getId().equals(specialty.getParentId())
			|| CategorySpecialtyPolicy.allowsExtra(specialty.getName(), base.getName());
	}

	/**
	 * 특화 카테고리가 주어진 기본 카테고리에서 허용되는지 확인한다. 리뷰 작성의 특화 카테고리 검증이 쓴다. FUNC-REVIEW-001
	 * 없는 ID, 기본 카테고리 ID, 허용표에 없는 조합은 모두 false 다.
	 */
	public boolean isSpecialtyOf(Integer specialtyCategoryId, Integer baseCategoryId) {
		if (specialtyCategoryId == null || baseCategoryId == null) {
			return false;
		}
		return self.getCategoryTree().items().stream()
			.filter(node -> baseCategoryId.equals(node.categoryId()))
			.flatMap(node -> node.children().stream())
			.anyMatch(child -> specialtyCategoryId.equals(child.categoryId()));
	}

	/**
	 * 기본 카테고리 ID 인지 확인한다. 가게 목록 필터의 categoryId 검증이 쓴다. FUNC-STORE-004
	 * null, 없는 ID, 특화 카테고리 ID 는 false 다.
	 */
	public boolean isBaseCategory(Integer categoryId) {
		if (categoryId == null) {
			return false;
		}
		return self.getCategoryTree().items().stream().anyMatch(node -> categoryId.equals(node.categoryId()));
	}

	/**
	 * 특화 카테고리 ID 인지 확인한다. 가게 목록 필터의 specialtyId 검증이 쓴다. FUNC-STORE-004
	 * null, 없는 ID, 기본 카테고리 ID 는 false 다.
	 */
	public boolean isSpecialtyCategory(Integer categoryId) {
		if (categoryId == null) {
			return false;
		}
		return self.getCategoryTree().items().stream()
			.flatMap(node -> node.children().stream())
			.anyMatch(child -> categoryId.equals(child.categoryId()));
	}

	/**
	 * 카테고리 캐시를 비운다. 다음 조회 때 DB에서 다시 읽는다 (가게 동기화 시작 시 호출)
	 */
	@CacheEvict(cacheNames = {"categoryTree", "baseCategories"}, allEntries = true)
	public void evictCache() {
		// 캐시 비우기는 @CacheEvict 가 처리한다
	}
}
