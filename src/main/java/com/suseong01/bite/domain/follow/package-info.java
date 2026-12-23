/**
 * follow - 회원 간 팔로우 관계 및 사용자 검색 (/api/me/followings/**, /api/members/{memberId}/followers, /api/members/{memberId}/followings, /api/members).
 * 담당 기능: FUNC-FOLLOW-001~005
 * 소유 테이블: member_follow
 * 호출 방향: follow → auth / common (순환 참조 금지)
 */
package com.suseong01.bite.domain.follow;
