package com.suseong01.bite.domain.review.service;

import java.math.BigDecimal;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Component;

import com.suseong01.bite.domain.review.dto.ReviewCreateInput;
import com.suseong01.bite.domain.review.dto.ReviewCreateRequest;
import com.suseong01.bite.domain.review.dto.ReviewLocation;
import com.suseong01.bite.domain.review.exception.ReviewErrorCode;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.GlobalErrorCode;

/**
 * 리뷰 작성 요청의 형식·범위를 검증하고 정규화한다. DB·다른 도메인은 보지 않는다. FUNC-REVIEW-001
 * 가게·사진·특화 카테고리처럼 저장소가 필요한 검증은 서비스가 한다.
 */
@Component
public class ReviewCreateValidator {

	static final int MAX_CONTENT_LENGTH = 1000;
	static final int MAX_MENUS = 10;
	static final int MAX_MENU_LENGTH = 50;
	static final int MAX_PHOTOS = 10;
	private static final BigDecimal MIN_RATING = new BigDecimal("1.0");
	private static final BigDecimal MAX_RATING = new BigDecimal("5.0");

	/**
	 * @throws BusinessException 형식·범위 오류는 {@link GlobalErrorCode#INVALID_INPUT},
	 *                           사진이 11개 이상이면 {@link ReviewErrorCode#PHOTO_LIMIT_EXCEEDED}
	 */
	public ReviewCreateInput validate(ReviewCreateRequest request) {
		if (request == null) {
			throw invalid();
		}
		BigDecimal rating = validateRating(request.rating());
		String content = validateContent(request.content());
		List<String> menus = normalizeMenus(request.menus());
		List<Long> photoIds = validatePhotoIds(request.photoIds());
		validateLocation(request.location());
		Integer specialtyCategoryId = request.specialtyCategoryId();
		if (specialtyCategoryId != null && specialtyCategoryId <= 0) {
			throw invalid();
		}
		return new ReviewCreateInput(rating, content, menus, specialtyCategoryId, photoIds, request.location());
	}

	private BigDecimal validateRating(BigDecimal rating) {
		if (rating == null) {
			throw invalid();
		}
		// 4.30 처럼 뒤에 0 이 붙은 입력은 허용하고, 4.35 처럼 소수 둘째 자리가 있으면 거부한다
		if (rating.stripTrailingZeros().scale() > 1) {
			throw invalid();
		}
		if (rating.compareTo(MIN_RATING) < 0 || rating.compareTo(MAX_RATING) > 0) {
			throw invalid();
		}
		return rating.setScale(1);
	}

	private String validateContent(String content) {
		if (content == null) {
			throw invalid();
		}
		String trimmed = content.strip();
		if (trimmed.isEmpty() || trimmed.codePointCount(0, trimmed.length()) > MAX_CONTENT_LENGTH) {
			throw invalid();
		}
		return trimmed;
	}

	private List<String> normalizeMenus(List<String> menus) {
		if (menus == null) {
			return List.of();
		}
		Set<String> unique = new LinkedHashSet<>();
		for (String menu : menus) {
			if (menu == null) {
				throw invalid();
			}
			String trimmed = menu.strip();
			if (trimmed.isEmpty() || trimmed.codePointCount(0, trimmed.length()) > MAX_MENU_LENGTH) {
				throw invalid();
			}
			unique.add(trimmed);
		}
		if (unique.size() > MAX_MENUS) {
			throw invalid();
		}
		return List.copyOf(unique);
	}

	private List<Long> validatePhotoIds(List<Long> photoIds) {
		if (photoIds == null) {
			return List.of();
		}
		if (photoIds.size() > MAX_PHOTOS) {
			throw new BusinessException(ReviewErrorCode.PHOTO_LIMIT_EXCEEDED);
		}
		Set<Long> unique = new LinkedHashSet<>();
		for (Long photoId : photoIds) {
			// 같은 사진을 두 번 넣으면 연결 UPDATE 행 수가 어긋나므로 형식 오류로 본다
			if (photoId == null || photoId <= 0 || !unique.add(photoId)) {
				throw invalid();
			}
		}
		return List.copyOf(photoIds);
	}

	private void validateLocation(ReviewLocation location) {
		if (location == null) {
			return;
		}
		Double lat = location.lat();
		Double lng = location.lng();
		// 위치 권한 거부로 좌표가 비는 것은 허용한다. 값이 있으면 범위 안이어야 한다
		if (lat != null && (lat.isNaN() || lat < -90 || lat > 90)) {
			throw invalid();
		}
		if (lng != null && (lng.isNaN() || lng < -180 || lng > 180)) {
			throw invalid();
		}
	}

	private BusinessException invalid() {
		return new BusinessException(GlobalErrorCode.INVALID_INPUT);
	}
}
