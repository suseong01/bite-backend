package com.suseong01.bite.domain.review.service;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.suseong01.bite.domain.common.facade.CommonStorageFacade;
import com.suseong01.bite.domain.review.mapper.ReviewPhotoMapper;

import lombok.RequiredArgsConstructor;

/**
 * 미연결 사진 한 장을 지운다: 행 잠금 → S3 객체 삭제 → 행 삭제. FUNC-REVIEW-002
 * 다른 곳과 달리 S3 호출을 트랜잭션 안에 둔다. 잠그지 않으면 S3 객체를 지우는 사이에 회원이 이 사진을 리뷰에 연결해
 * 파일 없는 사진이 리뷰에 남을 수 있다. 잠그는 행은 한 번에 하나다.
 */
@Component
@RequiredArgsConstructor
public class ReviewPhotoCleanupWriter {

	private final ReviewPhotoMapper reviewPhotoMapper;
	private final CommonStorageFacade storageFacade;

	/**
	 * S3 삭제가 실패하면 예외가 그대로 올라가고 행은 남는다.
	 *
	 * @return 지웠으면 true, 그사이 리뷰에 연결됐거나 다른 트랜잭션이 잡고 있어 건너뛰었으면 false
	 */
	@Transactional
	public boolean delete(Long photoId) {
		String imageKey = reviewPhotoMapper.lockUnattachedImageKey(photoId);
		if (imageKey == null) {
			return false;
		}
		storageFacade.delete(imageKey);
		reviewPhotoMapper.deleteUnattached(photoId);
		return true;
	}
}
