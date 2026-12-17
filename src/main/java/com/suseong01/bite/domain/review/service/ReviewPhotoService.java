package com.suseong01.bite.domain.review.service;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.suseong01.bite.domain.common.facade.CommonStorageFacade;
import com.suseong01.bite.domain.review.dto.ReviewPhotoImageType;
import com.suseong01.bite.domain.review.dto.ReviewPhotoInsertRow;
import com.suseong01.bite.domain.review.dto.ReviewPhotoUploadResponse;
import com.suseong01.bite.domain.review.exception.ReviewErrorCode;
import com.suseong01.bite.domain.store.dto.StoreLocation;
import com.suseong01.bite.domain.store.dto.StoreStatus;
import com.suseong01.bite.domain.store.facade.StoreFacade;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.GlobalErrorCode;
import com.suseong01.bite.global.security.MemberSanctionChecker;
import com.suseong01.bite.global.util.ExifReader;
import com.suseong01.bite.global.util.ExifStripper;
import com.suseong01.bite.global.util.GeoUtils;

import lombok.RequiredArgsConstructor;

/**
 * 리뷰 사진 업로드. 파일 검증 → EXIF 로 위치 판정 → EXIF 제거본 S3 저장 → review_photo(review_id NULL) 기록. FUNC-REVIEW-002
 * GPS 좌표는 DB·S3 어디에도 저장하지 않는다. 하나라도 실패하면 이미 올린 S3 객체를 지우고 전체를 실패로 본다.
 */
@Service
@RequiredArgsConstructor
public class ReviewPhotoService {

	/** 한 요청 최대 장수 */
	private static final int MAX_PHOTOS = 10;
	/** 장당 최대 크기(10MB) */
	private static final long MAX_FILE_SIZE = 10L * 1024 * 1024;
	/** 한국 표준시. EXIF 벽시계 시각을 응답에 +09:00 으로 붙일 때와 저장 키 날짜에 쓴다 */
	private static final ZoneId KST = ZoneId.of("Asia/Seoul");

	private final MemberSanctionChecker memberSanctionChecker;
	private final StoreFacade storeFacade;
	private final CommonStorageFacade storageFacade;
	private final ReviewPhotoWriter reviewPhotoWriter;
	private final ReviewPhotoProperties properties;

	public ReviewPhotoUploadResponse upload(Long memberId, Long storeId, List<MultipartFile> files) {
		if (memberSanctionChecker.isSanctioned(memberId)) {
			throw new BusinessException(GlobalErrorCode.MEMBER_SANCTIONED);
		}

		List<Prepared> prepared = validateAndRead(files);
		StoreLocation store = findReviewableStore(storeId);

		List<ReviewPhotoInsertRow> rows = new ArrayList<>(prepared.size());
		List<String> uploadedKeys = new ArrayList<>(prepared.size());
		try {
			for (Prepared file : prepared) {
				rows.add(store(memberId, storeId, store, file, uploadedKeys));
			}
			reviewPhotoWriter.insertAll(rows);
		} catch (RuntimeException e) {
			// 하나라도 실패: 이미 올린 S3 객체를 지운다(DB 행은 insertAll 트랜잭션이 롤백). AC-REVIEW-002-04
			storageFacade.deleteQuietly(uploadedKeys);
			throw e;
		}

		return toResponse(rows);
	}

	/** 개수·크기·형식을 검증하고 파일 바이트를 읽어 둔다. 업로드·DB 작업 전에 모두 통과해야 한다 */
	private List<Prepared> validateAndRead(List<MultipartFile> files) {
		if (files == null || files.isEmpty()) {
			throw new BusinessException(GlobalErrorCode.INVALID_INPUT);
		}
		if (files.size() > MAX_PHOTOS) {
			throw new BusinessException(ReviewErrorCode.PHOTO_LIMIT_EXCEEDED);
		}
		List<Prepared> prepared = new ArrayList<>(files.size());
		for (MultipartFile file : files) {
			if (file == null || file.isEmpty()) {
				throw new BusinessException(GlobalErrorCode.INVALID_INPUT);
			}
			if (file.getSize() > MAX_FILE_SIZE) {
				throw new BusinessException(GlobalErrorCode.FILE_TOO_LARGE);
			}
			byte[] bytes = readBytes(file);
			if (bytes.length > MAX_FILE_SIZE) {
				throw new BusinessException(GlobalErrorCode.FILE_TOO_LARGE);
			}
			ReviewPhotoImageType type = ReviewPhotoImageType.detect(bytes);
			if (type == null) {
				throw new BusinessException(GlobalErrorCode.UNSUPPORTED_FILE_TYPE);
			}
			prepared.add(new Prepared(type, bytes));
		}
		return prepared;
	}

	private byte[] readBytes(MultipartFile file) {
		try {
			return file.getBytes();
		} catch (IOException e) {
			throw new BusinessException(GlobalErrorCode.SERVICE_UNAVAILABLE);
		}
	}

	private StoreLocation findReviewableStore(Long storeId) {
		StoreLocation store = storeFacade.findLocation(storeId)
			.orElseThrow(() -> new BusinessException(ReviewErrorCode.STORE_NOT_FOUND));
		if (store.getStatus() == StoreStatus.CLOSED) {
			throw new BusinessException(ReviewErrorCode.STORE_CLOSED);
		}
		return store;
	}

	/** EXIF 판정 → EXIF 제거 → S3 업로드. 올린 키를 모아 두고 저장할 행을 만든다 */
	private ReviewPhotoInsertRow store(Long memberId, Long storeId, StoreLocation store, Prepared file,
		List<String> uploadedKeys) {
		ExifReader.ExifData exif = ExifReader.read(file.bytes());
		boolean geoVerified = isWithinRadius(store, exif);

		byte[] stripped = ExifStripper.strip(file.bytes());
		String key = buildKey(file.type());
		storageFacade.upload(key, stripped, file.type().contentType());
		uploadedKeys.add(key);

		return ReviewPhotoInsertRow.builder()
			.memberId(memberId)
			.storeId(storeId)
			.imageKey(key)
			.geoVerified(geoVerified)
			.takenAt(exif.takenAt())
			.build();
	}

	/** 가게 좌표와 사진 촬영 위치가 모두 있고 반경 안이면 true. 가게 좌표가 없으면 면제(false) */
	private boolean isWithinRadius(StoreLocation store, ExifReader.ExifData exif) {
		if (!store.hasCoordinates() || !exif.hasCoordinates()) {
			return false;
		}
		double distance = GeoUtils.distanceMeters(store.getLat(), store.getLng(), exif.latitude(), exif.longitude());
		return distance <= properties.geoRadiusMeters();
	}

	private String buildKey(ReviewPhotoImageType type) {
		LocalDate today = LocalDate.now(KST);
		String uuid = UUID.randomUUID().toString().replace("-", "");
		return "reviews/%04d/%02d/%s.%s".formatted(today.getYear(), today.getMonthValue(), uuid, type.extension());
	}

	private ReviewPhotoUploadResponse toResponse(List<ReviewPhotoInsertRow> rows) {
		List<ReviewPhotoUploadResponse.Item> items = new ArrayList<>(rows.size());
		for (ReviewPhotoInsertRow row : rows) {
			items.add(new ReviewPhotoUploadResponse.Item(
				row.getId(),
				storageFacade.toUrl(row.getImageKey()),
				row.isGeoVerified(),
				toOffset(row.getTakenAt())));
		}
		return new ReviewPhotoUploadResponse(items);
	}

	/** EXIF 벽시계 시각을 한국 시간(+09:00) OffsetDateTime 으로. 없으면 null */
	private OffsetDateTime toOffset(LocalDateTime takenAt) {
		return takenAt == null ? null : takenAt.atZone(KST).toOffsetDateTime();
	}

	/** 검증을 통과한 업로드 대상 한 건 */
	private record Prepared(ReviewPhotoImageType type, byte[] bytes) {
	}
}
