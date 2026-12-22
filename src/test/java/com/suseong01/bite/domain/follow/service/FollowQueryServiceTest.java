package com.suseong01.bite.domain.follow.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.suseong01.bite.domain.common.facade.CommonStorageFacade;
import com.suseong01.bite.domain.follow.dto.FollowMemberResponse;
import com.suseong01.bite.domain.follow.dto.FollowMemberRow;
import com.suseong01.bite.domain.follow.dto.FollowProfileResponse;
import com.suseong01.bite.domain.follow.dto.FollowProfileRow;
import com.suseong01.bite.domain.follow.exception.FollowErrorCode;
import com.suseong01.bite.domain.follow.mapper.FollowMapper;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.ErrorCode;
import com.suseong01.bite.global.exception.GlobalErrorCode;

/**
 * 목록·검색·프로필의 입력 검증과 응답 조립. FUNC-FOLLOW-002, FUNC-FOLLOW-003, FUNC-FOLLOW-005
 */
class FollowQueryServiceTest {

	private FollowMapper mapper;
	private FollowQueryService service;

	@BeforeEach
	void setUp() {
		mapper = mock(FollowMapper.class);
		service = new FollowQueryService(mapper, mock(CommonStorageFacade.class));
	}

	private void assertError(ThrowingCallable action, ErrorCode expected) {
		assertThatThrownBy(action).isInstanceOfSatisfying(BusinessException.class,
			e -> assertThat(e.getErrorCode()).isEqualTo(expected));
	}

	@Test
	@DisplayName("검색어는 공백을 지우고 LIKE 특수문자를 이스케이프한다")
	void searchEscapes() {
		service.search(7L, "  100%_! ", null, null);

		verify(mapper).searchByNickname("100%_!", "100!%!_!!", 7L, 0, 20);
	}

	@Test
	@DisplayName("검색어 누락·공백·30자 초과, page·size 범위 오류는 INVALID_INPUT (AC-FOLLOW-005-04)")
	void invalidSearch() {
		assertError(() -> service.search(7L, null, null, null), GlobalErrorCode.INVALID_INPUT);
		assertError(() -> service.search(7L, "   ", null, null), GlobalErrorCode.INVALID_INPUT);
		assertError(() -> service.search(7L, "a".repeat(31), null, null), GlobalErrorCode.INVALID_INPUT);
		assertError(() -> service.search(7L, "a", -1, null), GlobalErrorCode.INVALID_INPUT);
		assertError(() -> service.search(7L, "a", null, 51), GlobalErrorCode.INVALID_INPUT);
		verifyNoInteractions(mapper);
	}

	@Test
	@DisplayName("목록 항목 중 나는 isMe=true 다")
	void marksMe() {
		when(mapper.findProfile(12L, 7L)).thenReturn(Optional.of(FollowProfileRow.builder().memberId(12L).build()));
		when(mapper.findFollowers(12L, 7L, 0, 20)).thenReturn(List.of(
			FollowMemberRow.builder().memberId(7L).nickname("나").build(),
			FollowMemberRow.builder().memberId(31L).nickname("남").followedByMe(true).build()));
		when(mapper.countFollowers(12L)).thenReturn(2L);

		assertThat(service.followers(7L, 12L, null, null).items()).extracting(FollowMemberResponse::isMe)
			.containsExactly(true, false);
	}

	@Test
	@DisplayName("없는 회원의 목록·프로필은 MEMBER_NOT_FOUND (AC-FOLLOW-002-04, 003-02)")
	void unknownMember() {
		assertError(() -> service.followers(7L, 99L, null, null), FollowErrorCode.MEMBER_NOT_FOUND);
		assertError(() -> service.followings(7L, 99L, null, null), FollowErrorCode.MEMBER_NOT_FOUND);
		assertError(() -> service.profile(null, 99L), FollowErrorCode.MEMBER_NOT_FOUND);
	}

	@Test
	@DisplayName("비회원 프로필은 followedByMe=null, isMe=false (AC-FOLLOW-003-01)")
	void guestProfile() {
		when(mapper.findProfile(12L, null)).thenReturn(Optional.of(FollowProfileRow.builder().memberId(12L).build()));

		FollowProfileResponse result = service.profile(null, 12L);

		assertThat(result.followedByMe()).isNull();
		assertThat(result.isMe()).isFalse();
	}
}
