package com.suseong01.bite.global.security;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.web.servlet.MockMvc;

/**
 * 인증 필터와 경로 규칙을 실제 필터 체인으로 확인한다. FUNC-AUTH-012
 * 회원 조회는 DB 대신 "항상 ACTIVE USER" 로 대체한다.
 */
@SpringBootTest
@AutoConfigureMockMvc
class SecurityFilterChainTest {

	@TestConfiguration
	static class FakeLoaderConfig {

		@Bean
		@Primary
		LoginMemberLoader fakeLoginMemberLoader() {
			return id -> Optional.of(new LoginMember(id, "USER"));
		}
	}

	@Autowired
	MockMvc mockMvc;

	@Autowired
	JwtTokenProvider jwtTokenProvider;

	@Autowired
	JwtProperties jwtProperties;

	@Autowired
	CorsProperties corsProperties;

	@Test
	void protectedPathWithoutTokenReturns401() throws Exception {
		mockMvc.perform(get("/api/protected-check"))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
	}

	@Test
	void expiredTokenReturns401TokenExpired() throws Exception {
		String token = JwtTestTokens.expired(jwtProperties.secret(), 7L);

		mockMvc.perform(get("/api/protected-check").header("Authorization", "Bearer " + token))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.code").value("TOKEN_EXPIRED"));
	}

	@Test
	void brokenTokenReturns401() throws Exception {
		mockMvc.perform(get("/api/protected-check").header("Authorization", "Bearer not-a-jwt"))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
	}

	@Test
	void validTokenPassesSecurity() throws Exception {
		String token = jwtTokenProvider.createAccessToken(7L);

		// 이 경로의 컨트롤러는 없으므로 보안을 통과하면 404 API_NOT_FOUND 가 나온다
		mockMvc.perform(get("/api/protected-check").header("Authorization", "Bearer " + token))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value("API_NOT_FOUND"));
	}

	@Test
	void userTokenOnAdminPathReturns403() throws Exception {
		String token = jwtTokenProvider.createAccessToken(7L);

		mockMvc.perform(get("/api/admin/anything").header("Authorization", "Bearer " + token))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.code").value("FORBIDDEN"));
	}

	@Test
	void preflightFromAllowedOriginPassesWithoutToken() throws Exception {
		String origin = corsProperties.allowedOrigins().getFirst();

		mockMvc.perform(options("/api/protected-check").header("Origin", origin)
			.header("Access-Control-Request-Method", "PATCH")
			.header("Access-Control-Request-Headers", "authorization, content-type"))
			.andExpect(status().isOk())
			.andExpect(header().string("Access-Control-Allow-Origin", origin))
			.andExpect(header().string("Access-Control-Allow-Credentials", "true"));
	}

	@Test
	void unauthorizedResponseKeepsCorsHeaders() throws Exception {
		// 401 에도 허용 헤더가 있어야 프론트가 에러 코드를 읽고 토큰을 재발급한다
		String origin = corsProperties.allowedOrigins().getFirst();
		String token = JwtTestTokens.expired(jwtProperties.secret(), 7L);

		mockMvc.perform(get("/api/protected-check").header("Origin", origin)
			.header("Authorization", "Bearer " + token))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.code").value("TOKEN_EXPIRED"))
			.andExpect(header().string("Access-Control-Allow-Origin", origin));
	}

	@Test
	void preflightFromUnknownOriginIsRejected() throws Exception {
		mockMvc.perform(options("/api/protected-check").header("Origin", "https://unknown.example.com")
			.header("Access-Control-Request-Method", "GET"))
			.andExpect(status().isForbidden())
			.andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
	}

	@Test
	void publicPathDoesNotRequireToken() throws Exception {
		int status = mockMvc.perform(get("/swagger-ui.html")).andReturn().getResponse().getStatus();

		assertThat(status).isNotEqualTo(401);
	}

	@Test
	void storeListAndSuggestionsGetDoNotRequireToken() throws Exception {
		// FUNC-STORE-004, FUNC-STORE-005: 비회원도 가게 목록과 검색어 미리보기를 쓴다
		int listStatus = mockMvc.perform(get("/api/stores")).andReturn().getResponse().getStatus();
		int suggestionStatus = mockMvc.perform(get("/api/stores/suggestions").param("keyword", "멘야"))
			.andReturn().getResponse().getStatus();

		assertThat(listStatus).isNotIn(401, 403);
		assertThat(suggestionStatus).isNotIn(401, 403);
	}

	@Test
	void bite100GetDoesNotRequireToken() throws Exception {
		// FUNC-AWARD-002: 비회원도 BITE 100 연도·카드·명단을 본다
		// 명단은 기본 지역(전국) 시드가 없는 DB 에서는 400 이라, 인증에 막히지 않는 것만 확인한다
		for (String path : new String[] {"/api/bite100/years", "/api/bite100/groups", "/api/bite100/selections"}) {
			int status = mockMvc.perform(get(path).param("year", "2026")).andReturn().getResponse().getStatus();

			assertThat(status).isNotIn(401, 403);
		}
	}

	@Test
	void themeGetDoesNotRequireToken() throws Exception {
		// FUNC-STORE-014: 비회원도 홈의 테마 목록과 테마별 가게 목록을 본다
		for (String path : new String[] {"/api/themes", "/api/themes/1/stores"}) {
			int status = mockMvc.perform(get(path)).andReturn().getResponse().getStatus();

			assertThat(status).isNotIn(401, 403);
		}
	}

	@Test
	void storeListGetWithExpiredTokenReturns401TokenExpired() throws Exception {
		// 열린 경로여도 토큰을 보냈다면 검증한다. 프론트가 재발급 후 다시 호출한다
		String token = JwtTestTokens.expired(jwtProperties.secret(), 7L);

		mockMvc.perform(get("/api/stores").header("Authorization", "Bearer " + token))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.code").value("TOKEN_EXPIRED"));
	}

	@Test
	void storeListPostStillRequiresToken() throws Exception {
		// 열린 것은 GET 뿐이다
		mockMvc.perform(post("/api/stores").contentType("application/json").content("{}"))
			.andExpect(status().isUnauthorized());
	}

	@Test
	void storeDetailGetDoesNotRequireToken() throws Exception {
		// FUNC-STORE-008: 비회원도 가게 상세를 본다. 보안에서 막지 않으면 401·403 이 아니다
		int status = mockMvc.perform(get("/api/stores/1024")).andReturn().getResponse().getStatus();

		assertThat(status).isNotIn(401, 403);
	}

	@Test
	void storeDetailGetWithValidTokenPassesSecurity() throws Exception {
		String token = jwtTokenProvider.createAccessToken(7L);

		int status = mockMvc.perform(get("/api/stores/1024").header("Authorization", "Bearer " + token))
			.andReturn().getResponse().getStatus();

		assertThat(status).isNotIn(401, 403);
	}

	@Test
	void storeDetailGetWithExpiredTokenReturns401TokenExpired() throws Exception {
		// 열린 경로여도 토큰을 보냈다면 검증한다. 프론트가 재발급 후 다시 호출한다
		String token = JwtTestTokens.expired(jwtProperties.secret(), 7L);

		mockMvc.perform(get("/api/stores/1024").header("Authorization", "Bearer " + token))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.code").value("TOKEN_EXPIRED"));
	}

	@Test
	void storeDetailWriteMethodsStillRequireToken() throws Exception {
		// 열린 것은 GET 뿐이다. 같은 경로의 PUT·DELETE 는 열지 않는다
		mockMvc.perform(put("/api/stores/1024").contentType("application/json").content("{}"))
			.andExpect(status().isUnauthorized());
		mockMvc.perform(delete("/api/stores/1024"))
			.andExpect(status().isUnauthorized());
	}

	@Test
	void storePhotosGetDoesNotRequireToken() throws Exception {
		// FUNC-STORE-017: 비회원도 가게 사진 더보기를 본다. 보안에서 막지 않으면 401·403 이 아니다
		int status = mockMvc.perform(get("/api/stores/1024/photos")).andReturn().getResponse().getStatus();

		assertThat(status).isNotIn(401, 403);
	}

	@Test
	void storePhotosGetWithExpiredTokenReturns401TokenExpired() throws Exception {
		// 열린 경로여도 토큰을 보냈다면 검증한다. 프론트가 재발급 후 다시 호출한다
		String token = JwtTestTokens.expired(jwtProperties.secret(), 7L);

		mockMvc.perform(get("/api/stores/1024/photos").header("Authorization", "Bearer " + token))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.code").value("TOKEN_EXPIRED"));
	}

	@Test
	void storePhotosPostStillRequiresToken() throws Exception {
		// 열린 것은 GET 뿐이다
		mockMvc.perform(post("/api/stores/1024/photos").contentType("application/json").content("{}"))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
	}

	@Test
	void reviewerProfileGetDoesNotRequireToken() throws Exception {
		// FUNC-FOLLOW-003: 비회원도 리뷰어 프로필과 리뷰 목록을 본다
		for (String path : new String[] {"/api/members/1024", "/api/members/1024/reviews"}) {
			int status = mockMvc.perform(get(path)).andReturn().getResponse().getStatus();

			assertThat(status).isNotIn(401, 403);
		}
	}

	@Test
	void followListsAndSearchRequireToken() throws Exception {
		// FUNC-FOLLOW-002, FUNC-FOLLOW-005
		for (String path : new String[] {"/api/members/1024/followers", "/api/members/1024/followings",
			"/api/members"}) {
			mockMvc.perform(get(path))
				.andExpect(status().isUnauthorized());
		}
		mockMvc.perform(put("/api/me/followings/1024"))
			.andExpect(status().isUnauthorized());
	}

	@Test
	void storeReviewListGetDoesNotRequireToken() throws Exception {
		// FUNC-REVIEW-005: 비회원도 가게 리뷰 목록을 본다. 보안에서 막지 않으면 401·403 이 아니다
		int status = mockMvc.perform(get("/api/stores/1024/reviews")).andReturn().getResponse().getStatus();

		assertThat(status).isNotIn(401, 403);
	}

	@Test
	void storeReviewListGetWithValidTokenPassesSecurity() throws Exception {
		String token = jwtTokenProvider.createAccessToken(7L);

		int status = mockMvc.perform(get("/api/stores/1024/reviews").header("Authorization", "Bearer " + token))
			.andReturn().getResponse().getStatus();

		assertThat(status).isNotIn(401, 403);
	}

	@Test
	void storeReviewListGetWithExpiredTokenReturns401TokenExpired() throws Exception {
		// 열린 경로여도 토큰을 보냈다면 검증한다. 프론트가 재발급 후 다시 호출한다(API-REVIEW-003 비고)
		String token = JwtTestTokens.expired(jwtProperties.secret(), 7L);

		mockMvc.perform(get("/api/stores/1024/reviews").header("Authorization", "Bearer " + token))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.code").value("TOKEN_EXPIRED"));
	}

	@Test
	void storeReviewCreatePostStillRequiresToken() throws Exception {
		// 같은 경로의 POST(리뷰 작성)는 열리지 않는다
		mockMvc.perform(post("/api/stores/1024/reviews").contentType("application/json").content("{}"))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
	}

	@Test
	void otherStorePathsStillRequireToken() throws Exception {
		// 열린 것은 /api/stores/{id}/reviews, /api/stores/{id}/photos 뿐이다
		mockMvc.perform(get("/api/stores/1024/menus"))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
		mockMvc.perform(get("/api/stores/1024/reviews/extra"))
			.andExpect(status().isUnauthorized());
	}

	@Test
	void googleAuthorizationStartRedirectsToGoogle() throws Exception {
		// FUNC-AUTH-006: 로그인 없이 시작하고, state 를 담아 구글 인증 화면으로 302 한다
		mockMvc.perform(get("/oauth2/authorization/google"))
			.andExpect(status().isFound())
			.andExpect(header().string("Location", org.hamcrest.Matchers.startsWith("https://accounts.google.com/")))
			.andExpect(header().string("Location", org.hamcrest.Matchers.containsString("state=")));
	}

	@Test
	void googleCallbackWithUnknownStateRedirectsToLoginWithErrorCode() throws Exception {
		// AC-AUTH-006-05: 시작한 적 없는 state 는 JSON 이 아니라 /login?errorCode= 로 돌아온다
		mockMvc.perform(get("/login/oauth2/code/google").param("code", "x").param("state", "forged"))
			.andExpect(status().isFound())
			.andExpect(header().string("Location", org.hamcrest.Matchers.endsWith("/login?errorCode=INVALID_OAUTH_STATE")));
	}

	@Test
	void googleReauthStartAsksGoogleToLoginAgain() throws Exception {
		// FUNC-AUTH-011: purpose=reauth 이면 계정을 다시 고르게(prompt=login) 한다
		mockMvc.perform(get("/oauth2/authorization/google").param("purpose", "reauth"))
			.andExpect(status().isFound())
			.andExpect(header().string("Location", org.hamcrest.Matchers.containsString("prompt=login")))
			.andExpect(header().string("Location", org.hamcrest.Matchers.containsString("state=")));
	}

	@Test
	void googleStartWithOtherPurposeIsNormalLogin() throws Exception {
		mockMvc.perform(get("/oauth2/authorization/google").param("purpose", "something"))
			.andExpect(status().isFound())
			.andExpect(header().string("Location", org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("prompt=login"))));
	}

	@Test
	void reauthTokenExchangeWithoutAccessTokenReturns401() throws Exception {
		mockMvc.perform(post("/api/auth/reauth/token"))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
	}
}
