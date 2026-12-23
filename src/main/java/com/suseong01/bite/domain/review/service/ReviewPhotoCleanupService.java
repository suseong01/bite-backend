package com.suseong01.bite.domain.review.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.suseong01.bite.domain.review.dto.ReviewPhotoCleanupResult;
import com.suseong01.bite.domain.review.mapper.ReviewPhotoMapper;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * 올린 지 24시간이 지나도록 리뷰에 연결되지 않은 사진을 S3 와 DB 에서 지운다. FUNC-REVIEW-002, AC-REVIEW-002-05
 * 한 장이 실패해도 나머지는 계속 지우고, 실패한 사진은 행이 남아 다음 배치에서 다시 시도한다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReviewPhotoCleanupService {

	static final int CHUNK_SIZE = 100;

	private final ReviewPhotoMapper reviewPhotoMapper;
	private final ReviewPhotoCleanupWriter writer;

	public ReviewPhotoCleanupResult run() {
		int processed = 0;
		int failed = 0;
		long lastId = 0;
		while (true) {
			List<Long> photoIds = reviewPhotoMapper.findExpiredUnattachedIds(lastId, CHUNK_SIZE);
			int chunkFailed = 0;
			for (Long photoId : photoIds) {
				try {
					if (writer.delete(photoId)) {
						processed++;
					}
				} catch (RuntimeException e) {
					chunkFailed++;
					log.warn("[PHOTO_CLEANUP_FAILED] photoId={}", photoId, e);
				}
			}
			failed += chunkFailed;
			if (photoIds.size() < CHUNK_SIZE) {
				break;
			}
			// 한 묶음이 전부 실패하면 S3 장애로 보고 남은 사진은 다음 배치에 맡긴다
			if (chunkFailed == photoIds.size()) {
				log.error("[PHOTO_CLEANUP_ABORTED] {}장이 연속으로 실패해 중단합니다", chunkFailed);
				break;
			}
			lastId = photoIds.getLast();
		}
		return new ReviewPhotoCleanupResult(processed, failed);
	}
}
