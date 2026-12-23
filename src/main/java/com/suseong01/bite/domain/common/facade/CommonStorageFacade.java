package com.suseong01.bite.domain.common.facade;

import java.util.Collection;

import org.springframework.stereotype.Component;

import com.suseong01.bite.domain.common.service.S3FileStorageService;

import lombok.RequiredArgsConstructor;

/**
 * 파일 저장(S3)을 다른 도메인에 공개하는 common 도메인의 진입점. 업로드 로직은 Service 에 있고 여기서는 전달만 한다. FUNC-REVIEW-002
 */
@Component
@RequiredArgsConstructor
public class CommonStorageFacade {

	private final S3FileStorageService s3FileStorageService;

	/** 환경 접두사를 붙여 저장 키를 만든다. 새 객체의 키는 항상 이 메서드로 만든다 */
	public String buildKey(String path) {
		return s3FileStorageService.buildKey(path);
	}

	/** 바이트를 주어진 키로 업로드한다. S3 장애는 {@code SERVICE_UNAVAILABLE} */
	public void upload(String key, byte[] content, String contentType) {
		s3FileStorageService.upload(key, content, contentType);
	}

	/** 이미 올린 객체들을 삭제한다(실패해도 예외 없음). 전체 실패 시 보상용 */
	public void deleteQuietly(Collection<String> keys) {
		s3FileStorageService.deleteQuietly(keys);
	}

	/** 객체 하나를 삭제한다. S3 장애는 {@code SERVICE_UNAVAILABLE} */
	public void delete(String key) {
		s3FileStorageService.delete(key);
	}

	/** 저장 키를 응답용 전체 URL 로 만든다 */
	public String toUrl(String key) {
		return s3FileStorageService.toUrl(key);
	}
}
