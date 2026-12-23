package com.suseong01.bite.global.security;

import java.io.IOException;
import java.util.List;

import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.GlobalErrorCode;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;

/**
 * Authorization: Bearer 토큰을 검증하고 로그인 회원을 SecurityContext 에 기록한다.
 * 토큰이 없으면 비회원으로 통과시키고(공개 경로 규칙은 SecurityConfig 가 판단),
 * 토큰이 있는데 잘못됐으면 비회원 취급하지 않고 401 을 준다.
 * 이 필터는 @Component 로 등록하지 않고 SecurityConfig 에서 직접 만든다.
 * FUNC-AUTH-012
 */
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

	private static final String BEARER_PREFIX = "Bearer ";

	private final JwtTokenProvider jwtTokenProvider;
	private final LoginMemberLoader loginMemberLoader;
	private final HandlerExceptionResolver resolver;

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain) throws
		ServletException,
		IOException {

		String header = request.getHeader(HttpHeaders.AUTHORIZATION);
		if (header == null || !header.startsWith(BEARER_PREFIX)) {
			chain.doFilter(request, response);
			return;
		}

		try {
			Long memberId = jwtTokenProvider.parseMemberId(header.substring(BEARER_PREFIX.length()));
			LoginMember member = loginMemberLoader.loadActive(memberId)
				.orElseThrow(() -> new BusinessException(GlobalErrorCode.UNAUTHORIZED));

			UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(member, null,
				List.of(new SimpleGrantedAuthority("ROLE_" + member.role())));
			SecurityContextHolder.getContext().setAuthentication(authentication);
		} catch (RuntimeException e) {
			SecurityContextHolder.clearContext();
			resolver.resolveException(request, response, null, e);
			return;
		}

		chain.doFilter(request, response);
	}

}
