package com.suseong01.bite.domain.store.service;

import static java.util.Map.entry;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * 공공데이터와 카카오의 이름·주소를 비교할 수 있게 다듬는다. FUNC-STORE-012 1~2단계
 */
final class StoreKakaoNormalizer {

	private static final Pattern COMPANY = Pattern.compile("\\(주\\)|㈜|주식회사");
	private static final Pattern PARENTHESIZED = Pattern.compile("\\([^)]*\\)");
	/** 이름 뒤에 띄어 쓴 지점명. 예: " 만수점". 중국집 상호의 "반점"은 지점명이 아니다 */
	private static final Pattern TRAILING_BRANCH = Pattern.compile("(?<=\\S)\\s+(?!\\S*반점$)\\S+점$");
	private static final Pattern NOT_LETTER_OR_DIGIT = Pattern.compile("[^\\p{L}\\p{N}]");
	private static final Pattern BRANCH_SUFFIX = Pattern.compile("(?<=.)(본점|점)$");

	/** 건물번호(도로명)·번지(지번). 예: 37, 374-2, 산12-3, 415-4번지 */
	private static final Pattern LOT_NUMBER = Pattern.compile("(산?\\d+(-\\d+)?)(번지)?");

	/**
	 * 시도 이름을 약칭으로 맞춘다. 광주·전남은 통합(전남광주통합특별시) 전후 표기가 섞일 수 있어 하나로 본다
	 * (두 지역의 시·군·구 이름은 겹치지 않는다).
	 */
	private static final Map<String, String> SIDO = Map.ofEntries(
		entry("서울특별시", "서울"), entry("서울시", "서울"), entry("부산광역시", "부산"), entry("대구광역시", "대구"),
		entry("인천광역시", "인천"), entry("대전광역시", "대전"), entry("울산광역시", "울산"),
		entry("세종특별자치시", "세종"), entry("경기도", "경기"), entry("강원특별자치도", "강원"), entry("강원도", "강원"),
		entry("충청북도", "충북"), entry("충청남도", "충남"), entry("전북특별자치도", "전북"), entry("전라북도", "전북"),
		entry("경상북도", "경북"), entry("경상남도", "경남"), entry("제주특별자치도", "제주"), entry("제주도", "제주"),
		entry("전남광주통합특별시", "전남광주"), entry("광주광역시", "전남광주"), entry("광주", "전남광주"),
		entry("전라남도", "전남광주"), entry("전남", "전남광주"));

	private StoreKakaoNormalizer() {
	}

	/** 소문자화하고 법인 표기·괄호 설명·공백·특수문자·끝의 "본점"/"점"을 뗀다. "&"는 "앤"으로 본다. 값이 없으면 빈 문자열 */
	static String name(String name) {
		if (name == null) {
			return "";
		}
		String compact = COMPANY.matcher(name.toLowerCase(Locale.ROOT)).replaceAll("");
		String withoutNote = PARENTHESIZED.matcher(compact).replaceAll("");
		if (!withoutNote.isBlank()) {
			compact = withoutNote;
		}
		compact = compact.replace("&", "앤");
		compact = NOT_LETTER_OR_DIGIT.matcher(compact).replaceAll("");
		return BRANCH_SUFFIX.matcher(compact).replaceAll("");
	}

	/** 띄어 쓴 지점명을 뗀 이름의 정규화 값. 지점명이 없으면 {@link #name}과 같다 */
	static String nameWithoutBranch(String name) {
		return name == null ? "" : name(TRAILING_BRANCH.matcher(name.strip()).replaceFirst(""));
	}

	/**
	 * 건물번호·번지까지만 남긴다. 층·호·괄호 설명은 버린다.
	 * 번호가 없는 주소는 동 단위까지만 같아도 일치해 버리므로 빈 문자열(비교 대상 아님)로 본다.
	 */
	static String address(String address) {
		List<String> tokens = tokens(address);
		for (int i = 1; i < tokens.size(); i++) {
			var number = LOT_NUMBER.matcher(tokens.get(i));
			if (number.matches()) {
				List<String> head = new ArrayList<>(tokens.subList(0, i));
				head.add(number.group(1));
				return String.join(" ", head);
			}
		}
		return "";
	}

	/** 시도부터 시·군·구까지. 좌표가 없는 가게의 검색어에 쓴다 */
	static String district(String address) {
		List<String> tokens = tokens(address);
		if (tokens.isEmpty()) {
			return "";
		}
		int end = 1;
		while (end < tokens.size() && tokens.get(end).matches(".+[시군구]")) {
			end++;
		}
		return String.join(" ", tokens.subList(0, end));
	}

	/** 첫 쉼표·괄호 앞부분을 공백으로 나누고 시도 이름을 약칭으로 바꾼다 */
	private static List<String> tokens(String address) {
		if (address == null) {
			return List.of();
		}
		String head = address.split("[,(]", 2)[0].strip();
		if (head.isEmpty()) {
			return List.of();
		}
		List<String> tokens = new ArrayList<>(List.of(head.split("\\s+")));
		tokens.set(0, SIDO.getOrDefault(tokens.getFirst(), tokens.getFirst()));
		return tokens;
	}
}
