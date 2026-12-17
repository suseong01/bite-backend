package com.suseong01.bite.domain.review.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.suseong01.bite.domain.review.dto.ReviewPhotoUploadResponse;
import com.suseong01.bite.domain.review.service.ReviewPhotoService;
import com.suseong01.bite.global.exception.GlobalExceptionHandler;
import com.suseong01.bite.global.security.LoginMember;

/**
 * API-REVIEW-001 경로·multipart 수신·응답 JSON. 보안 필터 없이 컨트롤러만 확인한다.
 */
class ReviewPhotoControllerTest {

	private ReviewPhotoService service;
	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		service = mock(ReviewPhotoService.class);
		SecurityContextHolder.getContext()
			.setAuthentication(new UsernamePasswordAuthenticationToken(new LoginMember(7L, "USER"), null, List.of()));
		mockMvc = MockMvcBuilders.standaloneSetup(new ReviewPhotoController(service))
			.setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
			.setControllerAdvice(new GlobalExceptionHandler())
			.build();
	}

	@AfterEach
	void tearDown() {
		SecurityContextHolder.clearContext();
	}

	@Test
	@DisplayName("multipart 로 storeId·files 를 받아 업로드 결과를 ApiResponse 로 준다")
	void uploadReturnsItems() throws Exception {
		ReviewPhotoUploadResponse response = new ReviewPhotoUploadResponse(List.of(
			new ReviewPhotoUploadResponse.Item(7001L, "https://cdn.bite.example/reviews/2026/12/a.jpg", true,
				OffsetDateTime.of(2026, 12, 6, 12, 31, 0, 0, ZoneOffset.of("+09:00"))),
			new ReviewPhotoUploadResponse.Item(7002L, "https://cdn.bite.example/reviews/2026/12/b.png", false, null)));
		when(service.upload(anyLong(), eq(1024L), any())).thenReturn(response);

		MockMultipartFile f1 = new MockMultipartFile("files", "a.jpg", "image/jpeg", new byte[] {1});
		MockMultipartFile f2 = new MockMultipartFile("files", "b.png", "image/png", new byte[] {2});

		mockMvc.perform(multipart("/api/review-photos").file(f1).file(f2).param("storeId", "1024"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.success").value(true))
			.andExpect(jsonPath("$.data.items[0].photoId").value(7001))
			.andExpect(jsonPath("$.data.items[0].url").value("https://cdn.bite.example/reviews/2026/12/a.jpg"))
			.andExpect(jsonPath("$.data.items[0].geoVerified").value(true))
			.andExpect(jsonPath("$.data.items[0].takenAt").value(Matchers.endsWith("+09:00")))
			.andExpect(jsonPath("$.data.items[1].geoVerified").value(false))
			.andExpect(jsonPath("$.data.items[1].takenAt").value(Matchers.nullValue()));
	}

	@Test
	@DisplayName("storeId 가 없으면 INVALID_INPUT")
	void missingStoreId() throws Exception {
		MockMultipartFile f1 = new MockMultipartFile("files", "a.jpg", "image/jpeg", new byte[] {1});

		mockMvc.perform(multipart("/api/review-photos").file(f1))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("INVALID_INPUT"));
	}
}
