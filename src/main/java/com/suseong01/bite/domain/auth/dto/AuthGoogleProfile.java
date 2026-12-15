package com.suseong01.bite.domain.auth.dto;

import java.util.Locale;

/**
 * 구글이 알려 준 사용자 정보. sub 는 구글이 그 사람에게 붙인 바뀌지 않는 고유 번호다.
 * 이메일은 소문자로, 이름은 앞뒤 공백을 지워 담는다. FUNC-AUTH-006, FUNC-AUTH-007
 *
 * @param sub           구글 고유 번호(social_account.provider_user_id)
 * @param email         구글 이메일
 * @param emailVerified 구글이 이메일 소유를 확인했는가
 * @param name          구글 이름(자동 닉네임의 재료)
 */
public record AuthGoogleProfile(String sub, String email, boolean emailVerified, String name) {

	public AuthGoogleProfile {
		if (email != null) {
			email = email.trim().toLowerCase(Locale.ROOT);
		}
		if (name != null) {
			name = name.trim();
		}
	}

	/** 구글 고유 번호·이메일이 로그에 남지 않도록 값을 가린다. */
	@Override
	public String toString() {
		return "AuthGoogleProfile[****]";
	}
}
