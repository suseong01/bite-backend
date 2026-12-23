package com.suseong01.bite.domain.follow.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.suseong01.bite.domain.auth.facade.AuthFacade;
import com.suseong01.bite.domain.follow.exception.FollowErrorCode;
import com.suseong01.bite.domain.follow.mapper.FollowMapper;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.ErrorCode;
import com.suseong01.bite.global.exception.GlobalErrorCode;

/**
 * 팔로우·언팔로우 규칙. FUNC-FOLLOW-001
 */
class FollowServiceTest {

	private AuthFacade authFacade;
	private FollowMapper mapper;
	private FollowService service;

	@BeforeEach
	void setUp() {
		authFacade = mock(AuthFacade.class);
		mapper = mock(FollowMapper.class);
		service = new FollowService(authFacade, mapper);
	}

	private void assertError(ThrowingCallable action, ErrorCode expected) {
		assertThatThrownBy(action).isInstanceOfSatisfying(BusinessException.class,
			e -> assertThat(e.getErrorCode()).isEqualTo(expected));
	}

	@Test
	@DisplayName("ACTIVE 회원을 팔로우하면 저장한다 (AC-FOLLOW-001-01)")
	void follow() {
		when(authFacade.isActiveMember(12L)).thenReturn(true);

		service.follow(7L, 12L);

		verify(mapper).insertIgnore(7L, 12L);
	}

	@Test
	@DisplayName("본인은 SELF_FOLLOW, 없는 회원은 MEMBER_NOT_FOUND (AC-FOLLOW-001-02)")
	void rejected() {
		assertError(() -> service.follow(7L, 7L), FollowErrorCode.SELF_FOLLOW);
		assertError(() -> service.follow(7L, 99L), FollowErrorCode.MEMBER_NOT_FOUND);
		assertError(() -> service.follow(7L, 0L), GlobalErrorCode.INVALID_INPUT);
		verifyNoInteractions(mapper);
	}

	@Test
	@DisplayName("언팔로우는 대상을 확인하지 않고 지운다 (AC-FOLLOW-001-04)")
	void unfollow() {
		service.unfollow(7L, 99L);

		verify(mapper).delete(7L, 99L);
		verifyNoInteractions(authFacade);
	}
}
