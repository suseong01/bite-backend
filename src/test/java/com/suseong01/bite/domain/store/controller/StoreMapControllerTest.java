package com.suseong01.bite.domain.store.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.suseong01.bite.domain.store.dto.StoreBadgesResponse;
import com.suseong01.bite.domain.store.dto.StoreMapResponse;
import com.suseong01.bite.domain.store.dto.StoreNearbyResponse;
import com.suseong01.bite.domain.store.dto.StoreStatus;
import com.suseong01.bite.domain.store.service.StoreMapService;
import com.suseong01.bite.domain.store.service.StoreNearbyService;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.GlobalErrorCode;
import com.suseong01.bite.global.exception.GlobalExceptionHandler;
import com.suseong01.bite.global.response.PageResponse;

/**
 * API-STORE-003, API-STORE-004 경로·쿼리 파라미터·응답 JSON·에러 응답. 보안 필터 없이 컨트롤러만 확인한다.
 */
class StoreMapControllerTest {

	private StoreMapService mapService;
	private StoreNearbyService nearbyService;
	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		mapService = mock(StoreMapService.class);
		nearbyService = mock(StoreNearbyService.class);
		mockMvc = MockMvcBuilders.standaloneSetup(new StoreMapController(mapService, nearbyService))
			.setControllerAdvice(new GlobalExceptionHandler())
			.build();
	}

	@Test
	@DisplayName("지도 범위: 파라미터를 서비스에 넘기고 값이 없는 필드는 null 로 보낸다")
	void map() throws Exception {
		when(mapService.findInBounds(any(), any(), any(), any(), any(), any()))
			.thenReturn(new StoreMapResponse(List.of(new StoreMapResponse.Item(1024L, "멘야하나비 홍대점",
				new BigDecimal("37.5563120"), new BigDecimal("126.9236410"), 3, null, true)), false));

		mockMvc.perform(get("/api/stores/map?swLat=37.5&swLng=126.9&neLat=37.6&neLng=127.0&limit=100"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.success").value(true))
			.andExpect(jsonPath("$.data.truncated").value(false))
			.andExpect(jsonPath("$.data.items[0].storeId").value(1024))
			.andExpect(jsonPath("$.data.items[0].lat").value(37.556312))
			.andExpect(jsonPath("$.data.items[0].categoryId").value(3))
			.andExpect(jsonPath("$.data.items[0].weightedScore").hasJsonPath())
			.andExpect(jsonPath("$.data.items[0].rankBadge").value(true));

		verify(mapService).findInBounds(eq(new BigDecimal("37.5")), eq(new BigDecimal("126.9")),
			eq(new BigDecimal("37.6")), eq(new BigDecimal("127.0")), isNull(), eq(100));
	}

	@Test
	@DisplayName("내 주변: 가게 카드 필드를 펼쳐 distanceM 과 함께 보낸다")
	void nearby() throws Exception {
		StoreNearbyResponse item = new StoreNearbyResponse(1024L, "멘야하나비 홍대점", "일식", "라멘", "마포구",
			"홍대", "서울 마포구 와우산로 00", null, null, new BigDecimal("4.312"), 57, StoreStatus.OPEN,
			new StoreBadgesResponse(null, List.of(), List.of()), 180);
		when(nearbyService.findNearby(any(), any(), any(), any(), any(), any()))
			.thenReturn(PageResponse.of(List.of(item), 0, 20, 31));

		mockMvc.perform(get("/api/stores/nearby?lat=37.55&lng=126.92&radius=500"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.items[0].storeId").value(1024))
			.andExpect(jsonPath("$.data.items[0].categoryName").value("일식"))
			.andExpect(jsonPath("$.data.items[0].distanceM").value(180))
			.andExpect(jsonPath("$.data.items[0].badges.bite100").isArray())
			.andExpect(jsonPath("$.data.totalCount").value(31))
			.andExpect(jsonPath("$.data.hasNext").value(true));

		verify(nearbyService).findNearby(eq(new BigDecimal("37.55")), eq(new BigDecimal("126.92")), eq(500),
			isNull(), isNull(), isNull());
	}

	@Test
	@DisplayName("숫자가 아닌 좌표는 INVALID_INPUT")
	void notANumber() throws Exception {
		mockMvc.perform(get("/api/stores/nearby?lat=NaN&lng=126.92&radius=500"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("INVALID_INPUT"));
	}

	@Test
	@DisplayName("서비스의 입력 오류는 400 INVALID_INPUT")
	void invalidInput() throws Exception {
		when(mapService.findInBounds(any(), any(), any(), any(), any(), any()))
			.thenThrow(new BusinessException(GlobalErrorCode.INVALID_INPUT));

		mockMvc.perform(get("/api/stores/map"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.success").value(false))
			.andExpect(jsonPath("$.code").value("INVALID_INPUT"));
	}
}
