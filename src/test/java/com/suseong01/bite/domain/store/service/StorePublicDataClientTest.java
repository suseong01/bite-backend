package com.suseong01.bite.domain.store.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.time.Duration;
import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.ExpectedCount;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import com.suseong01.bite.domain.store.dto.StorePublicDataPage;
import com.suseong01.bite.domain.store.dto.StoreSyncServiceType;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.GlobalErrorCode;

/**
 * FUNC-STORE-001 공공데이터 API 수신: 요청 조건, 응답 변환, 3회 재시도. 외부 호출 없이 가짜 서버로 검증한다.
 * 응답 구조는 추정값이다.
 */
class StorePublicDataClientTest {

	private static final String GENERAL_URL = "https://api.test/general";
	private static final String PAGE_JSON = """
		{"response":{"header":{"resultCode":"00","resultMsg":"NORMAL"},
		 "body":{"totalCount":3,"items":{"item":[
		   {"MNG_NO":"K1","BPLC_NM":"가","SALS_STTS_CD":"01"},
		   {"MNG_NO":"K2","BPLC_NM":"나","SALS_STTS_CD":"02"}]}}}}
		""";

	private MockRestServiceServer server;
	private StorePublicDataClient client;

	@BeforeEach
	void setUp() {
		RestClient.Builder builder = StorePublicDataClient.newBuilder();
		server = MockRestServiceServer.bindTo(builder).build();
		client = new StorePublicDataClient(builder.build(), properties("KEY+/="));
	}

	private static StorePublicDataProperties properties(String serviceKey) {
		return new StorePublicDataProperties(serviceKey, GENERAL_URL, "https://api.test/rest",
			"https://api.test/bakery", 100, 3, Duration.ZERO);
	}

	@Test
	@DisplayName("마지막 성공 시각이 있으면 변경분 조건을 붙이고, 인증키의 특수문자도 값 그대로 인코딩한다")
	void sendsSinceConditionAndEncodesKey() {
		server.expect(requestTo(org.hamcrest.Matchers.startsWith(GENERAL_URL)))
			// 요청 주소에는 인코딩된 값이 나가고, 서버가 읽을 때 KEY+/= 로 돌아온다(+가 공백으로 읽히지 않게 %2B로 보낸다)
			.andExpect(queryParam("serviceKey", "KEY%2B%2F%3D"))
			.andExpect(queryParam("pageNo", "2"))
			.andExpect(queryParam("numOfRows", "100"))
			.andExpect(queryParam("returnType", "json"))
			.andExpect(queryParam("cond[DAT_UPDT_PNT::GTE]", "20261214020000"))
			.andRespond(withSuccess(PAGE_JSON, MediaType.APPLICATION_JSON));

		client.fetchPage(StoreSyncServiceType.GENERAL_RESTAURANT, 2, LocalDateTime.of(2026, 12, 14, 2, 0));

		server.verify();
	}

	@Test
	@DisplayName("마지막 성공 시각이 없으면(최초 적재) 변경분 조건 없이 전체를 요청한다")
	void firstLoadHasNoSinceCondition() {
		server.expect(requestTo(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("cond"))))
			.andRespond(withSuccess(PAGE_JSON, MediaType.APPLICATION_JSON));

		client.fetchPage(StoreSyncServiceType.GENERAL_RESTAURANT, 1, null);

		server.verify();
	}

	@Test
	@DisplayName("응답의 가게 목록과 전체 건수를 행으로 바꿔 돌려준다")
	void parsesPage() {
		server.expect(requestTo(org.hamcrest.Matchers.startsWith(GENERAL_URL)))
			.andRespond(withSuccess(PAGE_JSON, MediaType.APPLICATION_JSON));

		StorePublicDataPage page = client.fetchPage(StoreSyncServiceType.GENERAL_RESTAURANT, 1, null);

		assertThat(page.totalCount()).isEqualTo(3);
		assertThat(page.rows()).extracting("sourceKey").containsExactly("K1", "K2");
		assertThat(page.rows().get(1).statusCode()).isEqualTo("02");
	}

	@Test
	@DisplayName("업종마다 자기 서비스 주소로 요청한다")
	void usesUrlPerServiceType() {
		server.expect(requestTo(org.hamcrest.Matchers.startsWith("https://api.test/bakery")))
			.andRespond(withSuccess(PAGE_JSON, MediaType.APPLICATION_JSON));

		StorePublicDataPage page = client.fetchPage(StoreSyncServiceType.BAKERY, 1, null);

		assertThat(page.rows()).allSatisfy(r -> assertThat(r.serviceType()).isEqualTo(StoreSyncServiceType.BAKERY));
	}

	@Test
	@DisplayName("결과가 비어 있으면 빈 행 목록과 0건을 돌려준다")
	void emptyResult() {
		server.expect(requestTo(org.hamcrest.Matchers.startsWith(GENERAL_URL)))
			.andRespond(withSuccess("{\"response\":{\"header\":{\"resultCode\":\"00\"},\"body\":{\"totalCount\":0}}}",
				MediaType.APPLICATION_JSON));

		StorePublicDataPage page = client.fetchPage(StoreSyncServiceType.GENERAL_RESTAURANT, 1, null);

		assertThat(page.rows()).isEmpty();
		assertThat(page.totalCount()).isZero();
	}

	@Test
	@DisplayName("두 번 실패해도 세 번째에 성공하면 결과를 돌려준다(3회 재시도)")
	void succeedsOnThirdAttempt() {
		server.expect(ExpectedCount.times(2), requestTo(org.hamcrest.Matchers.startsWith(GENERAL_URL)))
			.andRespond(withServerError());
		server.expect(requestTo(org.hamcrest.Matchers.startsWith(GENERAL_URL)))
			.andRespond(withSuccess(PAGE_JSON, MediaType.APPLICATION_JSON));

		StorePublicDataPage page = client.fetchPage(StoreSyncServiceType.GENERAL_RESTAURANT, 1, null);

		assertThat(page.rows()).hasSize(2);
		server.verify();
	}

	@Test
	@DisplayName("세 번 모두 실패하면 EXTERNAL_API_ERROR로 알린다")
	void failsAfterThreeAttempts() {
		server.expect(ExpectedCount.times(3), requestTo(org.hamcrest.Matchers.startsWith(GENERAL_URL)))
			.andRespond(withServerError());

		assertThatThrownBy(() -> client.fetchPage(StoreSyncServiceType.GENERAL_RESTAURANT, 1, null))
			.isInstanceOfSatisfying(BusinessException.class,
				e -> assertThat(e.getErrorCode()).isEqualTo(GlobalErrorCode.EXTERNAL_API_ERROR));
		server.verify();
	}

	@Test
	@DisplayName("결과 코드가 정상이 아닌 응답도 실패로 보고 재시도한다")
	void errorResultCodeIsRetried() {
		server.expect(ExpectedCount.times(3), requestTo(org.hamcrest.Matchers.startsWith(GENERAL_URL)))
			.andRespond(withSuccess("{\"response\":{\"header\":{\"resultCode\":\"30\"}}}", MediaType.APPLICATION_JSON));

		assertThatThrownBy(() -> client.fetchPage(StoreSyncServiceType.GENERAL_RESTAURANT, 1, null))
			.isInstanceOf(BusinessException.class);
		server.verify();
	}

	@Test
	@DisplayName("JSON이 아닌 응답도 실패로 보고 재시도한다")
	void invalidBodyIsRetried() {
		server.expect(ExpectedCount.times(3), requestTo(org.hamcrest.Matchers.startsWith(GENERAL_URL)))
			.andRespond(withSuccess("<html>error</html>", MediaType.TEXT_HTML));

		assertThatThrownBy(() -> client.fetchPage(StoreSyncServiceType.GENERAL_RESTAURANT, 1, null))
			.isInstanceOf(BusinessException.class);
		server.verify();
	}

	@Test
	@DisplayName("인증키가 없으면 요청하지 않고 EXTERNAL_API_ERROR로 알린다")
	void missingServiceKey() {
		StorePublicDataClient noKey = new StorePublicDataClient(StorePublicDataClient.newBuilder().build(),
			properties(" "));

		assertThatThrownBy(() -> noKey.fetchPage(StoreSyncServiceType.GENERAL_RESTAURANT, 1, null))
			.isInstanceOfSatisfying(BusinessException.class,
				e -> assertThat(e.getErrorCode()).isEqualTo(GlobalErrorCode.EXTERNAL_API_ERROR));
	}
}
