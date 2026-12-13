package com.suseong01.bite.global.security;

import static org.assertj.core.api.Assertions.*;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.servlet.HandlerExceptionResolver;

import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.GlobalErrorCode;

class JwtAuthenticationFilterTest {

	// 테스트 전용 더미 키(Base64). 실제 JWT_SECRET 이 아니다.
	private static final String SECRET = "dGVzdC1zZWNyZXQta2V5LWZvci1qd3QtdW5pdC10ZXN0LTAxMjM0NTY3ODk=";

	private final List<Exception> resolved = new ArrayList<>();
	private final HandlerExceptionResolver resolver = (request, response, handler, ex) -> {
		resolved.add(ex);
		return null;
	};

	@AfterEach
	void clearContext() {
		SecurityContextHolder.clearContext();
	}

	private JwtTokenProvider provider() {
		return new JwtTokenProvider(new JwtProperties(SECRET, Duration.ofMinutes(30), Duration.ofDays(14)));
	}

	private JwtAuthenticationFilter filter(LoginMemberLoader loader) {
		return new JwtAuthenticationFilter(provider(), loader, resolver);
	}

	private MockHttpServletRequest requestWith(String authorization) {
		MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/me");
		if (authorization != null) {
			request.addHeader("Authorization", authorization);
		}
		return request;
	}

	@Test
	void noHeaderPassesAsAnonymous() throws Exception {
		MockFilterChain chain = new MockFilterChain();

		filter(id -> Optional.empty()).doFilter(requestWith(null), new MockHttpServletResponse(), chain);

		assertThat(chain.getRequest()).isNotNull();
		assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
		assertThat(resolved).isEmpty();
	}

	@Test
	void validTokenSetsLoginMember() throws Exception {
		String token = provider().createAccessToken(7L);
		MockFilterChain chain = new MockFilterChain();

		filter(id -> Optional.of(new LoginMember(id, "USER"))).doFilter(requestWith("Bearer " + token),
			new MockHttpServletResponse(), chain);

		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		assertThat(chain.getRequest()).isNotNull();
		assertThat(authentication.getPrincipal()).isEqualTo(new LoginMember(7L, "USER"));
		assertThat(authentication.getAuthorities()).extracting("authority").containsExactly("ROLE_USER");
		assertThat(resolved).isEmpty();
	}

	@Test
	void expiredTokenResolvesTokenExpiredAndStops() throws Exception {
		String token = JwtTestTokens.expired(SECRET, 7L);
		MockFilterChain chain = new MockFilterChain();

		filter(id -> Optional.of(new LoginMember(id, "USER"))).doFilter(requestWith("Bearer " + token),
			new MockHttpServletResponse(), chain);

		assertThat(chain.getRequest()).isNull();
		assertThat(resolved).hasSize(1);
		assertThat(((BusinessException)resolved.getFirst()).getErrorCode()).isEqualTo(GlobalErrorCode.TOKEN_EXPIRED);
	}

	@Test
	void withdrawnMemberResolvesUnauthorized() throws Exception {
		String token = provider().createAccessToken(7L);
		MockFilterChain chain = new MockFilterChain();

		filter(id -> Optional.empty()).doFilter(requestWith("Bearer " + token), new MockHttpServletResponse(), chain);

		assertThat(chain.getRequest()).isNull();
		assertThat(((BusinessException)resolved.getFirst()).getErrorCode()).isEqualTo(GlobalErrorCode.UNAUTHORIZED);
		assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
	}

	@Test
	void brokenTokenResolvesUnauthorized() throws Exception {
		MockFilterChain chain = new MockFilterChain();

		filter(id -> Optional.empty()).doFilter(requestWith("Bearer not-a-jwt"), new MockHttpServletResponse(), chain);

		assertThat(chain.getRequest()).isNull();
		assertThat(((BusinessException)resolved.getFirst()).getErrorCode()).isEqualTo(GlobalErrorCode.UNAUTHORIZED);
	}

}
