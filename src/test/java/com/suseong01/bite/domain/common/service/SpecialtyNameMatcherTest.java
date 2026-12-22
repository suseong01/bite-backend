package com.suseong01.bite.domain.common.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * 상호명 분류 규칙. FUNC-COMMON-002
 */
class SpecialtyNameMatcherTest {

	private static final Set<String> ALL =
		Set.of("냉면", "국밥", "라멘", "오마카세", "돈카츠", "스페셜티 커피", "수제버거");

	private final SpecialtyNameMatcher matcher = new SpecialtyNameMatcher(SpecialtyDictionary.DEFAULT);

	@ParameterizedTest(name = "{0} → {1}")
	@CsvSource(textBlock = """
		평양냉면, 냉면
		함흥냉면 본점, 냉면
		돼지국밥, 국밥
		국밥집, 국밥
		홍대라멘집, 라멘
		라멘토리, 라멘
		오사카라멘, 라멘
		ＲＡＭＥＮ 공방, 라멘
		らーめん 이치, 라멘
		멘야 하나비, 라멘
		스시 오마카세, 오마카세
		Omakase Kim, 오마카세
		왕돈까스, 돈카츠
		(주)돈카츠, 돈카츠
		카츠·톤카츠, 돈카츠
		치킨돈까스, 돈카츠
		스페셜티커피 랩, 스페셜티 커피
		The Specialty Coffee, 스페셜티 커피
		수제버거하우스, 수제버거
		엄마손 수제 버거, 수제버거
		라멘과 돈카츠, 돈카츠
		""")
	void matches(String storeName, String specialty) {
		assertThat(matcher.match(null, storeName, ALL)).containsExactly(specialty);
	}

	@ParameterizedTest(name = "{0} → 지정 안 함")
	@ValueSource(strings = {
		"젤라멘토", "홍대젤라멘토", "카라멘마키아또", "교토규카츠", "치킨카츠 연구소", "치킨까스", "카츠",
		"스시 이치", "우래옥면옥", "버거앤프라이", "커피 로스터리", "매운라면", "산멘야", "수제 맥주와 버거",
		"국밥 냉면", "", "   "
	})
	void holds(String storeName) {
		assertThat(matcher.match(null, storeName, ALL)).matches(found -> found.size() != 1);
	}

	@Test
	@DisplayName("길이까지 같은 서로 다른 후보는 둘 다 돌려줘 보류로 구분한다")
	void reportsTie() {
		assertThat(matcher.match(null, "국밥 냉면", ALL)).containsExactlyInAnyOrder("국밥", "냉면");
		assertThat(matcher.match(null, "바이트 식당", ALL)).isEmpty();
	}

	@Test
	@DisplayName("허용되지 않는 후보는 길이를 비교하기 전에 버린다")
	void dropsDisallowedBeforeComparing() {
		assertThat(matcher.match(null, "라멘과 돈카츠", Set.of("라멘"))).containsExactly("라멘");
		assertThat(matcher.match(null, "국밥 냉면", Set.of("냉면"))).containsExactly("냉면");
		assertThat(matcher.match(null, "평양냉면", Set.of("라멘"))).isEmpty();
	}

	@Test
	@DisplayName("개별 검증 매장, 검증 브랜드, 메뉴 표현 순으로 고른다")
	void tierOrder() {
		SpecialtyNameMatcher custom = new SpecialtyNameMatcher(new SpecialtyDictionary(
			Map.of("KEY-1", "오마카세"),
			List.of(new SpecialtyDictionary.Keyword("하나", "국밥", false)),
			SpecialtyDictionary.DEFAULT.menus(),
			List.of(),
			List.of()));

		assertThat(custom.match("KEY-1", "하나 돈카츠", ALL)).containsExactly("오마카세");
		assertThat(custom.match("KEY-2", "하나 돈카츠", ALL)).containsExactly("국밥");
		assertThat(custom.match("KEY-1", "하나 돈카츠", Set.of("돈카츠"))).containsExactly("돈카츠");
		assertThat(custom.match(null, "두리 돈카츠", ALL)).containsExactly("돈카츠");
	}
}
