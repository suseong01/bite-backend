package com.suseong01.bite.domain.myp.service;

import org.springframework.stereotype.Component;

import com.suseong01.bite.domain.myp.dto.MypWishListCreateRequest;
import com.suseong01.bite.domain.myp.dto.MypWishListInput;
import com.suseong01.bite.domain.myp.dto.MypWishListUpdateRequest;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.GlobalErrorCode;

/**
 * 저장 목록 만들기·수정 요청의 값을 검증하고 정규화한다. DB 는 보지 않는다. FUNC-MYP-012, API-MYP-013, API-MYP-016
 * 이름 중복과 소유자 확인은 서비스가 맡는다. 글자 수는 DB(VARCHAR)와 같게 코드포인트로 센다.
 */
@Component
public class MypWishListValidator {

	static final int NAME_MAX = 30;
	static final int MEMO_MAX = 200;

	/**
	 * @throws BusinessException name 이 없거나 공백뿐이거나 30자 초과, memo 200자 초과이면
	 *                           {@link GlobalErrorCode#INVALID_INPUT}
	 */
	public MypWishListInput validateCreate(MypWishListCreateRequest request) {
		if (request == null) {
			throw new BusinessException(GlobalErrorCode.INVALID_INPUT);
		}
		return new MypWishListInput(normalizeName(request.name()), true, normalizeMemo(request.memo()), true);
	}

	/**
	 * 보낸 필드만 검증한다. name 은 보냈다면 null·빈 값이 안 되고, memo 는 null·빈 문자열이면 메모 삭제(null)다.
	 *
	 * @throws BusinessException name·memo 를 모두 보내지 않았거나 값이 올바르지 않으면
	 *                           {@link GlobalErrorCode#INVALID_INPUT}
	 */
	public MypWishListInput validateUpdate(MypWishListUpdateRequest request) {
		if (request == null || (!request.isNameSent() && !request.isMemoSent())) {
			throw new BusinessException(GlobalErrorCode.INVALID_INPUT);
		}
		String name = request.isNameSent() ? normalizeName(request.getName()) : null;
		String memo = request.isMemoSent() ? normalizeMemo(request.getMemo()) : null;
		return new MypWishListInput(name, request.isNameSent(), memo, request.isMemoSent());
	}

	private String normalizeName(String name) {
		String trimmed = name == null ? "" : name.strip();
		if (trimmed.isEmpty() || length(trimmed) > NAME_MAX) {
			throw new BusinessException(GlobalErrorCode.INVALID_INPUT);
		}
		return trimmed;
	}

	/** 앞뒤 공백을 제거하고 빈 문자열은 null(메모 없음)로 본다 */
	private String normalizeMemo(String memo) {
		if (memo == null) {
			return null;
		}
		String trimmed = memo.strip();
		if (length(trimmed) > MEMO_MAX) {
			throw new BusinessException(GlobalErrorCode.INVALID_INPUT);
		}
		return trimmed.isEmpty() ? null : trimmed;
	}

	private int length(String value) {
		return value.codePointCount(0, value.length());
	}

}
