package com.suseong01.bite.domain.store.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.OffsetDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.suseong01.bite.domain.store.dto.StorePhotoResponse;
import com.suseong01.bite.domain.store.exception.StoreErrorCode;
import com.suseong01.bite.domain.store.service.StorePhotoService;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.GlobalErrorCode;
import com.suseong01.bite.global.exception.GlobalExceptionHandler;
import com.suseong01.bite.global.response.PageResponse;

/**
 * API-STORE-006 경로·쿼리 파라미터·응답 JSON·에러 응답. 보안 필터 없이 컨트롤러만 확인한다.
 */
class StorePhotoControllerTest {

	private StorePhotoService photoService;
	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		photoService = mock(StorePhotoService.class);
		mockMvc = MockMvcBuilders.standaloneSetup(new StorePhotoController(photoService))
			.setControllerAdvice(new GlobalExceptionHandler())
			.build();
	}

	private PageResponse<StorePhotoResponse> onePage() {
		StorePhotoResponse photo = new StorePhotoResponse(301L, "https://cdn.bite.example/reviews/880/1.webp", 880L,
			1, OffsetDateTime.parse("2026-12-06T16:10:02+09:00"));
		return PageResponse.of(List.of(photo), 0, 20, 84);
	}

	

	@Test
	@DisplayName("사진 목록: 파라미터를 안 보내면 null 로 서비스에 넘기고 응답 필드가 명세대로 나온다")
	void photosDefaults() throws Exception {
		when(photoService.list(eq(1024L), any(), any())).thenReturn(onePage());

		mockMvc.perform(get("/api/stores/1024/photos"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.success").value(true))
			.andExpect(jsonPath("$.data.items[0].photoId").value(301))
			.andExpect(jsonPath("$.data.items[0].url").value("https://cdn.bite.example/reviews/880/1.webp"))
			.andExpect(jsonPath("$.data.items[0].reviewId").value(880))
			.andExpect(jsonPath("$.data.items[0].sortOrder").value(1))
			.andExpect(jsonPath("$.data.items[0].createdAt").value("2026-12-06T16:10:02+09:00"))
			.andExpect(jsonPath("$.data.page").value(0))
			.andExpect(jsonPath("$.data.size").value(20))
			.andExpect(jsonPath("$.data.totalCount").value(84))
			.andExpect(jsonPath("$.data.hasNext").value(true));
		verify(photoService).list(1024L, null, null);
	}

	@Test
	@DisplayName("사진 목록: page·size 를 서비스에 그대로 넘긴다")
	void photosPassesPaging() throws Exception {
		when(photoService.list(1024L, 2, 10)).thenReturn(PageResponse.of(List.of(), 2, 10, 0));

		mockMvc.perform(get("/api/stores/1024/photos").param("page", "2").param("size", "10"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.items").isEmpty())
			.andExpect(jsonPath("$.data.hasNext").value(false));
		verify(photoService).list(1024L, 2, 10);
	}

	@Test
	@DisplayName("사진 목록: STORE_NOT_FOUND 는 404")
	void photosStoreNotFound() throws Exception {
		when(photoService.list(eq(9999L), any(), any()))
			.thenThrow(new BusinessException(StoreErrorCode.STORE_NOT_FOUND));

		mockMvc.perform(get("/api/stores/9999/photos"))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.success").value(false))
			.andExpect(jsonPath("$.code").value("STORE_NOT_FOUND"));
	}

	@Test
	@DisplayName("사진 목록: 서비스의 INVALID_INPUT 은 400")
	void photosInvalidInput() throws Exception {
		when(photoService.list(eq(1024L), any(), any()))
			.thenThrow(new BusinessException(GlobalErrorCode.INVALID_INPUT));

		mockMvc.perform(get("/api/stores/1024/photos").param("size", "51"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("INVALID_INPUT"));
	}

	@Test
	@DisplayName("사진 목록: 숫자가 아닌 storeId·page·size 는 서비스를 부르기 전에 400 INVALID_INPUT")
	void photosNonNumeric() throws Exception {
		mockMvc.perform(get("/api/stores/abc/photos"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("INVALID_INPUT"));
		mockMvc.perform(get("/api/stores/1024/photos").param("page", "x"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("INVALID_INPUT"));
		mockMvc.perform(get("/api/stores/1024/photos").param("size", "x"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("INVALID_INPUT"));
	}
}
