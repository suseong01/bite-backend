package com.suseong01.bite.domain.auth.service;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.suseong01.bite.domain.auth.dto.AuthMemberRow;
import com.suseong01.bite.domain.auth.exception.AuthErrorCode;
import com.suseong01.bite.domain.auth.mapper.AuthMemberMapper;
import com.suseong01.bite.global.exception.BusinessException;

import lombok.RequiredArgsConstructor;

/**
 * 회원가입, 이메일·닉네임 중복 확인. FUNC-AUTH-001, FUNC-AUTH-002
 * 입력값의 공백 제거·소문자 처리는 요청 DTO 단계에서 끝낸 값을 받는다.
 */
@Service
@RequiredArgsConstructor
public class AuthMemberService {

	private final AuthMemberMapper authMemberMapper;
	private final PasswordEncoder passwordEncoder;

	/** FUNC-AUTH-002: 쓸 수 있으면 true. 이미 있어도 오류가 아니라 false 로 답한다. */
	public boolean isEmailAvailable(String email) {
		return !authMemberMapper.existsByEmail(email);
	}

	/** FUNC-AUTH-002 */
	public boolean isNicknameAvailable(String nickname) {
		return !authMemberMapper.existsByNickname(nickname);
	}

	/** FUNC-FOLLOW-001: 있고 status=ACTIVE 인 회원이면 true. */
	public boolean isActiveMember(Long memberId) {
		return authMemberMapper.findById(memberId)
			.filter(member -> "ACTIVE".equals(member.getStatus()))
			.isPresent();
	}

	/**
	 * FUNC-AUTH-001: 가입하고 새 회원 ID 를 돌려준다. 자동 로그인은 하지 않는다.
	 * INSERT 한 번이라 트랜잭션을 걸지 않는다. 걸면 동시 가입으로 막힌 뒤의 재조회가 이전 상태를 볼 수 있다.
	 */
	public Long signup(String email, String rawPassword, String nickname) {
		if (!isEmailAvailable(email)) {
			throw new BusinessException(AuthErrorCode.EMAIL_DUPLICATE);
		}
		if (!isNicknameAvailable(nickname)) {
			throw new BusinessException(AuthErrorCode.NICKNAME_DUPLICATE);
		}

		AuthMemberRow row = AuthMemberRow.builder()
			.email(email)
			.passwordHash(passwordEncoder.encode(rawPassword))
			.nickname(nickname)
			.build();
		try {
			authMemberMapper.insertMember(row);
		} catch (DuplicateKeyException e) {
			// 위 검사를 통과한 뒤 동시에 가입한 경우: UNIQUE 제약 위반을 중복 코드로 바꾼다.
			if (!isEmailAvailable(email)) {
				throw new BusinessException(AuthErrorCode.EMAIL_DUPLICATE);
			}
			throw new BusinessException(AuthErrorCode.NICKNAME_DUPLICATE);
		}
		return row.getId();
	}
}
