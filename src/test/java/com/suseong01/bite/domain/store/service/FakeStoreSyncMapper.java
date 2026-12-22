package com.suseong01.bite.domain.store.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.suseong01.bite.domain.store.dto.StoreGeocodeStatus;
import com.suseong01.bite.domain.store.dto.StoreStatus;
import com.suseong01.bite.domain.store.dto.StoreSyncCurrentRow;
import com.suseong01.bite.domain.store.dto.StoreSyncWriteRow;
import com.suseong01.bite.domain.store.mapper.StoreSyncMapper;

/**
 * DB 대신 메모리에 store·store_report를 흉내 내는 가짜 매퍼. FUNC-STORE-001
 * UPDATE의 updateLocation·updateSpecialty·kakaoMatchPending 분기는 XML 매퍼와 같게 동작한다.
 */
class FakeStoreSyncMapper implements StoreSyncMapper {

	static class Store {
		Long id;
		String sourceKey;
		String name;
		int categoryId;
		Integer specialtyCategoryId;
		int regionId;
		String roadAddress;
		String jibunAddress;
		String phone;
		StoreStatus status;
		LocalDate closedAt;
		Double srcX;
		Double srcY;
		BigDecimal lat;
		BigDecimal lng;
		StoreGeocodeStatus geocodeStatus;
		String kakaoMatchStatus;
		LocalDateTime locationFixedAt;
		LocalDateTime syncedAt;
		LocalDateTime sourceModifiedAt;
	}

	record Report(Long storeId, String status, LocalDateTime handledAt) {
	}

	final Map<String, Store> stores = new LinkedHashMap<>();
	final List<Report> reports = new ArrayList<>();
	private long nextId = 1;

	Store get(String sourceKey) {
		return stores.get(sourceKey);
	}

	/** 이미 있는 가게를 만든다(이전 동기화·초기 적재 결과) */
	Store put(String sourceKey, String roadAddress, StoreStatus status) {
		Store store = new Store();
		store.id = nextId++;
		store.sourceKey = sourceKey;
		store.name = "기존 가게";
		store.roadAddress = roadAddress;
		store.status = status;
		store.closedAt = status == StoreStatus.CLOSED ? LocalDate.of(2026, 1, 1) : null;
		store.geocodeStatus = StoreGeocodeStatus.OK;
		store.kakaoMatchStatus = "MATCHED";
		stores.put(sourceKey, store);
		return store;
	}

	void addReport(Long storeId, String status) {
		reports.add(new Report(storeId, status, null));
	}

	@Override
	public Optional<StoreSyncCurrentRow> findBySourceKey(String sourceKey) {
		return Optional.ofNullable(stores.get(sourceKey)).map(s -> StoreSyncCurrentRow.builder()
			.id(s.id)
			.roadAddress(s.roadAddress)
			.jibunAddress(s.jibunAddress)
			.status(s.status)
			.closedAt(s.closedAt)
			.locationFixedAt(s.locationFixedAt)
			.specialtyCategoryId(s.specialtyCategoryId)
			.build());
	}

	@Override
	public void insertStore(StoreSyncWriteRow row) {
		if (stores.containsKey(row.getSourceKey())) {
			throw new IllegalStateException("uk_store_source_key 중복: " + row.getSourceKey());
		}
		Store store = new Store();
		store.id = nextId++;
		store.sourceKey = row.getSourceKey();
		store.kakaoMatchStatus = "PENDING";
		store.lat = row.getLat();
		store.lng = row.getLng();
		store.geocodeStatus = row.getGeocodeStatus();
		store.specialtyCategoryId = row.getSpecialtyCategoryId();
		copy(row, store);
		stores.put(store.sourceKey, store);
	}

	@Override
	public int updateStore(StoreSyncWriteRow row) {
		Store store = stores.values().stream().filter(s -> s.id.equals(row.getId())).findFirst().orElseThrow();
		copy(row, store);
		if (row.isUpdateSpecialty()) {
			store.specialtyCategoryId = row.getSpecialtyCategoryId();
		}
		if (row.isUpdateLocation()) {
			store.lat = row.getLat();
			store.lng = row.getLng();
			store.geocodeStatus = row.getGeocodeStatus();
		}
		if (row.isKakaoMatchPending()) {
			store.kakaoMatchStatus = "PENDING";
		}
		return 1;
	}

	private static void copy(StoreSyncWriteRow row, Store store) {
		store.name = row.getName();
		store.categoryId = row.getCategoryId();
		store.regionId = row.getRegionId();
		store.roadAddress = row.getRoadAddress();
		store.jibunAddress = row.getJibunAddress();
		store.phone = row.getPhone();
		store.status = row.getStatus();
		store.closedAt = row.getClosedAt();
		store.srcX = row.getSrcX();
		store.srcY = row.getSrcY();
		store.syncedAt = row.getSyncedAt();
		store.sourceModifiedAt = row.getSourceModifiedAt();
	}

	@Override
	public LocalDateTime findLastSourceModifiedAt() {
		return stores.values().stream().map(s -> s.sourceModifiedAt).filter(java.util.Objects::nonNull)
			.max(LocalDateTime::compareTo).orElse(null);
	}

	@Override
	public boolean existsClosureReport(Long storeId, String status) {
		return reports.stream().anyMatch(r -> r.storeId().equals(storeId) && r.status().equals(status));
	}

	@Override
	public int acceptPendingClosureReports(Long storeId, LocalDateTime now) {
		int changed = 0;
		for (int i = 0; i < reports.size(); i++) {
			Report r = reports.get(i);
			if (r.storeId().equals(storeId) && r.status().equals("PENDING")) {
				reports.set(i, new Report(storeId, "ACCEPTED", now));
				changed++;
			}
		}
		return changed;
	}
}
