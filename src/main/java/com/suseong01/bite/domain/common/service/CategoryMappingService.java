package com.suseong01.bite.domain.common.service;

import java.util.Map;

import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * 공공데이터 업태구분명을 기본 카테고리 9종 중 하나로 바꾼다. FUNC-COMMON-001
 * 매핑 표에 없거나 비어 있는 업태는 "기타"로 지정하고, 없는 업태명은 로그로 남긴다.
 * (매핑 표 보완용. {@code scripts/preprocess_stores.py} 는 일회성 초기 적재용이고 이 표가 기준이다)
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CategoryMappingService {

	static final String FALLBACK_CATEGORY = "기타";

	/** 업태구분명 → 기본 카테고리 이름 */
	private static final Map<String, String> UPTAE_TO_BASE_CATEGORY = Map.ofEntries(
		// 한식
		Map.entry("한식", "한식"),
		Map.entry("식육(숯불구이)", "한식"),
		Map.entry("탕류(보신용)", "한식"),
		Map.entry("냉면집", "한식"),
		Map.entry("복어취급", "한식"),
		Map.entry("횟집", "한식"),
		// 중식
		Map.entry("중국식", "중식"),
		// 일식
		Map.entry("일식", "일식"),
		// 양식
		Map.entry("경양식", "양식"),
		Map.entry("패밀리레스트랑", "양식"),
		Map.entry("패밀리레스토랑", "양식"),
		// 분식
		Map.entry("분식", "분식"),
		Map.entry("김밥(도시락)", "분식"),
		// 카페
		Map.entry("까페", "카페"),
		Map.entry("전통찻집", "카페"),
		Map.entry("커피숍", "카페"),
		Map.entry("다방", "카페"),
		Map.entry("떡카페", "카페"),
		Map.entry("아이스크림", "카페"),
		Map.entry("과자점", "카페"),
		Map.entry("제과점영업", "카페"),
		// 패스트푸드
		Map.entry("패스트푸드", "패스트푸드"),
		Map.entry("통닭(치킨)", "패스트푸드"),
		// 주점
		Map.entry("호프/통닭", "주점"),
		Map.entry("정종/대포집/소주방", "주점"),
		Map.entry("감성주점", "주점"),
		Map.entry("라이브카페", "주점"),
		// 공공데이터의 "기타" 업태는 의도한 기타이므로 매핑 표 보완 로그를 남기지 않는다
		Map.entry("기타", FALLBACK_CATEGORY));

	private final CategoryService categoryService;

	/**
	 * 업태구분명에 해당하는 기본 카테고리 ID를 돌려준다. 항상 기본 카테고리 중 하나다.
	 *
	 * @param uptaeName 업태구분명(앞뒤 공백은 지운다). {@code null}·빈 값이면 "기타"
	 */
	public int findBaseCategoryId(String uptaeName) {
		String uptae = uptaeName == null ? "" : uptaeName.trim();

		String baseName = UPTAE_TO_BASE_CATEGORY.get(uptae);
		if (baseName == null) {
			baseName = FALLBACK_CATEGORY;
			if (!uptae.isEmpty()) {
				log.warn("매핑 표에 없는 업태구분명: {}", uptae);
			}
		}

		Integer categoryId = categoryService.findBaseCategoryIdsByName().get(baseName);
		if (categoryId == null) {
			throw new IllegalStateException("기본 카테고리 시드가 없습니다: " + baseName);
		}
		return categoryId;
	}
}
