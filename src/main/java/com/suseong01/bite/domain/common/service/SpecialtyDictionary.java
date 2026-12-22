package com.suseong01.bite.domain.common.service;

import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * 상호명으로 특화 카테고리를 정할 때 쓰는 사전. FUNC-COMMON-002 분류 규칙
 * 특화 카테고리는 ID 대신 이름으로 적는다. 키워드는 NFKC·소문자 형태로 적는다.
 *
 * @param verifiedStores 근거를 확인한 개별 매장: 관리번호(source_key) → 특화 이름
 * @param brands         근거를 확인한 브랜드 표현
 * @param menus          구체적인 메뉴 표현
 * @param exclusions     키워드를 찾기 전에 가리는 표현
 * @param prefixExclusions 토큰 맨 앞에 있을 때만 가리는 표현
 */
record SpecialtyDictionary(Map<String, String> verifiedStores, List<Keyword> brands, List<Keyword> menus,
	List<String> exclusions, List<String> prefixExclusions) {

	/**
	 * @param text       키워드. 공백이 있으면 이어진 토큰에서 찾는다
	 * @param specialty  특화 카테고리 이름
	 * @param prefixOnly 토큰 맨 앞에서만 인정한다
	 */
	record Keyword(String text, String specialty, boolean prefixOnly) {
	}

	/** 검증 매장·브랜드는 근거를 확인한 항목만 추가한다 (지금은 비어 있다) */
	static final SpecialtyDictionary DEFAULT = new SpecialtyDictionary(
		Map.of(),
		List.of(),
		Stream.of(
				keywords("냉면", "냉면"),
				keywords("국밥", "국밥"),
				keywords("라멘", "라멘", "라아멘", "ramen", "らーめん"),
				Stream.of(new Keyword("멘야", "라멘", true)),
				keywords("오마카세", "오마카세", "omakase"),
				keywords("돈카츠", "돈카츠", "돈까스", "돈가스", "돈까쓰", "돈가츠", "톤카츠", "tonkatsu"),
				keywords("스페셜티 커피", "스페셜티", "specialty coffee"),
				keywords("수제버거", "수제버거", "수제 버거", "수제햄버거"))
			.flatMap(stream -> stream)
			.toList(),
		List.of("젤라멘", "규카츠", "치킨카츠", "치킨까스"),
		// "오사카라멘"처럼 다른 낱말에 이어진 경우는 라멘이므로 맨 앞에서만 가린다
		List.of("카라멘"));

	private static Stream<Keyword> keywords(String specialty, String... texts) {
		return Stream.of(texts).map(text -> new Keyword(text, specialty, false));
	}
}
