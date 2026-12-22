package com.suseong01.bite.domain.common.service;

import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import com.suseong01.bite.domain.common.dto.CommonCategoryChild;

import lombok.RequiredArgsConstructor;

/**
 * 상호명으로 가게의 특화 카테고리를 정한다(1차 지정). FUNC-COMMON-002
 * 후보는 가게의 기본 카테고리에서 허용되는 특화뿐이며, ID 는 캐시된 카테고리 트리에서 찾는다.
 */
@Service
@RequiredArgsConstructor
public class SpecialtyClassificationService {

	private static final SpecialtyNameMatcher MATCHER = new SpecialtyNameMatcher(SpecialtyDictionary.DEFAULT);

	private final CategoryService categoryService;

	/**
	 * @return 특화 카테고리 ID. 근거가 없거나, 후보가 갈리거나, 특화 시드가 없으면 빈 값
	 */
	public Optional<Integer> classify(String sourceKey, String storeName, Integer baseCategoryId) {
		if (baseCategoryId == null) {
			return Optional.empty();
		}
		Map<String, Integer> allowedIdsByName = categoryService.getCategoryTree().items().stream()
			.filter(node -> baseCategoryId.equals(node.categoryId()))
			.flatMap(node -> node.children().stream())
			.collect(Collectors.toMap(CommonCategoryChild::name, CommonCategoryChild::categoryId));
		if (allowedIdsByName.isEmpty()) {
			return Optional.empty();
		}
		return MATCHER.match(sourceKey, storeName, allowedIdsByName.keySet()).map(allowedIdsByName::get);
	}
}
