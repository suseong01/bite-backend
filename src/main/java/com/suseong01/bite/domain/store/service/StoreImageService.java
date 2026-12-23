package com.suseong01.bite.domain.store.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.suseong01.bite.domain.store.dto.StoreDetailRow;
import com.suseong01.bite.domain.store.dto.StoreImageTarget;
import com.suseong01.bite.domain.store.dto.StoreStatus;
import com.suseong01.bite.domain.store.dto.StoreTourPlace;
import com.suseong01.bite.domain.store.mapper.StoreDetailMapper;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * 리뷰 사진이 없는 가게의 대표사진. 상세를 처음 볼 때 TourAPI 에서 찾아 {@code store.image_url}에 저장한다. FUNC-STORE-008
 * 주변 음식점 중 이름이 같은 곳, 없으면 이름이 포함 관계인 곳의 사진을 쓴다.
 * 정상 응답이면 사진이 없어도 조회 시각을 남겨 다시 부르지 않고, 호출에 실패하면 남기지 않아 다음 조회에서 다시 시도한다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StoreImageService {

	/** 포함 관계로 볼 때 짧은 쪽 이름의 최소 글자 수 */
	private static final int MIN_CONTAINED_LENGTH = 2;
	/** {@code store.image_url} 길이 */
	private static final int MAX_URL_LENGTH = 500;
	private static final String HTTP = "http://";
	private static final String HTTPS = "https://";

	private final StoreTourApiClient client;
	private final StoreTourApiProperties properties;
	private final StoreDetailMapper storeDetailMapper;

	/**
	 * 저장된 대표사진을 돌려주고, 아직 조회하지 않은 가게면 조회해 저장한다. 어떤 실패도 가게 상세를 막지 않는다.
	 *
	 * @return 대표사진 URL. 없거나 가져오지 못했으면 null
	 */
	public String find(StoreDetailRow row) {
		if (row.getImageUrl() != null) {
			return row.getImageUrl();
		}
		StoreImageTarget target = StoreImageTarget.builder().storeId(row.getStoreId()).name(row.getName())
			.status(row.getStatus()).lat(row.getLat()).lng(row.getLng()).imageCheckedAt(row.getImageCheckedAt())
			.build();
		return needsLookup(target) ? lookup(target) : null;
	}

	/** TourAPI 를 불러야 하는 가게인지. 저장된 사진이나 조회 기록이 있거나, 폐업·좌표 없음·키 없음이면 부르지 않는다 */
	public boolean needsLookup(StoreImageTarget target) {
		return target.getImageUrl() == null && target.getImageCheckedAt() == null
			&& target.getStatus() != StoreStatus.CLOSED && target.getLat() != null && target.getLng() != null
			&& !StoreKakaoNormalizer.name(target.getName()).isEmpty() && properties.hasServiceKey();
	}

	/**
	 * {@link #needsLookup}인 가게를 TourAPI 에서 찾아 저장한다. 실패해도 예외를 던지지 않는다.
	 *
	 * @return 대표사진 URL. 없거나 가져오지 못했으면 null
	 */
	public String lookup(StoreImageTarget target) {
		try {
			String imageUrl = pick(StoreKakaoNormalizer.name(target.getName()),
				client.search(target.getLat(), target.getLng()));
			storeDetailMapper.updateImage(target.getStoreId(), imageUrl);
			return imageUrl;
		} catch (RuntimeException e) {
			// 예외 메시지에는 인증키가 든 주소가 있을 수 있어 종류만 남긴다
			log.warn("가게 대표사진 조회에 실패했습니다. 가게={} 원인={}", target.getStoreId(), e.getClass().getSimpleName());
			return null;
		}
	}

	/** 이름이 같은 곳이 있으면 그중에서만, 없으면 포함 관계인 곳에서 가장 가까운 사진을 고른다 */
	private String pick(String storeName, List<StoreTourPlace> places) {
		List<StoreTourPlace> matches = places.stream()
			.filter(place -> storeName.equals(StoreKakaoNormalizer.name(place.title())))
			.toList();
		if (matches.isEmpty()) {
			matches = places.stream()
				.filter(place -> contains(storeName, StoreKakaoNormalizer.name(place.title())))
				.toList();
		}
		return matches.stream()
			.map(place -> toHttps(place.firstImage()))
			.filter(url -> url != null)
			.findFirst()
			.orElse(null);
	}

	private boolean contains(String storeName, String placeName) {
		boolean storeIsShorter = storeName.length() <= placeName.length();
		String shorter = storeIsShorter ? storeName : placeName;
		String longer = storeIsShorter ? placeName : storeName;
		return shorter.length() >= MIN_CONTAINED_LENGTH && longer.contains(shorter);
	}

	/** http 주소는 https 로 바꾼다. 웹 주소가 아니거나 컬럼보다 길면 없는 것으로 본다 */
	private String toHttps(String url) {
		String https = url.startsWith(HTTP) ? HTTPS + url.substring(HTTP.length()) : url;
		return https.startsWith(HTTPS) && https.length() <= MAX_URL_LENGTH ? https : null;
	}
}
