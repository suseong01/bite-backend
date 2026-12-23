package com.suseong01.bite.domain.store.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClientException;

import com.suseong01.bite.domain.store.dto.StoreDetailRow;
import com.suseong01.bite.domain.store.dto.StoreKakaoMatchStatus;
import com.suseong01.bite.domain.store.dto.StoreKakaoPlace;
import com.suseong01.bite.domain.store.mapper.StoreDetailMapper;

/** FUNC-STORE-012 매칭 판정과 저장. AC-STORE-012-01~03 */
class StoreKakaoMatchServiceTest {

	private static final long STORE_ID = 1L;
	private static final String URL = "https://place.map.kakao.com/100";
	private static final BigDecimal LAT = new BigDecimal("37.5563120");
	private static final BigDecimal LNG = new BigDecimal("126.9236410");

	private StoreKakaoLocalClient client;
	private StoreDetailMapper mapper;
	private StoreKakaoMatchService service;

	@BeforeEach
	void setUp() {
		client = mock(StoreKakaoLocalClient.class);
		mapper = mock(StoreDetailMapper.class);
		service = service("test-key");
		when(mapper.updateKakaoMatch(any(), any(), any(), any())).thenReturn(1);
	}

	private StoreKakaoMatchService service(String key) {
		return new StoreKakaoMatchService(client,
			new StoreKakaoProperties(key, "https://api.test", Duration.ofSeconds(1), Duration.ofSeconds(2), 200),
			mapper);
	}

	private StoreDetailRow.StoreDetailRowBuilder store() {
		return StoreDetailRow.builder().storeId(STORE_ID).name("멘야하나비 홍대점").lat(LAT).lng(LNG)
			.roadAddress("서울특별시 마포구 와우산로 10, 1층 (서교동)").jibunAddress("서울특별시 마포구 서교동 20-1");
	}

	private StoreKakaoPlace place(String id, String name, String road) {
		return new StoreKakaoPlace(id, name, "", road);
	}

	private void found(StoreKakaoPlace... places) {
		when(client.search("멘야하나비 홍대점", LAT, LNG)).thenReturn(List.of(places));
	}

	@Test
	@DisplayName("이름과 주소가 같은 장소가 하나면 MATCHED 로 저장하고 링크를 준다")
	void matched() {
		found(place("100", "멘야하나비 홍대점", "서울 마포구 와우산로 10"),
			place("200", "다른가게", "서울 마포구 와우산로 10"));

		assertThat(service.match(store().build())).isEqualTo(URL);
		verify(mapper).updateKakaoMatch(STORE_ID, StoreKakaoMatchStatus.MATCHED, "100", URL);
	}

	@Test
	@DisplayName("카카오에만 지점명이 붙어도 주소가 같으면 일치로 본다")
	void matchedWithBranchName() {
		found(place("100", "멘야하나비 홍대점 서교점", "서울 마포구 와우산로 10"));

		assertThat(service.match(store().build())).isEqualTo(URL);
	}

	@Test
	@DisplayName("도로명이 달라도 지번이 같으면 일치로 본다")
	void matchedByJibun() {
		found(new StoreKakaoPlace("100", "멘야하나비 홍대점", "서울 마포구 서교동 20-1", ""));

		assertThat(service.match(store().build())).isEqualTo(URL);
	}

	@Test
	@DisplayName("이름이나 주소가 다르면 NONE 이다")
	void noCandidate() {
		found(place("100", "멘야하나비 홍대점", "서울 마포구 와우산로 11"));

		assertThat(service.match(store().build())).isNull();
		verify(mapper).updateKakaoMatch(STORE_ID, StoreKakaoMatchStatus.NONE, null, null);
	}

	@Test
	@DisplayName("후보가 여러 개면 NONE 이다 (AC-012-02)")
	void manyCandidates() {
		found(place("100", "멘야하나비 홍대점", "서울 마포구 와우산로 10"),
			place("101", "멘야하나비홍대", "서울 마포구 와우산로 10"));

		assertThat(service.match(store().build())).isNull();
		verify(mapper).updateKakaoMatch(STORE_ID, StoreKakaoMatchStatus.NONE, null, null);
	}

	@Test
	@DisplayName("카카오 오류면 저장하지 않아 PENDING 이 유지된다 (AC-012-03)")
	void apiError() {
		when(client.search(any(), any(), any())).thenThrow(new RestClientException("timeout"));

		assertThat(service.match(store().build())).isNull();
		verifyNoInteractions(mapper);
	}

	@Test
	@DisplayName("키가 없으면 아무것도 하지 않는다")
	void noKey() {
		assertThat(service("").match(store().build())).isNull();
		verifyNoInteractions(client, mapper);
	}

	@Test
	@DisplayName("좌표가 없으면 시·군·구와 이름으로 찾는다")
	void withoutCoordinates() {
		when(client.search("서울 마포구 멘야하나비 홍대점", null, null))
			.thenReturn(List.of(place("100", "멘야하나비 홍대점", "서울 마포구 와우산로 10")));

		assertThat(service.match(store().lat(null).lng(null).build())).isEqualTo(URL);
	}

	@Test
	@DisplayName("비교할 주소가 없으면 호출 없이 NONE 이다")
	void noAddress() {
		assertThat(service.match(store().roadAddress(null).jibunAddress(null).build())).isNull();
		verifyNoInteractions(client);
		verify(mapper).updateKakaoMatch(STORE_ID, StoreKakaoMatchStatus.NONE, null, null);
	}
}
