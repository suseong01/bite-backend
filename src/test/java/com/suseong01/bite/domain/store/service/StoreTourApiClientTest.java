package com.suseong01.bite.domain.store.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import com.suseong01.bite.domain.store.dto.StoreTourPlace;

/** FUNC-STORE-008 TourAPI 주변 음식점 요청·응답. 가짜 서버로 검증한다. */
class StoreTourApiClientTest {

	private static final String URL = "https://api.test/locationBasedList2";
	private static final BigDecimal LAT = new BigDecimal("37.5563120");
	private static final BigDecimal LNG = new BigDecimal("126.9236410");

	private MockRestServiceServer server;
	private StoreTourApiClient client;

	@BeforeEach
	void setUp() {
		RestClient.Builder builder = StoreKakaoLocalClient.newBuilder();
		server = MockRestServiceServer.bindTo(builder).build();
		client = new StoreTourApiClient(builder.build(), new StoreTourApiProperties("test+key=", URL,
			Duration.ofSeconds(1), Duration.ofSeconds(2), 50, Duration.ofSeconds(2), 700));
	}

	private void respond(String json) {
		server.expect(requestTo(Matchers.startsWith(URL)))
			.andRespond(withSuccess(json, MediaType.APPLICATION_JSON));
	}

	private String ok(String items, int totalCount) {
		return """
			{"response":{"header":{"resultCode":"0000","resultMsg":"OK"},
			 "body":{"items":%s,"totalCount":%d}}}
			""".formatted(items, totalCount);
	}

	private List<StoreTourPlace> search() {
		return client.search(LAT, LNG);
	}

	@Test
	@DisplayName("음식점 타입·좌표(mapX=경도)·반경·인코딩한 키를 보내고 결과를 읽는다")
	void searchesNearStore() {
		server.expect(requestTo(Matchers.startsWith(URL)))
			.andExpect(queryParam("serviceKey", "test%2Bkey%3D"))
			.andExpect(queryParam("contentTypeId", "39"))
			.andExpect(queryParam("mapX", "126.9236410"))
			.andExpect(queryParam("mapY", "37.5563120"))
			.andExpect(queryParam("radius", "50"))
			.andExpect(queryParam("arrange", "E"))
			.andExpect(queryParam("_type", "json"))
			.andRespond(withSuccess(ok("""
				{"item":[{"title":"가게","firstimage":"http://img.test/1.jpg"},{"title":"사진없음","firstimage":""}]}
				""", 2), MediaType.APPLICATION_JSON));

		assertThat(search()).containsExactly(new StoreTourPlace("가게", "http://img.test/1.jpg"),
			new StoreTourPlace("사진없음", ""));
		server.verify();
	}

	@Test
	@DisplayName("결과가 없으면 items 가 빈 문자열이어도 빈 목록이다")
	void emptyResult() {
		respond(ok("\"\"", 0));

		assertThat(search()).isEmpty();
	}

	@Test
	@DisplayName("item 이 배열이 아닌 객체 하나여도 읽는다")
	void singleObjectItem() {
		respond(ok("{\"item\":{\"title\":\"가게\"}}", 1));

		assertThat(search()).containsExactly(new StoreTourPlace("가게", ""));
	}

	@ParameterizedTest
	@ValueSource(strings = {
		"{\"response\":{\"header\":{\"resultCode\":\"22\"},\"body\":{\"items\":\"\",\"totalCount\":0}}}",
		"{\"resultCode\":\"10\",\"resultMsg\":\"INVALID_REQUEST_PARAMETER_ERROR\"}",
		"{\"response\":{\"header\":{\"resultCode\":\"0000\"}}}",
		"<OpenAPI_ServiceResponse><cmmMsgHeader/></OpenAPI_ServiceResponse>"
	})
	@DisplayName("정상이 아닌 응답은 예외다(\"없음\"으로 굳지 않게)")
	void invalidResponse(String body) {
		respond(body);

		assertThatThrownBy(this::search).isInstanceOf(RuntimeException.class);
	}

	@Test
	@DisplayName("서버 오류는 예외로 알린다(재시도 없음)")
	void serverError() {
		server.expect(requestTo(Matchers.startsWith(URL))).andRespond(withServerError());

		assertThatThrownBy(this::search).isInstanceOf(RestClientException.class);
		server.verify();
	}
}
