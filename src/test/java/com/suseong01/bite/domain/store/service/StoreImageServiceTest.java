package com.suseong01.bite.domain.store.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClientException;

import com.suseong01.bite.domain.store.dto.StoreDetailRow;
import com.suseong01.bite.domain.store.dto.StoreStatus;
import com.suseong01.bite.domain.store.dto.StoreTourPlace;
import com.suseong01.bite.domain.store.mapper.StoreDetailMapper;

/** FUNC-STORE-008 가게 대표사진: 조회 조건, 이름 매칭, 저장. */
class StoreImageServiceTest {

	private static final long STORE_ID = 1024L;
	private static final String IMAGE = "https://img.test/1.jpg";
	private static final BigDecimal LAT = new BigDecimal("37.5563120");
	private static final BigDecimal LNG = new BigDecimal("126.9236410");

	private StoreTourApiClient client;
	private StoreDetailMapper mapper;
	private StoreImageService service;

	@BeforeEach
	void setUp() {
		client = mock(StoreTourApiClient.class);
		mapper = mock(StoreDetailMapper.class);
		service = serviceWithKey("test-key");
	}

	private StoreImageService serviceWithKey(String key) {
		return new StoreImageService(client, new StoreTourApiProperties(key, "https://api.test",
			Duration.ofSeconds(1), Duration.ofSeconds(2), 50, Duration.ofSeconds(2), 700), mapper);
	}

	private StoreDetailRow.StoreDetailRowBuilder store() {
		return StoreDetailRow.builder().storeId(STORE_ID).name("멘야 하나비").status(StoreStatus.OPEN).lat(LAT)
			.lng(LNG);
	}

	private void nearby(StoreTourPlace... places) {
		when(client.search(LAT, LNG)).thenReturn(List.of(places));
	}

	@Test
	@DisplayName("이름이 같은 곳의 사진을 https 로 바꿔 저장하고 돌려준다")
	void savesMatchedImage() {
		nearby(new StoreTourPlace("멘야하나비", "http://img.test/1.jpg"));

		assertThat(service.find(store().build())).isEqualTo(IMAGE);
		verify(mapper).updateImage(STORE_ID, IMAGE);
	}

	@Test
	@DisplayName("이름이 포함 관계여도 같은 가게로 본다")
	void matchesContainedName() {
		nearby(new StoreTourPlace("멘야하나비 홍대점", IMAGE));

		assertThat(service.find(store().build())).isEqualTo(IMAGE);
	}

	@Test
	@DisplayName("이름이 같은 곳이 있으면 더 가까운 포함 관계 업소의 사진은 쓰지 않는다")
	void exactNameWins() {
		nearby(new StoreTourPlace("멘야하나비 별관", "https://img.test/other.jpg"),
			new StoreTourPlace("멘야하나비", ""));

		assertThat(service.find(store().build())).isNull();
		verify(mapper).updateImage(STORE_ID, null);
	}

	@Test
	@DisplayName("포함 관계는 짧은 쪽이 2글자 이상이어야 한다")
	void tooShortNameIsNotContained() {
		nearby(new StoreTourPlace("멘", IMAGE));

		assertThat(service.find(store().build())).isNull();
	}

	@Test
	@DisplayName("맞는 곳이 없으면 null 을 저장해 다시 부르지 않게 한다")
	void savesNotFound() {
		nearby(new StoreTourPlace("다른집", IMAGE));

		assertThat(service.find(store().build())).isNull();
		verify(mapper).updateImage(STORE_ID, null);
	}

	@Test
	@DisplayName("호출에 실패하면 아무것도 저장하지 않는다")
	void failureIsNotSaved() {
		when(client.search(LAT, LNG)).thenThrow(new RestClientException("timeout"));

		assertThat(service.find(store().build())).isNull();
		verify(mapper, never()).updateImage(any(), any());
	}

	@Test
	@DisplayName("저장된 사진이 있으면 그 값을 쓰고 호출하지 않는다")
	void usesStoredImage() {
		assertThat(service.find(store().imageUrl(IMAGE).imageCheckedAt(LocalDateTime.now()).build()))
			.isEqualTo(IMAGE);
		verify(client, never()).search(any(), any());
	}

	@Test
	@DisplayName("이미 조회한 가게, 폐업 가게, 좌표 없는 가게, 키 없음은 호출도 저장도 하지 않는다")
	void skips() {
		assertThat(service.find(store().imageCheckedAt(LocalDateTime.now()).build())).isNull();
		assertThat(service.find(store().status(StoreStatus.CLOSED).build())).isNull();
		assertThat(service.find(store().lat(null).build())).isNull();
		assertThat(service.find(store().lng(null).build())).isNull();
		assertThat(serviceWithKey("").find(store().build())).isNull();

		verify(client, never()).search(any(), any());
		verify(mapper, never()).updateImage(any(), any());
	}
}
