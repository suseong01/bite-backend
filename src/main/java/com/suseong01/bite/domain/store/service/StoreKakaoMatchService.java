package com.suseong01.bite.domain.store.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.suseong01.bite.domain.store.dto.StoreDetailRow;
import com.suseong01.bite.domain.store.dto.StoreKakaoMatchStatus;
import com.suseong01.bite.domain.store.dto.StoreKakaoPlace;
import com.suseong01.bite.domain.store.mapper.StoreDetailMapper;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * 가게 상세를 처음 볼 때 카카오 장소를 맞춰 본다. FUNC-STORE-012
 * 이름이 같고(카카오에만 붙은 지점명은 허용) 도로명·지번 중 하나가 같은 장소가 정확히 1개면 MATCHED, 아니면 NONE 으로 저장한다.
 * 호출에 실패하면 PENDING 으로 두어 다음 조회에서 다시 시도한다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StoreKakaoMatchService {

	private static final String PLACE_URL_PREFIX = "https://place.map.kakao.com/";

	private final StoreKakaoLocalClient client;
	private final StoreKakaoProperties properties;
	private final StoreDetailMapper storeDetailMapper;

	/**
	 * PENDING 가게를 매칭한다. 어떤 실패도 가게 상세를 막지 않는다.
	 *
	 * @return 매칭된 장소 링크. 매칭하지 못했거나 저장하지 못했으면 null
	 */
	public String match(StoreDetailRow row) {
		if (!properties.hasRestApiKey()) {
			return null;
		}
		try {
			List<StoreKakaoPlace> matches = findMatches(row);
			if (matches.size() != 1) {
				storeDetailMapper.updateKakaoMatch(row.getStoreId(), StoreKakaoMatchStatus.NONE, null, null);
				return null;
			}
			String placeId = matches.getFirst().id();
			String placeUrl = PLACE_URL_PREFIX + placeId;
			int updated = storeDetailMapper.updateKakaoMatch(row.getStoreId(), StoreKakaoMatchStatus.MATCHED, placeId,
				placeUrl);
			return updated == 1 ? placeUrl : null;
		} catch (RuntimeException e) {
			log.warn("카카오 장소 매칭에 실패했습니다. 가게={} 원인={}", row.getStoreId(), e.getClass().getSimpleName());
			return null;
		}
	}

	/** 비교할 이름이나 주소가 없으면 일치할 수 없으므로 카카오를 부르지 않는다 */
	private List<StoreKakaoPlace> findMatches(StoreDetailRow row) {
		String name = StoreKakaoNormalizer.name(row.getName());
		String road = StoreKakaoNormalizer.address(row.getRoadAddress());
		String jibun = StoreKakaoNormalizer.address(row.getJibunAddress());
		if (name.isEmpty() || road.isEmpty() && jibun.isEmpty()) {
			return List.of();
		}
		return client.search(query(row), row.getLat(), row.getLng()).stream()
			.filter(place -> !place.id().isBlank())
			.filter(place -> sameName(name, place.name()))
			.filter(place -> same(road, place.roadAddress()) || same(jibun, place.jibunAddress()))
			.toList();
	}

	/** 좌표가 있으면 이름만으로 주변을 찾고, 없으면 시·군·구를 붙여 찾는다 */
	private String query(StoreDetailRow row) {
		if (row.getLat() != null && row.getLng() != null) {
			return row.getName();
		}
		String address = row.getRoadAddress() != null ? row.getRoadAddress() : row.getJibunAddress();
		return StoreKakaoNormalizer.district(address) + " " + row.getName();
	}

	/** 카카오에만 지점명이 붙은 경우("몽땅치킨" - "몽땅치킨 만수점")도 같은 이름으로 본다. 주소 일치는 따로 확인한다 */
	private boolean sameName(String storeName, String placeName) {
		return storeName.equals(StoreKakaoNormalizer.name(placeName))
			|| storeName.equals(StoreKakaoNormalizer.nameWithoutBranch(placeName));
	}

	private boolean same(String storeAddress, String placeAddress) {
		return !storeAddress.isEmpty() && storeAddress.equals(StoreKakaoNormalizer.address(placeAddress));
	}
}
