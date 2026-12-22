package com.suseong01.bite.domain.store.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import lombok.Builder;
import lombok.Getter;

/**
 * 동기화로 {@code store}에 INSERT·UPDATE 할 값(MyBatis 파라미터). FUNC-STORE-001
 * {@code updateLocation}이 {@code false}면(관리자가 좌표를 고친 가게) UPDATE 때 lat·lng·geocode_status를 덮어쓰지 않는다.
 * {@code kakaoMatchPending}이 {@code true}면(신규·주소 변경) 카카오 매칭 대기로 표시한다.
 * {@code updateSpecialty}가 {@code true}면(값이 바뀔 때만) UPDATE 때 specialty_category_id를 쓴다. FUNC-COMMON-002
 */
@Getter
@Builder
public class StoreSyncWriteRow {

	/** UPDATE 대상 가게 ID. INSERT 때는 null */
	private Long id;
	private String sourceKey;
	private String name;
	private int categoryId;
	private int regionId;
	private String roadAddress;
	private String jibunAddress;
	private String phone;
	private StoreStatus status;
	private LocalDate closedAt;
	private Double srcX;
	private Double srcY;
	private BigDecimal lat;
	private BigDecimal lng;
	private StoreGeocodeStatus geocodeStatus;
	private boolean updateLocation;
	private boolean kakaoMatchPending;
	private Integer specialtyCategoryId;
	private boolean updateSpecialty;
	private LocalDateTime sourceModifiedAt;
	private LocalDateTime syncedAt;

}
