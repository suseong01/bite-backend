package com.suseong01.bite.domain.auth.dto;

import lombok.Builder;

/**
 * 로그인·재발급 응답에 담기는 회원 요약. FUNC-AUTH-003, FUNC-AUTH-004
 */
@Builder
public record AuthMemberSummary(Long memberId, String nickname, String profileImageUrl, String role) {

}
