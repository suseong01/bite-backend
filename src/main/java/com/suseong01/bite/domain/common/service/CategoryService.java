package com.suseong01.bite.domain.common.service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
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
	 * 기본 카테고리와 그 아래 특화 카테고리를 트리로 돌려준다. 특화가 없으면 children 은 []
	 */
	@Cacheable("categoryTree")
	public CommonCategoryListResponse getCategoryTree() {
		// selectAll 이 sort_order, id 순으로 돌려주므로 순서를 그대로 유지한다
		List<CommonCategoryRow> rows = categoryMapper.selectAll();

		Map<Integer, List<CommonCategoryChild>> childrenByParent = new HashMap<>();
		for (CommonCategoryRow row : rows) {
			if (KIND_SPECIALTY.equals(row.getKind()) && row.getParentId() != null) {
				childrenByParent.computeIfAbsent(row.getParentId(), k -> new ArrayList<>())
					.add(CommonCategoryChild.builder().categoryId(row.getId()).name(row.getName()).build());
			}
		}

		List<CommonCategoryNode> items = rows.stream()
			.filter(row -> KIND_BASE.equals(row.getKind()))
			.map(row -> CommonCategoryNode.builder()
				.categoryId(row.getId())
				.name(row.getName())
				.children(List.copyOf(childrenByParent.getOrDefault(row.getId(), List.of())))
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

	/**
	 * 특화 카테고리가 주어진 기본 카테고리에 속하는지 확인한다. 리뷰 작성의 특화 카테고리 검증이 쓴다. FUNC-REVIEW-001
	 * 없는 ID, 기본 카테고리 ID, 다른 기본 카테고리 아래의 특화 카테고리는 모두 false 다.
	 */
	public boolean isSpecialtyOf(Integer specialtyCategoryId, Integer baseCategoryId) {
		if (specialtyCategoryId == null || baseCategoryId == null) {
			return false;
		}
		return getCategoryTree().items().stream()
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
		return getCategoryTree().items().stream().anyMatch(node -> categoryId.equals(node.categoryId()));
	}

	/**
	 * 특화 카테고리 ID 인지 확인한다. 가게 목록 필터의 specialtyId 검증이 쓴다. FUNC-STORE-004
	 * null, 없는 ID, 기본 카테고리 ID 는 false 다.
	 */
	public boolean isSpecialtyCategory(Integer categoryId) {
		if (categoryId == null) {
			return false;
		}
		return getCategoryTree().items().stream()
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
