package com.suseong01.bite.global.security;

import java.time.Duration;
import java.util.List;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.client.web.AuthorizationRequestRepository;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.servlet.HandlerExceptionResolver;

import lombok.RequiredArgsConstructor;

@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {

	private final RestAuthenticationEntryPoint entryPoint;
	private final RestAccessDeniedHandler deniedHandler;

	@Bean
	public SecurityFilterChain filterChain(HttpSecurity http, JwtTokenProvider jwtTokenProvider,
		LoginMemberLoader loginMemberLoader, @Qualifier("handlerExceptionResolver") HandlerExceptionResolver resolver,
		// 구글 로그인 성공·실패 핸들러. 구현은 auth 도메인에 있고 global 은 이름으로만 받는다.
		@Qualifier("googleLoginSuccessHandler") AuthenticationSuccessHandler googleLoginSuccessHandler,
		@Qualifier("googleLoginFailureHandler") AuthenticationFailureHandler googleLoginFailureHandler,
		// 구글 인가 요청을 만들고 저장하는 부분. 재인증(purpose=reauth) 표시를 다룬다.
		@Qualifier("googleAuthorizationRequestResolver") OAuth2AuthorizationRequestResolver googleRequestResolver,
		@Qualifier("googleAuthorizationRequestRepository")
		AuthorizationRequestRepository<OAuth2AuthorizationRequest> googleRequestRepository) throws Exception {
		return http
			// 필요 없는 기능
			.csrf(AbstractHttpConfigurer::disable)
			.formLogin(AbstractHttpConfigurer::disable)
			.httpBasic(AbstractHttpConfigurer::disable)

			// 프론트 주소 허용: 아래 corsConfigurationSource 빈을 쓴다. 사전 요청(OPTIONS)은 인증 전에 여기서 끝난다
			.cors(Customizer.withDefaults())

			// JWT 방식 사용
			.sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))

			.authorizeHttpRequests(a -> a
				// Swagger 문서 화면: 로그인 없이 열람
				.requestMatchers("/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**")
				.permitAll()
				// 회원가입: 가입 전이라 로그인 불가
				.requestMatchers(HttpMethod.POST, "/api/members")
				.permitAll()
				// 이메일·닉네임 중복 확인: 가입 화면에서 사용
				.requestMatchers(HttpMethod.GET, "/api/members/check-email", "/api/members/check-nickname")
				.permitAll()
				// 리뷰어 프로필(API-FOLLOW-006)·리뷰 목록(API-FOLLOW-007): 비회원도 조회. 팔로워·팔로잉 목록과 닉네임 검색은 로그인 필요
				.requestMatchers(HttpMethod.GET, "/api/members/*", "/api/members/*/reviews")
				.permitAll()
				// 카테고리·지역 마스터 조회(API-COMMON-001, API-COMMON-002): 로그인 없이 조회
				.requestMatchers(HttpMethod.GET, "/api/categories", "/api/regions")
				.permitAll()
				// 테마 목록(API-STORE-008)·테마별 가게 목록(API-STORE-009), FUNC-STORE-014: 비회원도 조회
				.requestMatchers(HttpMethod.GET, "/api/themes", "/api/themes/*/stores")
				.permitAll()
				// 가게 목록(API-STORE-001)·검색어 미리보기(API-STORE-002): 비회원도 조회. 목록은 토큰이 있으면 필터가
				// 로그인 정보를 채워 keyword 첫 페이지 조회 시 최근 검색어를 저장한다
				.requestMatchers(HttpMethod.GET, "/api/stores", "/api/stores/suggestions")
				.permitAll()
				// 지도 범위(API-STORE-003)·내 주변(API-STORE-004): 비회원도 조회
				.requestMatchers(HttpMethod.GET, "/api/stores/map", "/api/stores/nearby")
				.permitAll()
				// 가게 상세(API-STORE-005): 비회원도 조회. 토큰이 있으면 필터가 로그인 정보를 채워 my 를 만들고 최근 본 가게에
				// 기록한다. 같은 경로의 다른 메서드는 열지 않으므로 GET 만 지정한다
				.requestMatchers(HttpMethod.GET, "/api/stores/*")
				.permitAll()
				// 가게 사진 더보기(API-STORE-006): 인증 불필요
				.requestMatchers(HttpMethod.GET, "/api/stores/*/photos")
				.permitAll()
				// 가게별 리뷰 목록(API-REVIEW-003): 비회원도 조회. 토큰이 있으면 필터가 로그인 정보를 채워
				// 북마크·내 리뷰를 표시한다. 같은 경로의 POST(리뷰 작성)는 열지 않으므로 GET 만 지정한다
				.requestMatchers(HttpMethod.GET, "/api/stores/*/reviews")
				.permitAll()
				// 전체 리뷰 피드(API-REVIEW-007): 비회원도 조회. 토큰이 있으면 필터가 로그인 정보를 채워 북마크·내 리뷰를 표시한다
				.requestMatchers(HttpMethod.GET, "/api/reviews")
				.permitAll()
				// 실시간 리뷰 띠(API-REVIEW-008, GET /api/reviews/live)는 아래 /api/reviews/* 에 함께 걸린다
				// 리뷰 상세(API-REVIEW-004): 비회원도 조회. 토큰이 있으면 필터가 로그인 정보를 채워 숨김 리뷰·북마크·내 리뷰를
				// 판단한다. 같은 경로의 PUT(수정)·DELETE(삭제)는 열지 않으므로 GET 만 지정한다
				.requestMatchers(HttpMethod.GET, "/api/reviews/*")
				.permitAll()
				// 실시간 랭킹(API-RANKING-001)·트렌드(API-RANKING-002)·동네 목록(API-RANKING-003): 인증 불필요, 비회원도 조회
				.requestMatchers(HttpMethod.GET, "/api/rankings", "/api/rankings/trend", "/api/rankings/areas")
				.permitAll()
				// BITE 100 연도·카드·명단(API-AWARD-001~003): 인증 불필요, 비회원도 조회
				.requestMatchers(HttpMethod.GET, "/api/bite100/years", "/api/bite100/groups", "/api/bite100/selections")
				.permitAll()
				// 로그인, 토큰 재발급, 로그아웃: 인증 수단 자체라 열어둠
				.requestMatchers(HttpMethod.POST, "/api/auth/login", "/api/auth/refresh", "/api/auth/logout")
				.permitAll()
				// 구글 로그인 경로 (API-AUTH-007, API-AUTH-008)
				.requestMatchers("/oauth2/**", "/login/oauth2/**")
				.permitAll()
				// 관리자 전용: ADMIN 권한이 아니면 403
				.requestMatchers("/api/admin/**")
				.hasRole("ADMIN")
				// 위에서 허용하지 않은 나머지 전부: 로그인 필요, 없으면 401
				.anyRequest()
				.authenticated())
			// 구글 로그인(FUNC-AUTH-006): 성공·실패 모두 JSON 이 아니라 302 이동으로 끝낸다
			.oauth2Login(o -> o
				.authorizationEndpoint(a -> a.authorizationRequestResolver(googleRequestResolver)
					.authorizationRequestRepository(googleRequestRepository))
				.successHandler(googleLoginSuccessHandler)
				.failureHandler(googleLoginFailureHandler))
			.exceptionHandling(e -> e.authenticationEntryPoint(entryPoint).accessDeniedHandler(deniedHandler))
			// JWT 인증 필터: 토큰을 확인해 로그인 회원을 SecurityContext 에 기록한다 (FUNC-AUTH-012)
			.addFilterBefore(new JwtAuthenticationFilter(jwtTokenProvider, loginMemberLoader, resolver),
				UsernamePasswordAuthenticationFilter.class)
			.build();
	}

	// 허용한 프론트 주소에서만 쿠키(Refresh)를 포함한 API 호출을 받는다
	@Bean
	public CorsConfigurationSource corsConfigurationSource(CorsProperties corsProperties) {
		CorsConfiguration config = new CorsConfiguration();
		config.setAllowedOrigins(corsProperties.allowedOrigins());
		config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE"));
		config.setAllowedHeaders(List.of(HttpHeaders.AUTHORIZATION, HttpHeaders.CONTENT_TYPE));
		config.setAllowCredentials(true);
		config.setMaxAge(Duration.ofHours(1));

		UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
		source.registerCorsConfiguration("/**", config);
		return source;
	}

	// 비밀번호 암호화 도구
	@Bean
	public PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder();
	}
}
