package com.suseong01.bite.domain.review.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.suseong01.bite.domain.review.dto.LocationVerifiedBy;
import com.suseong01.bite.domain.review.dto.ReviewCreateRequest;
import com.suseong01.bite.domain.review.dto.ReviewCreateResponse;
import com.suseong01.bite.domain.review.dto.ReviewDetailResponse;
import com.suseong01.bite.domain.review.dto.ReviewStatus;
import com.suseong01.bite.domain.review.dto.ReviewUpdateRequest;
import com.suseong01.bite.domain.review.exception.ReviewErrorCode;
import com.suseong01.bite.domain.review.service.ReviewCreateService;
import com.suseong01.bite.domain.review.service.ReviewDeleteService;
import com.suseong01.bite.domain.review.service.ReviewDetailService;
import com.suseong01.bite.domain.review.service.ReviewUpdateService;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.GlobalErrorCode;
import com.suseong01.bite.global.exception.GlobalExceptionHandler;
import com.suseong01.bite.global.security.LoginMember;

/**
 * API-REVIEW-002, API-REVIEW-004, API-REVIEW-005, API-REVIEW-006 경로·JSON 수신·응답 JSON·에러 응답. 보안 필터 없이 컨트롤러만 확인한다.
 */
class ReviewControllerTest {

	private static final String URL = "/api/stores/1024/reviews";
	private static final String VALID_BODY = """
		{
		  "rating": 4.3,
		  "content": "국물이 진하고 면이 쫄깃했다",
		  "menus": ["시오라멘", "교자"],
		  "specialtyCategoryId": 21,
		  "photoIds": [7001, 7002],
		  "location": { "lat": 37.5563120, "lng": 126.9236410 }
		}
		""";

	private ReviewCreateService service;
	private ReviewDetailService detailService;
	private ReviewUpdateService updateService;
	private ReviewDeleteService deleteService;
	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		service = mock(ReviewCreateService.class);
		detailService = mock(ReviewDetailService.class);
		updateService = mock(ReviewUpdateService.class);
		deleteService = mock(ReviewDeleteService.class);
		SecurityContextHolder.getContext()
			.setAuthentication(new UsernamePasswordAuthenticationToken(new LoginMember(7L, "USER"), null, List.of()));
		mockMvc = MockMvcBuilders.standaloneSetup(new ReviewController(service, detailService, updateService, deleteService))
			.setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
			.setControllerAdvice(new GlobalExceptionHandler())
			.build();
	}

	@AfterEach
	void tearDown() {
		SecurityContextHolder.clearContext();
	}

	private ReviewCreateResponse response() {
		return new ReviewCreateResponse(880L, new BigDecimal("4.3"), "국물이 진하고 면이 쫄깃했다",
			List.of("시오라멘", "교자"),
			List.of(new ReviewCreateResponse.Photo(7001L, "https://cdn.bite.example/reviews/2026/12/a.jpg", 1),
				new ReviewCreateResponse.Photo(7002L, "https://cdn.bite.example/reviews/2026/12/b.png", 2)),
			OffsetDateTime.of(2026, 12, 10, 14, 20, 0, 0, ZoneOffset.of("+09:00")),
			new ReviewCreateResponse.Reviewer(7L, "라멘러버", null, List.of("일식")),
			new ReviewCreateResponse.Store(1024L, "멘야하나비 홍대점"), 21, LocationVerifiedBy.GPS);
	}

	private ResultActions send(String body) throws Exception {
		return mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(body));
	}

	@Test
	@DisplayName("본문을 받아 서비스에 로그인 회원 ID·경로의 storeId 와 함께 넘기고 200 으로 응답한다")
	void createsReview() throws Exception {
		when(service.create(eq(7L), eq(1024L), any())).thenReturn(response());

		send(VALID_BODY)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.success").value(true))
			.andExpect(jsonPath("$.data.reviewId").value(880))
			.andExpect(jsonPath("$.data.rating").value(4.3))
			.andExpect(jsonPath("$.data.menus[1]").value("교자"))
			.andExpect(jsonPath("$.data.photos[0].photoId").value(7001))
			.andExpect(jsonPath("$.data.photos[1].sortOrder").value(2))
			.andExpect(jsonPath("$.data.createdAt").value(Matchers.endsWith("+09:00")))
			.andExpect(jsonPath("$.data.reviewer.nickname").value("라멘러버"))
			.andExpect(jsonPath("$.data.reviewer.profileImageUrl").value(Matchers.nullValue()))
			.andExpect(jsonPath("$.data.reviewer.expertCategories[0]").value("일식"))
			.andExpect(jsonPath("$.data.store.storeId").value(1024))
			.andExpect(jsonPath("$.data.specialtyCategoryId").value(21))
			.andExpect(jsonPath("$.data.locationVerifiedBy").value("GPS"));

		ArgumentCaptor<ReviewCreateRequest> captor = ArgumentCaptor.forClass(ReviewCreateRequest.class);
		verify(service).create(eq(7L), eq(1024L), captor.capture());
		ReviewCreateRequest sent = captor.getValue();
		assertThat(sent.rating()).isEqualByComparingTo("4.3");
		assertThat(sent.menus()).containsExactly("시오라멘", "교자");
		assertThat(sent.photoIds()).containsExactly(7001L, 7002L);
		assertThat(sent.location().lat()).isEqualTo(37.556312);
	}

	@Test
	@DisplayName("사진으로 인증하는 요청(location null, menus 빈 배열)도 받는다")
	void photoVerifiedRequest() throws Exception {
		when(service.create(eq(7L), eq(1024L), any())).thenReturn(response());

		send("""
			{"rating": 4.0, "content": "웨이팅이 있었지만 맛있었다", "menus": [],
			 "specialtyCategoryId": null, "photoIds": [7001], "location": null}
			""").andExpect(status().isOk());

		ArgumentCaptor<ReviewCreateRequest> captor = ArgumentCaptor.forClass(ReviewCreateRequest.class);
		verify(service).create(eq(7L), eq(1024L), captor.capture());
		assertThat(captor.getValue().location()).isNull();
		assertThat(captor.getValue().specialtyCategoryId()).isNull();
	}

	@Test
	@DisplayName("body 의 memberId 는 무시하고 토큰의 회원으로 처리한다")
	void ignoresMemberIdInBody() throws Exception {
		when(service.create(eq(7L), eq(1024L), any())).thenReturn(response());

		send("""
			{"memberId": 999, "rating": 4.0, "content": "맛있다"}
			""").andExpect(status().isOk());

		verify(service).create(eq(7L), eq(1024L), any());
	}

	@Test
	@DisplayName("서비스의 에러 코드를 상태 코드와 함께 그대로 응답한다")
	void mapsBusinessErrors() throws Exception {
		when(service.create(eq(7L), eq(1024L), any()))
			.thenThrow(new BusinessException(ReviewErrorCode.REVIEW_ALREADY_EXISTS));

		send(VALID_BODY)
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.success").value(false))
			.andExpect(jsonPath("$.code").value("REVIEW_ALREADY_EXISTS"));
	}

	@Test
	@DisplayName("위치 인증 실패는 403 LOCATION_NOT_VERIFIED")
	void locationNotVerified() throws Exception {
		when(service.create(eq(7L), eq(1024L), any()))
			.thenThrow(new BusinessException(ReviewErrorCode.LOCATION_NOT_VERIFIED));

		send(VALID_BODY)
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.code").value("LOCATION_NOT_VERIFIED"));
	}

	@Test
	@DisplayName("깨진 JSON·타입이 틀린 값·body 없음은 INVALID_INPUT 이고 서비스를 부르지 않는다")
	void malformedBody() throws Exception {
		send("{ not json").andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_INPUT"));
		send("{\"rating\": \"abc\", \"content\": \"x\"}")
			.andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_INPUT"));
		mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON))
			.andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_INPUT"));

		verify(service, never()).create(any(), any(), any());
	}

	@Test
	@DisplayName("storeId 가 숫자가 아니면 INVALID_INPUT")
	void invalidStoreId() throws Exception {
		mockMvc.perform(post("/api/stores/abc/reviews").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("INVALID_INPUT"));
	}

	private ReviewDetailResponse detail() {
		return new ReviewDetailResponse(880L, new BigDecimal("4.3"), "국물이 진하고 면이 쫄깃했다", List.of("시오라멘"),
			List.of(new ReviewCreateResponse.Photo(7001L, "https://cdn.bite.example/reviews/2026/12/3f2a9c1e.jpg", 1)),
			OffsetDateTime.of(2026, 12, 10, 14, 20, 0, 0, ZoneOffset.of("+09:00")),
			new ReviewCreateResponse.Reviewer(7L, "라멘러버", null, List.of("일식")),
			new ReviewCreateResponse.Store(1024L, "멘야하나비 홍대점"),
			21, "라멘", LocationVerifiedBy.GPS, ReviewStatus.VISIBLE,
			OffsetDateTime.of(2026, 12, 11, 9, 2, 0, 0, ZoneOffset.of("+09:00")),
			null, true, true);
	}

	@Test
	@DisplayName("상세: 비회원도 호출할 수 있고 회원 ID·권한은 null 로 서비스에 넘긴다")
	void detailAnonymous() throws Exception {
		SecurityContextHolder.clearContext();
		when(detailService.get(any(), any(), eq(880L))).thenReturn(detail());

		mockMvc.perform(get("/api/reviews/880"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.success").value(true));

		verify(detailService).get(null, null, 880L);
	}

	@Test
	@DisplayName("상세: 로그인하면 토큰의 회원 ID·권한을 서비스에 넘긴다")
	void detailLoggedIn() throws Exception {
		SecurityContextHolder.getContext().setAuthentication(
			new UsernamePasswordAuthenticationToken(new LoginMember(1L, "ADMIN"), null, List.of()));
		when(detailService.get(any(), any(), eq(880L))).thenReturn(detail());

		mockMvc.perform(get("/api/reviews/880")).andExpect(status().isOk());

		verify(detailService).get(1L, "ADMIN", 880L);
	}

	@Test
	@DisplayName("상세: 리뷰 카드 필드와 상세 필드를 JSON 으로 내려준다")
	void detailResponseShape() throws Exception {
		when(detailService.get(any(), any(), eq(880L))).thenReturn(detail());

		mockMvc.perform(get("/api/reviews/880"))
			.andExpect(jsonPath("$.data.reviewId").value(880))
			.andExpect(jsonPath("$.data.rating").value(4.3))
			.andExpect(jsonPath("$.data.menus[0]").value("시오라멘"))
			.andExpect(jsonPath("$.data.photos[0].photoId").value(7001))
			.andExpect(jsonPath("$.data.photos[0].sortOrder").value(1))
			.andExpect(jsonPath("$.data.createdAt").value(Matchers.endsWith("+09:00")))
			.andExpect(jsonPath("$.data.reviewer.nickname").value("라멘러버"))
			.andExpect(jsonPath("$.data.store.storeId").value(1024))
			.andExpect(jsonPath("$.data.specialtyCategoryId").value(21))
			.andExpect(jsonPath("$.data.specialtyCategoryName").value("라멘"))
			.andExpect(jsonPath("$.data.locationVerifiedBy").value("GPS"))
			.andExpect(jsonPath("$.data.status").value("VISIBLE"))
			.andExpect(jsonPath("$.data.updatedAt").value(Matchers.endsWith("+09:00")))
			.andExpect(jsonPath("$.data.weight").value(Matchers.nullValue()))
			.andExpect(jsonPath("$.data.bookmarked").value(true))
			.andExpect(jsonPath("$.data.mine").value(true));
	}

	@Test
	@DisplayName("상세: 없거나 볼 수 없는 리뷰는 404 REVIEW_NOT_FOUND 로 내려간다")
	void detailNotFound() throws Exception {
		when(detailService.get(any(), any(), eq(999L)))
			.thenThrow(new BusinessException(ReviewErrorCode.REVIEW_NOT_FOUND));

		mockMvc.perform(get("/api/reviews/999"))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.success").value(false))
			.andExpect(jsonPath("$.code").value("REVIEW_NOT_FOUND"));
	}

	@Test
	@DisplayName("상세: reviewId 형식이 틀리면 400 INVALID_INPUT 이고 서비스를 부르지 않는다")
	void detailInvalidPath() throws Exception {
		mockMvc.perform(get("/api/reviews/abc"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("INVALID_INPUT"));

		verify(detailService, never()).get(any(), any(), any());
	}

	@Test
	@DisplayName("삭제: 토큰의 회원 ID 와 reviewId 를 서비스에 넘기고 data 는 null 이다")
	void deleteSuccess() throws Exception {
		mockMvc.perform(delete("/api/reviews/880"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.success").value(true))
			.andExpect(jsonPath("$.data").value(Matchers.nullValue()));

		verify(deleteService).delete(7L, 880L);
	}

	@Test
	@DisplayName("삭제: 없는 리뷰·남의 숨김 리뷰는 404 REVIEW_NOT_FOUND 이다")
	void deleteNotFound() throws Exception {
		org.mockito.Mockito.doThrow(new BusinessException(ReviewErrorCode.REVIEW_NOT_FOUND))
			.when(deleteService).delete(7L, 999L);

		mockMvc.perform(delete("/api/reviews/999"))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value("REVIEW_NOT_FOUND"));
	}

	@Test
	@DisplayName("삭제: 남의 공개 리뷰는 403 FORBIDDEN 이다")
	void deleteForbidden() throws Exception {
		org.mockito.Mockito.doThrow(new BusinessException(GlobalErrorCode.FORBIDDEN))
			.when(deleteService).delete(7L, 881L);

		mockMvc.perform(delete("/api/reviews/881"))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.code").value("FORBIDDEN"));
	}

	@Test
	@DisplayName("삭제: reviewId 형식이 틀리면 400 INVALID_INPUT 이고 서비스를 부르지 않는다")
	void deleteInvalidPath() throws Exception {
		mockMvc.perform(delete("/api/reviews/abc"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("INVALID_INPUT"));

		verify(deleteService, never()).delete(any(), any());
	}

	private static final String UPDATE_BODY = """
		{
		  "rating": 4.5,
		  "content": "두 번째 방문도 만족",
		  "menus": ["시오라멘"],
		  "specialtyCategoryId": 21,
		  "photoIds": [7002, 7001, 7105]
		}
		""";

	@Test
	@DisplayName("수정: 토큰의 회원 ID·경로의 reviewId·본문을 서비스에 넘기고 수정된 상세를 JSON 으로 내려준다")
	void updateSuccess() throws Exception {
		when(updateService.update(eq(7L), eq(880L), any())).thenReturn(detail());

		mockMvc.perform(put("/api/reviews/880").contentType(MediaType.APPLICATION_JSON).content(UPDATE_BODY))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.success").value(true))
			.andExpect(jsonPath("$.data.reviewId").value(880))
			.andExpect(jsonPath("$.data.updatedAt").value(Matchers.endsWith("+09:00")))
			.andExpect(jsonPath("$.data.mine").value(true));

		ArgumentCaptor<ReviewUpdateRequest> captor = ArgumentCaptor.forClass(ReviewUpdateRequest.class);
		verify(updateService).update(eq(7L), eq(880L), captor.capture());
		assertThat(captor.getValue().rating()).isEqualByComparingTo("4.5");
		assertThat(captor.getValue().content()).isEqualTo("두 번째 방문도 만족");
		assertThat(captor.getValue().menus()).containsExactly("시오라멘");
		assertThat(captor.getValue().specialtyCategoryId()).isEqualTo(21);
		assertThat(captor.getValue().photoIds()).containsExactly(7002L, 7001L, 7105L);
	}

	@Test
	@DisplayName("수정: 본문의 memberId·location 같은 모르는 필드는 무시하고 회원 ID 는 토큰에서만 쓴다")
	void updateIgnoresUnknownFields() throws Exception {
		when(updateService.update(eq(7L), eq(880L), any())).thenReturn(detail());

		mockMvc.perform(put("/api/reviews/880").contentType(MediaType.APPLICATION_JSON).content("""
			{ "memberId": 99, "rating": 4.5, "content": "본문", "menus": [], "photoIds": [],
			  "location": { "lat": 37.5, "lng": 126.9 } }
			"""))
			.andExpect(status().isOk());

		verify(updateService).update(eq(7L), eq(880L), any());
	}

	@Test
	@DisplayName("수정: 서비스 에러(INVALID_INPUT·REVIEW_NOT_FOUND·FORBIDDEN·PHOTO_NOT_FOUND·MEMBER_SANCTIONED)를 코드와 상태로 내려준다")
	void updateErrors() throws Exception {
		assertUpdateError(GlobalErrorCode.INVALID_INPUT, 400, "INVALID_INPUT");
		assertUpdateError(ReviewErrorCode.REVIEW_NOT_FOUND, 404, "REVIEW_NOT_FOUND");
		assertUpdateError(GlobalErrorCode.FORBIDDEN, 403, "FORBIDDEN");
		assertUpdateError(ReviewErrorCode.PHOTO_NOT_FOUND, 404, "PHOTO_NOT_FOUND");
		assertUpdateError(ReviewErrorCode.PHOTO_LIMIT_EXCEEDED, 400, "PHOTO_LIMIT_EXCEEDED");
		assertUpdateError(GlobalErrorCode.MEMBER_SANCTIONED, 403, "MEMBER_SANCTIONED");
	}

	private void assertUpdateError(com.suseong01.bite.global.exception.ErrorCode code, int httpStatus, String name)
		throws Exception {
		when(updateService.update(eq(7L), eq(880L), any())).thenThrow(new BusinessException(code));

		mockMvc.perform(put("/api/reviews/880").contentType(MediaType.APPLICATION_JSON).content(UPDATE_BODY))
			.andExpect(status().is(httpStatus))
			.andExpect(jsonPath("$.success").value(false))
			.andExpect(jsonPath("$.code").value(name));
	}

	@Test
	@DisplayName("수정: 본문이 JSON 이 아니거나 reviewId 형식이 틀리면 400 이고 서비스를 부르지 않는다")
	void updateMalformed() throws Exception {
		mockMvc.perform(put("/api/reviews/880").contentType(MediaType.APPLICATION_JSON).content("{ 깨진 JSON"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("INVALID_INPUT"));
		mockMvc.perform(put("/api/reviews/abc").contentType(MediaType.APPLICATION_JSON).content(UPDATE_BODY))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("INVALID_INPUT"));

		verify(updateService, never()).update(any(), any(), any());
	}
}
