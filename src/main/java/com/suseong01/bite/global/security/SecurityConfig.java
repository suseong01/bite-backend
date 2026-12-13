package com.suseong01.bite.global.security;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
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
		LoginMemberLoader loginMemberLoader,
		@Qualifier("handlerExceptionResolver") HandlerExceptionResolver resolver)
		throws Exception {
		return http
			// 필요 없는 기능
			.csrf(AbstractHttpConfigurer::disable)
			.formLogin(AbstractHttpConfigurer::disable)
			.httpBasic(AbstractHttpConfigurer::disable)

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
				// 카테고리·지역 마스터 조회(API-COMMON-001, API-COMMON-002): 로그인 없이 조회
				.requestMatchers(HttpMethod.GET, "/api/categories", "/api/regions")
				.permitAll()
				// 로그인, 토큰 재발급, 로그아웃: 인증 수단 자체라 열어둠
				.requestMatchers(HttpMethod.POST, "/api/auth/login", "/api/auth/refresh", "/api/auth/logout")
				.permitAll()
				// 구글 로그인 경로 (구글 단계에서 사용)
				.requestMatchers("/oauth2/**", "/login/oauth2/**")
				.permitAll()
				// 관리자 전용: ADMIN 권한이 아니면 403
				.requestMatchers("/api/admin/**")
				.hasRole("ADMIN")
				// 위에서 허용하지 않은 나머지 전부: 로그인 필요, 없으면 401
				.anyRequest()
				.authenticated())
			.exceptionHandling(e -> e.authenticationEntryPoint(entryPoint).accessDeniedHandler(deniedHandler))
			// JWT 인증 필터: 토큰을 확인해 로그인 회원을 SecurityContext 에 기록한다 (FUNC-AUTH-012)
			.addFilterBefore(new JwtAuthenticationFilter(jwtTokenProvider, loginMemberLoader, resolver),
				UsernamePasswordAuthenticationFilter.class)
			.build();
	}

	// 비밀번호 암호화 도구
	@Bean
	public PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder();
	}
}
