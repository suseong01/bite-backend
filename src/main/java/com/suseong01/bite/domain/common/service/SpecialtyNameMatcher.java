package com.suseong01.bite.domain.common.service;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 상호명에서 특화 카테고리 이름 하나를 고른다. 확실하지 않으면 고르지 않는다. FUNC-COMMON-002 분류 규칙
 * 우선순위는 개별 검증 매장, 검증 브랜드, 메뉴 표현 순이고 같은 단계에서는 긴 키워드가 이긴다.
 * 길이까지 같은 서로 다른 특화가 남으면 보류한다. 현재 기본 카테고리에서 허용되지 않는 후보는 비교 전에 버린다.
 */
final class SpecialtyNameMatcher {

	/** 글자·숫자가 아닌 것(공백·괄호·구두점)에서 토큰을 나눈다. 토큰을 다시 합치지 않는다 */
	private static final Pattern DELIMITER = Pattern.compile("[^\\p{L}\\p{M}\\p{N}]+");

	/** 키워드가 토큰 중간에 있을 때 뒤에 붙어도 되는 가게 접미어 */
	private static final Set<String> STORE_SUFFIXES = Set.of("집", "점", "관", "야", "전문점", "본점");

	/** 가린 자리. 길이를 유지해 앞뒤 경계가 바뀌지 않게 한다 */
	private static final String MASK = "_";

	private final SpecialtyDictionary dictionary;

	SpecialtyNameMatcher(SpecialtyDictionary dictionary) {
		this.dictionary = dictionary;
	}

	/**
	 * @param sourceKey 관리번호. 없으면 {@code null}
	 * @param allowed   현재 기본 카테고리에서 허용되는 특화 이름
	 */
	Optional<String> match(String sourceKey, String storeName, Set<String> allowed) {
		if (sourceKey != null) {
			String verified = dictionary.verifiedStores().get(sourceKey);
			if (verified != null && allowed.contains(verified)) {
				return Optional.of(verified);
			}
		}

		List<String> tokens = tokenize(storeName);
		if (tokens.isEmpty()) {
			return Optional.empty();
		}
		for (List<SpecialtyDictionary.Keyword> tier : List.of(dictionary.brands(), dictionary.menus())) {
			List<SpecialtyDictionary.Keyword> found = tier.stream()
				.filter(keyword -> allowed.contains(keyword.specialty()))
				.filter(keyword -> appearsIn(keyword, tokens))
				.toList();
			if (!found.isEmpty()) {
				return longest(found);
			}
		}
		return Optional.empty();
	}

	private static Optional<String> longest(List<SpecialtyDictionary.Keyword> found) {
		int maxLength = found.stream().mapToInt(SpecialtyNameMatcher::length).max().orElse(0);
		List<String> specialties = found.stream()
			.filter(keyword -> length(keyword) == maxLength)
			.map(SpecialtyDictionary.Keyword::specialty)
			.distinct()
			.toList();
		return specialties.size() == 1 ? Optional.of(specialties.get(0)) : Optional.empty();
	}

	private static int length(SpecialtyDictionary.Keyword keyword) {
		return keyword.text().replace(" ", "").length();
	}

	private List<String> tokenize(String storeName) {
		if (storeName == null) {
			return List.of();
		}
		String normalized = Normalizer.normalize(storeName, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
		List<String> tokens = new ArrayList<>();
		for (String token : DELIMITER.split(normalized)) {
			if (!token.isEmpty()) {
				tokens.add(mask(token));
			}
		}
		return tokens;
	}

	private String mask(String token) {
		String masked = token;
		for (String exclusion : dictionary.prefixExclusions()) {
			if (masked.startsWith(exclusion)) {
				masked = MASK.repeat(exclusion.length()) + masked.substring(exclusion.length());
			}
		}
		for (String exclusion : dictionary.exclusions()) {
			masked = masked.replace(exclusion, MASK.repeat(exclusion.length()));
		}
		return masked;
	}

	private static boolean appearsIn(SpecialtyDictionary.Keyword keyword, List<String> tokens) {
		List<String> parts = Arrays.asList(keyword.text().split(" "));
		if (parts.size() > 1) {
			return appearsAsPhrase(parts, tokens);
		}
		return tokens.stream().anyMatch(token -> appearsInToken(keyword, token));
	}

	private static boolean appearsInToken(SpecialtyDictionary.Keyword keyword, String token) {
		String text = keyword.text();
		if (token.startsWith(text)) {
			return true;
		}
		if (keyword.prefixOnly()) {
			return false;
		}
		if (token.endsWith(text)) {
			return true;
		}
		for (int at = token.indexOf(text); at >= 0; at = token.indexOf(text, at + 1)) {
			if (STORE_SUFFIXES.contains(token.substring(at + text.length()))) {
				return true;
			}
		}
		return false;
	}

	/** 첫 낱말은 토큰 끝에, 마지막 낱말은 다음 토큰 앞에 있어야 한다 */
	private static boolean appearsAsPhrase(List<String> parts, List<String> tokens) {
		int size = parts.size();
		for (int from = 0; from + size <= tokens.size(); from++) {
			boolean matched = tokens.get(from).endsWith(parts.get(0))
				&& tokens.get(from + size - 1).startsWith(parts.get(size - 1))
				&& tokens.subList(from + 1, from + size - 1).equals(parts.subList(1, size - 1));
			if (matched) {
				return true;
			}
		}
		return false;
	}
}
