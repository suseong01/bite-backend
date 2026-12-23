package com.suseong01.bite.domain.store.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Set;

import lombok.Builder;

/**
 * 동기화에 쓰는 공공데이터 가게 한 행. FUNC-STORE-001
 * 공공데이터 수신(외부 API)은 이 행 목록을 만들어 동기화에 넘긴다.
 *
 * @param serviceType 인허가 업종
 * @param sourceKey 관리번호({@code store.source_key})
 * @param name 사업장명
 * @param roadAddress 도로명 주소
 * @param jibunAddress 지번 주소
 * @param phone 소재지 전화
 * @param uptaeName 업태구분명
 * @param statusCode 영업상태코드(01 영업, 02 휴업, 03 폐업, 04 취소·말소, 05 제외·삭제)
 * @param closedDate 폐업일자, 없으면 {@code null}
 * @param srcX 원본 X (EPSG:5174), 없으면 {@code null}
 * @param srcY 원본 Y (EPSG:5174), 없으면 {@code null}
 * @param sourceModifiedAt 공공데이터 최종수정시점
 */
@Builder
public record StoreSyncRow(
	StoreSyncServiceType serviceType,
	String sourceKey,
	String name,
	String roadAddress,
	String jibunAddress,
	String phone,
	String uptaeName,
	String statusCode,
	LocalDate closedDate,
	Double srcX,
	Double srcY,
	LocalDateTime sourceModifiedAt) {

	/** 폐업으로 보는 영업상태코드: 03 폐업, 04 취소·말소·만료·정지·중지, 05 제외·삭제·전출 */
	private static final Set<String> CLOSED_STATUS_CODES = Set.of("03", "04", "05");

	/** 휴업으로 보는 영업상태코드: 02 휴업 */
	private static final String SUSPENDED_STATUS_CODE = "02";

	/** 폐업 행인지. 01(영업)·02(휴업)과 그 밖의 값은 폐업이 아니다 */
	public boolean isClosed() {
		return statusCode != null && CLOSED_STATUS_CODES.contains(statusCode.trim());
	}

	/** 휴업(02) 행인지. FUNC-STORE-002 */
	public boolean isSuspended() {
		return statusCode != null && SUSPENDED_STATUS_CODE.equals(statusCode.trim());
	}
}
