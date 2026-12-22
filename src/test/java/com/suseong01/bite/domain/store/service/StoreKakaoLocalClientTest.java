package com.suseong01.bite.domain.store.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.math.BigDecimal;
import java.time.Duration;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import com.suseong01.bite.domain.store.dto.StoreKakaoPlace;

/** FUNC-STORE-012 카카오 키워드 검색 요청·응답. 가짜 서버로 검증한다. */
class StoreKakaoLocalClientTest {

	private static final String URL = "https://api.test/keyword.json";

	private MockRestServiceServer server;
	private StoreKakaoLocalClient client;

	@BeforeEach
	void setUp() {
		RestClient.Builder builder = StoreKakaoLocalClient.newBuilder();
		server = MockRestServiceServer.bindTo(builder).build();
		client = new StoreKakaoLocalClient(builder.build(),
			new StoreKakaoProperties("test-key", URL, Duration.ofSeconds(1), Duration.ofSeconds(2), 200));
	}

	@Test
	@DisplayName("좌표가 있으면 주변 검색 조건과 인증 헤더를 보내고 결과를 읽는다")
	void searchesNearStore() {
		server.expect(requestTo(Matchers.startsWith(URL)))
			.andExpect(header("Authorization", "KakaoAK test-key"))
			.andExpect(queryParam("query", "A%26B"))
			.andExpect(queryParam("x", "126.9236410"))
			.andExpect(queryParam("y", "37.5563120"))
			.andExpect(queryParam("radius", "200"))
			.andExpect(queryParam("size", "15"))
			.andRespond(withSuccess("""
				{"documents":[{"id":"1","place_name":"A&B","address_name":"서울 마포구 서교동 1",
				 "road_address_name":"서울 마포구 와우산로 1"}]}
				""", MediaType.APPLICATION_JSON));

		assertThat(client.search("A&B", new BigDecimal("37.5563120"), new BigDecimal("126.9236410")))
			.containsExactly(new StoreKakaoPlace("1", "A&B", "서울 마포구 서교동 1", "서울 마포구 와우산로 1"));
		server.verify();
	}

	@Test
	@DisplayName("좌표가 없으면 좌표 조건을 붙이지 않는다")
	void searchesWithoutCoordinates() {
		server.expect(requestTo(Matchers.not(Matchers.containsString("radius"))))
			.andRespond(withSuccess("{\"documents\":[]}", MediaType.APPLICATION_JSON));

		assertThat(client.search("가게", null, null)).isEmpty();
		server.verify();
	}

	@Test
	@DisplayName("서버 오류는 예외로 알린다(재시도 없음)")
	void serverError() {
		server.expect(requestTo(Matchers.startsWith(URL))).andRespond(withServerError());

		assertThatThrownBy(() -> client.search("가게", null, null)).isInstanceOf(RestClientException.class);
		server.verify();
	}

	@Test
	@DisplayName("documents 가 없는 응답은 예외다(NONE 으로 굳지 않게)")
	void invalidResponse() {
		server.expect(requestTo(Matchers.startsWith(URL)))
			.andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

		assertThatThrownBy(() -> client.search("가게", null, null)).isInstanceOf(IllegalStateException.class);
	}
}
