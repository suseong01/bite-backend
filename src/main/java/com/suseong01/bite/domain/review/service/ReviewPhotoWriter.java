package com.suseong01.bite.domain.review.service;

import java.util.List;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.suseong01.bite.domain.review.dto.ReviewPhotoInsertRow;
import com.suseong01.bite.domain.review.mapper.ReviewPhotoMapper;

import lombok.RequiredArgsConstructor;

/**
 * review_photo 행 저장만 트랜잭션으로 묶는다. FUNC-REVIEW-002
 * 하나라도 실패하면 함께 롤백한다(AC-REVIEW-002-04). S3 업로드는 네트워크 I/O 라 이 트랜잭션 밖에서 한다.
 */
@Component
@RequiredArgsConstructor
public class ReviewPhotoWriter {

	private final ReviewPhotoMapper reviewPhotoMapper;

	/** 사진 행들을 한 트랜잭션으로 넣는다. 각 row 에 생성 id 가 채워진다 */
	@Transactional
	public void insertAll(List<ReviewPhotoInsertRow> rows) {
		for (ReviewPhotoInsertRow row : rows) {
			reviewPhotoMapper.insert(row);
		}
	}
}
