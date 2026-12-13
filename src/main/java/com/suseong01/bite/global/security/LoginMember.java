package com.suseong01.bite.global.security;

/**
 * 인증된 요청의 주인. SecurityContext 에 저장되며 컨트롤러에서 @AuthenticationPrincipal 로 꺼낸다.
 * FUNC-AUTH-012
 *
 * @param memberId 회원 ID
 * @param role     권한 (USER / ADMIN). 토큰이 아니라 DB 값이다.
 */
public record LoginMember(Long memberId, String role) {

}
