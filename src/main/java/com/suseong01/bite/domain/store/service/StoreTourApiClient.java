package com.suseong01.bite.domain.store.service;

import java.math.BigDecimal;
import java.net.http.HttpClient;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import com.suseong01.bite.domain.store.dto.StoreTourPlace;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * 한국관광공사 TourAPI 위치기반 음식점 조회. FUNC-STORE-008
 * 사용자 요청 중에 부르므로 재시도하지 않는다. 정상 응답이 아니면 예외를 던진다("없음"으로 굳지 않게).
 * 요청 주소에 인증키가 들어가므로 예외 메시지·주소를 로그에 남기지 않는다.
 */
@Component
public class StoreTourApiClient {

	/** 음식점 관광타입 ID */
	private static final String RESTAURANT_CONTENT_TYPE = "39";
	/** 반경이 좁아 한 페이지면 충분하다 */
	private static final int PAGE_SIZE = 100;
	private static final String SUCCESS_CODE = "0000";

	private final RestClient restClient;
	private final StoreTourApiProperties properties;
	private final JsonMapper jsonMapper = JsonMapper.builder().build();

	@Autowired
	public StoreTourApiClient(StoreTourApiProperties properties) {
		this(StoreKakaoLocalClient.newBuilder().requestFactory(requestFactory(properties)).build(), properties);
	}

	StoreTourApiClient(RestClient restClient, StoreTourApiProperties properties) {
		this.restClient = restClient;
		this.properties = properties;
	}

	private static JdkClientHttpRequestFactory requestFactory(StoreTourApiProperties properties) {
		JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(
			HttpClient.newBuilder().connectTimeout(properties.connectTimeout()).build());
		factory.setReadTimeout(properties.readTimeout());
		return factory;
	}

	/**
	 * 좌표 주변(설정한 반경)의 음식점을 가까운 순으로 가져온다.
	 *
	 * @throws org.springframework.web.client.RestClientException 요청 실패(타임아웃·한도 초과 포함)
	 * @throws RuntimeException 응답이 JSON 이 아니거나 결과 코드가 정상이 아님
	 */
	public List<StoreTourPlace> search(BigDecimal lat, BigDecimal lng) {
		String body = restClient.get()
			.uri(properties.locationUrl()
					+ "?serviceKey={serviceKey}&MobileOS=ETC&MobileApp=BITE&_type=json&arrange=E"
					+ "&contentTypeId={contentTypeId}&mapX={mapX}&mapY={mapY}&radius={radius}&numOfRows={numOfRows}",
				Map.of("serviceKey", properties.serviceKey(), "contentTypeId", RESTAURANT_CONTENT_TYPE,
					"mapX", lng.toPlainString(), "mapY", lat.toPlainString(), "radius", properties.radiusMeters(),
					"numOfRows", PAGE_SIZE))
			.retrieve()
			.body(String.class);
		return parse(body);
	}

	/** 결과가 없으면 items 가 빈 문자열로 온다. 한 건이면 item 이 배열이 아닐 수 있다 */
	private List<StoreTourPlace> parse(String body) {
		JsonNode response = body == null ? null : jsonMapper.readTree(body).get("response");
		if (response == null || !SUCCESS_CODE.equals(response.path("header").path("resultCode").asString(""))) {
			throw new IllegalStateException("invalid tour api response");
		}
		JsonNode item = response.path("body").path("items").path("item");
		if (item.isMissingNode() && response.path("body").path("totalCount").asInt(-1) != 0) {
			throw new IllegalStateException("invalid tour api response");
		}
		List<StoreTourPlace> places = new ArrayList<>();
		if (item.isArray()) {
			item.forEach(node -> places.add(toPlace(node)));
		} else if (item.isObject()) {
			places.add(toPlace(item));
		}
		return places;
	}

	private StoreTourPlace toPlace(JsonNode node) {
		return new StoreTourPlace(node.path("title").asString(""), node.path("firstimage").asString(""));
	}
}
