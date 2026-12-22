package com.suseong01.bite.domain.store.service;

import java.math.BigDecimal;
import java.net.http.HttpClient;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.DefaultUriBuilderFactory;
import org.springframework.web.util.DefaultUriBuilderFactory.EncodingMode;

import com.suseong01.bite.domain.store.dto.StoreKakaoPlace;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * 카카오 로컬 키워드 검색. FUNC-STORE-012
 * 사용자 요청 중에 부르므로 재시도하지 않는다. 실패하면 예외를 던지고, 부른 쪽이 다음 조회에서 다시 시도하게 둔다.
 */
@Component
public class StoreKakaoLocalClient {

	/** 카카오가 한 번에 주는 최대 건수 */
	private static final int PAGE_SIZE = 15;

	private final RestClient restClient;
	private final StoreKakaoProperties properties;
	private final JsonMapper jsonMapper = JsonMapper.builder().build();

	@Autowired
	public StoreKakaoLocalClient(StoreKakaoProperties properties) {
		this(newBuilder().requestFactory(requestFactory(properties)).build(), properties);
	}

	StoreKakaoLocalClient(RestClient restClient, StoreKakaoProperties properties) {
		this.restClient = restClient;
		this.properties = properties;
	}

	/** 가게 이름의 특수문자(&amp; 등)가 값 그대로 전달되도록 변수 값만 인코딩하는 빌더 */
	static RestClient.Builder newBuilder() {
		DefaultUriBuilderFactory uriBuilderFactory = new DefaultUriBuilderFactory();
		uriBuilderFactory.setEncodingMode(EncodingMode.VALUES_ONLY);
		return RestClient.builder().uriBuilderFactory(uriBuilderFactory);
	}

	private static JdkClientHttpRequestFactory requestFactory(StoreKakaoProperties properties) {
		JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(
			HttpClient.newBuilder().connectTimeout(properties.connectTimeout()).build());
		factory.setReadTimeout(properties.readTimeout());
		return factory;
	}

	/**
	 * 키워드로 장소를 찾는다. 좌표가 둘 다 있으면 그 주변(설정한 반경)만 찾는다.
	 *
	 * @throws org.springframework.web.client.RestClientException 요청 실패(타임아웃·한도 초과 포함)
	 * @throws IllegalStateException 응답에 documents 배열이 없음
	 */
	public List<StoreKakaoPlace> search(String query, BigDecimal lat, BigDecimal lng) {
		StringBuilder template = new StringBuilder(properties.keywordSearchUrl())
			.append("?query={query}&size={size}");
		Map<String, Object> variables = new HashMap<>();
		variables.put("query", query);
		variables.put("size", PAGE_SIZE);
		if (lat != null && lng != null) {
			template.append("&x={x}&y={y}&radius={radius}");
			variables.put("x", lng.toPlainString());
			variables.put("y", lat.toPlainString());
			variables.put("radius", properties.radiusMeters());
		}

		String body = restClient.get()
			.uri(template.toString(), variables)
			.header(HttpHeaders.AUTHORIZATION, "KakaoAK " + properties.restApiKey())
			.retrieve()
			.body(String.class);
		return parse(body);
	}

	private List<StoreKakaoPlace> parse(String body) {
		JsonNode documents = body == null ? null : jsonMapper.readTree(body).get("documents");
		if (documents == null || !documents.isArray()) {
			throw new IllegalStateException("invalid kakao response");
		}
		List<StoreKakaoPlace> places = new ArrayList<>();
		documents.forEach(document -> places.add(new StoreKakaoPlace(
			document.path("id").asString(""),
			document.path("place_name").asString(""),
			document.path("address_name").asString(""),
			document.path("road_address_name").asString(""))));
		return places;
	}
}
