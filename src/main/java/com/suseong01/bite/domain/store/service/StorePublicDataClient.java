package com.suseong01.bite.domain.store.service;

import java.net.http.HttpClient;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.util.DefaultUriBuilderFactory;
import org.springframework.web.util.DefaultUriBuilderFactory.EncodingMode;

import com.suseong01.bite.domain.store.dto.StorePublicDataPage;
import com.suseong01.bite.domain.store.dto.StoreSyncRow;
import com.suseong01.bite.domain.store.dto.StoreSyncServiceType;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.GlobalErrorCode;

import lombok.extern.slf4j.Slf4j;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * 공공데이터 인허가 API에서 가게 변경분을 한 페이지씩 받아 온다. FUNC-STORE-001 2~3단계
 * 한 페이지 요청이 실패하면 설정한 횟수(기본 3회)까지 다시 시도하고, 그래도 실패하면
 * {@link GlobalErrorCode#EXTERNAL_API_ERROR}로 알려 이후 단계가 돌지 않게 한다.
 * 응답 구조(response.body.items.item 등)는 아직 실제 응답으로 확인하지 못한 추정이며, 필드명은
 * {@link StorePublicDataRowMapper}에 모아 두었다.
 * 요청 주소에 인증키가 들어가므로 예외 메시지·주소를 로그에 남기지 않는다.
 */
@Slf4j
@Component
public class StorePublicDataClient {

	private static final DateTimeFormatter SINCE_FORMAT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
	private static final Set<String> SUCCESS_CODES = Set.of("00", "0", "INFO-000");
	private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
	private static final Duration READ_TIMEOUT = Duration.ofSeconds(30);

	private final RestClient restClient;
	private final StorePublicDataProperties properties;
	private final JsonMapper jsonMapper = JsonMapper.builder().build();

	@Autowired
	public StorePublicDataClient(StorePublicDataProperties properties) {
		this(newBuilder()
			.requestFactory(requestFactory())
			.build(), properties);
	}

	StorePublicDataClient(RestClient restClient, StorePublicDataProperties properties) {
		this.restClient = restClient;
		this.properties = properties;
	}

	/** 인증키 값을 안전하게 인코딩하도록 변수 값만 인코딩하는 빌더(테스트도 같은 빌더를 쓴다) */
	static RestClient.Builder newBuilder() {
		DefaultUriBuilderFactory uriBuilderFactory = new DefaultUriBuilderFactory();
		uriBuilderFactory.setEncodingMode(EncodingMode.VALUES_ONLY);
		return RestClient.builder().uriBuilderFactory(uriBuilderFactory);
	}

	private static JdkClientHttpRequestFactory requestFactory() {
		JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(
			HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build());
		factory.setReadTimeout(READ_TIMEOUT);
		return factory;
	}

	/**
	 * 한 업종의 한 페이지를 받는다.
	 *
	 * @param serviceType 업종(조회 서비스)
	 * @param pageNo 1부터 시작하는 페이지 번호
	 * @param lastSuccessAt 마지막 성공 시각. {@code null}이면 전체(최초 적재), 있으면 그 이후 변경분
	 * @throws BusinessException 인증키 없음, 또는 재시도 후에도 실패({@code EXTERNAL_API_ERROR})
	 */
	public StorePublicDataPage fetchPage(StoreSyncServiceType serviceType, int pageNo, LocalDateTime lastSuccessAt) {
		if (!properties.hasServiceKey()) {
			log.error("공공데이터 인증키(PUBLIC_DATA_API_KEY)가 설정되지 않았다");
			throw new BusinessException(GlobalErrorCode.EXTERNAL_API_ERROR);
		}

		StringBuilder template = new StringBuilder(properties.urlOf(serviceType))
			.append("?serviceKey={serviceKey}&pageNo={pageNo}&numOfRows={numOfRows}&returnType=json");
		Map<String, Object> variables = new HashMap<>();
		variables.put("serviceKey", properties.serviceKey());
		variables.put("pageNo", pageNo);
		variables.put("numOfRows", properties.pageSize());
		if (lastSuccessAt != null) {
			template.append("&cond[DAT_UPDT_PNT::GTE]={since}");
			variables.put("since", lastSuccessAt.format(SINCE_FORMAT));
		}

		for (int attempt = 1; attempt <= properties.maxAttempts(); attempt++) {
			try {
				String body = restClient.get().uri(template.toString(), variables).retrieve().body(String.class);
				return parse(serviceType, body);
			} catch (RestClientException | JacksonException | InvalidResponseException e) {
				// 예외 메시지에는 인증키가 든 주소가 있을 수 있어 종류만 남긴다
				log.warn("공공데이터 API 요청 실패 업종={} 페이지={} 시도={}/{} 원인={}", serviceType, pageNo, attempt,
					properties.maxAttempts(), e.getClass().getSimpleName());
				if (attempt < properties.maxAttempts()) {
					pause();
				}
			}
		}
		throw new BusinessException(GlobalErrorCode.EXTERNAL_API_ERROR);
	}

	private StorePublicDataPage parse(StoreSyncServiceType serviceType, String body) {
		if (body == null || body.isBlank()) {
			throw new InvalidResponseException();
		}
		JsonNode root = jsonMapper.readTree(body);
		JsonNode response = root.has("response") ? root.get("response") : root;

		JsonNode resultCode = response.path("header").path("resultCode");
		if (!resultCode.isMissingNode() && !SUCCESS_CODES.contains(resultCode.asString())) {
			throw new InvalidResponseException();
		}

		JsonNode bodyNode = response.path("body");
		int totalCount = bodyNode.path("totalCount").asInt(0);
		JsonNode items = bodyNode.path("items");
		if (items.has("item")) {
			items = items.get("item");
		}

		List<StoreSyncRow> rows = new ArrayList<>();
		if (items.isArray()) {
			items.forEach(item -> rows.add(StorePublicDataRowMapper.toRow(serviceType, item)));
		} else if (items.isObject()) {
			rows.add(StorePublicDataRowMapper.toRow(serviceType, items));
		}
		return new StorePublicDataPage(rows, totalCount);
	}

	private void pause() {
		long millis = properties.retryDelay().toMillis();
		if (millis <= 0) {
			return;
		}
		try {
			Thread.sleep(millis);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new BusinessException(GlobalErrorCode.EXTERNAL_API_ERROR);
		}
	}

	/** 응답이 비었거나 결과 코드가 정상이 아님(재시도 대상) */
	private static final class InvalidResponseException extends RuntimeException {

		private static final long serialVersionUID = 1L;

		InvalidResponseException() {
			super("invalid public data response", null, false, false);
		}
	}
}
