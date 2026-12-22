package com.suseong01.bite.domain.review.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.suseong01.bite.domain.common.facade.CommonFacade;
import com.suseong01.bite.domain.common.facade.CommonStorageFacade;
import com.suseong01.bite.domain.review.dto.ReviewMapArea;
import com.suseong01.bite.domain.review.dto.ReviewMapCluster;
import com.suseong01.bite.domain.review.dto.ReviewMapPinRow;
import com.suseong01.bite.domain.review.dto.ReviewMapPins;
import com.suseong01.bite.domain.review.dto.ReviewMapStoreRow;
import com.suseong01.bite.domain.review.mapper.ReviewMapMapper;
import com.suseong01.bite.global.exception.BusinessException;

/**
 * 내 리뷰 지도의 묶음 계산·입력 검증·잘림. FUNC-MYP-006·008·010
 */
class ReviewMapServiceTest {

	private ReviewMapMapper mapMapper;
	private ReviewMapService service;

	@BeforeEach
	void setUp() {
		mapMapper = mock(ReviewMapMapper.class);
		CommonFacade commonFacade = mock(CommonFacade.class);
		when(commonFacade.isSubRegion(10)).thenReturn(true);
		service = new ReviewMapService(mapMapper, commonFacade, mock(CommonStorageFacade.class),
			Clock.fixed(Instant.parse("2026-12-22T00:00:00Z"), ZoneId.of("Asia/Seoul")));
	}

	private static ReviewMapStoreRow row(int region, long store, String lat, String rating) {
		return new ReviewMapStoreRow(region, "지역" + region, store, "가게", new BigDecimal(lat),
			new BigDecimal("127.0"), new BigDecimal(rating));
	}

	@Test
	@DisplayName("묶음은 가게 수 내림차순(같으면 regionId 오름차순)이고 평균을 반올림한다 (AC-MYP-010-02)")
	void clusters() {
		when(mapMapper.findStores(any())).thenReturn(List.of(row(20, 4, "35.0", "5.0"), row(30, 3, "37.0", "4.5"),
			row(30, 2, "37.0000001", "4.5"), row(30, 1, "37.0", "4.0"), row(10, 5, "36.0", "3.0")));

		List<ReviewMapCluster> clusters = service.clusters(7L, null, null);

		assertThat(clusters).extracting(ReviewMapCluster::regionId).containsExactly(30, 10, 20);
		assertThat(clusters.get(0).storeCount()).isEqualTo(3);
		assertThat(clusters.get(0).avgRating()).hasToString("4.33");
		assertThat(clusters.get(0).lat()).hasToString("37.0000000");
		assertThat(clusters.get(0).stores()).extracting(ReviewMapCluster.Store::storeId).containsExactly(3L, 2L, 1L);
	}

	@Test
	@DisplayName("500개를 넘으면 500개와 truncated=true, 미리보기는 50자에 말줄임 (AC-MYP-006-05)")
	void truncatedAndPreview() {
		ReviewMapPinRow pin = new ReviewMapPinRow(1L, 2L, "가게", BigDecimal.ONE, BigDecimal.ONE, 3, null,
			BigDecimal.ONE, LocalDateTime.of(2026, 1, 1, 9, 0), null, "😀".repeat(51));
		when(mapMapper.findPins(any(), any(), anyInt())).thenReturn(Collections.nCopies(501, pin));

		ReviewMapPins pins = service.pins(7L, new ReviewMapArea(10, null, null, null, null), 2026, null);

		assertThat(pins.items()).hasSize(500);
		assertThat(pins.truncated()).isTrue();
		assertThat(pins.items().get(0).contentPreview()).isEqualTo("😀".repeat(50) + "…");
	}

	private static ReviewMapArea area(Integer region, String... bounds) {
		BigDecimal[] v = new BigDecimal[4];
		for (int i = 0; i < bounds.length; i++) {
			v[i] = new BigDecimal(bounds[i]);
		}
		return new ReviewMapArea(region, v[0], v[1], v[2], v[3]);
	}

	@Test
	@DisplayName("범위·지역·연도·카테고리 오류는 INVALID_INPUT 이다 (AC-MYP-006-03)")
	void invalidInput() {
		List<ReviewMapArea> invalid = List.of(area(null), area(10, "33", "124", "39", "132"), area(10, "33"),
			area(null, "33", "124", "39"), area(null, "39", "124", "33", "132"), area(null, "33", "132", "39", "132"),
			area(null, "-91", "124", "39", "132"), area(null, "33", "124", "39", "181"), area(1));
		for (ReviewMapArea a : invalid) {
			assertInvalid(() -> service.pins(7L, a, null, null));
		}
		assertInvalid(() -> service.clusters(7L, 1999, null));
		assertInvalid(() -> service.clusters(7L, 2027, null));
		assertInvalid(() -> service.clusters(7L, null, 99));
		assertInvalid(() -> service.summary(7L, null, null, 1));
	}

	private void assertInvalid(Runnable action) {
		assertThatThrownBy(action::run).isInstanceOfSatisfying(BusinessException.class,
			e -> assertThat(e.getErrorCode().name()).isEqualTo("INVALID_INPUT"));
	}
}
