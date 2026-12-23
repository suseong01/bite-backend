package com.suseong01.bite.domain.store.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

import com.suseong01.bite.domain.store.dto.StoreSyncRow;
import com.suseong01.bite.domain.store.dto.StoreSyncServiceType;

import tools.jackson.databind.JsonNode;

/**
 * 공공데이터 API 응답의 가게 한 건(JSON)을 {@link StoreSyncRow}로 바꾼다. FUNC-STORE-001
 * 필드명은 아직 실제 응답으로 확인하지 못한 추정값이다. 실제 응답이 다르면 아래 상수만 고친다.
 * 값이 비어 있어도 예외를 던지지 않고 {@code null}로 두며, 필수값 검사는 동기화 쪽(#47)이 한다.
 */
final class StorePublicDataRowMapper {

	// 응답 필드명(추정). 실제 응답 확인 후 이 상수만 수정한다
	static final String F_SOURCE_KEY = "MNG_NO";
	static final String F_NAME = "BPLC_NM";
	static final String F_STATUS_CODE = "SALS_STTS_CD";
	static final String F_CLOSED_DATE = "CLSBIZ_YMD";
	static final String F_ROAD_ADDRESS = "ROAD_NM_ADDR";
	static final String F_JIBUN_ADDRESS = "LOTNO_ADDR";
	static final String F_PHONE = "TELNO";
	static final String F_UPTAE = "BZSTAT_SE_NM";
	static final String F_SRC_X = "CRD_INFO_X";
	static final String F_SRC_Y = "CRD_INFO_Y";
	static final String F_MODIFIED_AT = "DAT_UPDT_PNT";

	private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyyMMdd");
	private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

	private StorePublicDataRowMapper() {
	}

	static StoreSyncRow toRow(StoreSyncServiceType serviceType, JsonNode item) {
		return StoreSyncRow.builder()
			.serviceType(serviceType)
			.sourceKey(text(item, F_SOURCE_KEY))
			.name(text(item, F_NAME))
			.roadAddress(text(item, F_ROAD_ADDRESS))
			.jibunAddress(text(item, F_JIBUN_ADDRESS))
			.phone(text(item, F_PHONE))
			.uptaeName(text(item, F_UPTAE))
			.statusCode(text(item, F_STATUS_CODE))
			.closedDate(date(text(item, F_CLOSED_DATE)))
			.srcX(number(text(item, F_SRC_X)))
			.srcY(number(text(item, F_SRC_Y)))
			.sourceModifiedAt(dateTime(text(item, F_MODIFIED_AT)))
			.build();
	}

	/** 비어 있거나 null 이면 null, 아니면 앞뒤 공백을 뗀 문자열 */
	private static String text(JsonNode item, String field) {
		JsonNode node = item.get(field);
		if (node == null || node.isNull()) {
			return null;
		}
		String value = node.asString().trim();
		return value.isEmpty() ? null : value;
	}

	/** yyyyMMdd 또는 yyyy-MM-dd 등. 숫자만 8자리 이상이면 앞 8자리를 날짜로 본다 */
	private static LocalDate date(String value) {
		String digits = digits(value);
		if (digits == null || digits.length() < 8) {
			return null;
		}
		try {
			return LocalDate.parse(digits.substring(0, 8), DATE);
		} catch (DateTimeParseException e) {
			return null;
		}
	}

	/** yyyyMMddHHmmss 또는 구분자가 섞인 형태. 시각이 없으면 그 날 0시로 본다 */
	private static LocalDateTime dateTime(String value) {
		String digits = digits(value);
		if (digits == null || digits.length() < 8) {
			return null;
		}
		try {
			if (digits.length() >= 14) {
				return LocalDateTime.parse(digits.substring(0, 14), DATE_TIME);
			}
			return LocalDate.parse(digits.substring(0, 8), DATE).atStartOfDay();
		} catch (DateTimeParseException e) {
			return null;
		}
	}

	private static String digits(String value) {
		return value == null ? null : value.replaceAll("\\D", "");
	}

	private static Double number(String value) {
		if (value == null) {
			return null;
		}
		try {
			return Double.valueOf(value);
		} catch (NumberFormatException e) {
			return null;
		}
	}
}
