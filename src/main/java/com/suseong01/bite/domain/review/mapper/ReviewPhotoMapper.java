package com.suseong01.bite.domain.review.mapper;

import org.apache.ibatis.annotations.Mapper;

import com.suseong01.bite.domain.review.dto.ReviewPhotoInsertRow;

/**
 * review_photo 테이블 접근. FUNC-REVIEW-002
 */
@Mapper
public interface ReviewPhotoMapper {

	/** 리뷰 연결 전(review_id NULL) 사진 한 행을 넣는다. 생성 id 는 row 에 채워진다 */
	void insert(ReviewPhotoInsertRow row);

}
