package com.suseong01.bite.domain.common.service;

import java.util.Collection;

import org.springframework.stereotype.Service;

import com.suseong01.bite.global.config.StorageProperties;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.GlobalErrorCode;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

/**
 * S3 파일 업로드·삭제. 도메인 공통 기능이라 common 도메인이 가지고, 다른 도메인은 {@link com.suseong01.bite.domain.common.facade.CommonStorageFacade} 로만 쓴다.
 * S3 장애는 공통 규약에 따라 {@code SERVICE_UNAVAILABLE} 로 올린다. FUNC-REVIEW-002
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class S3FileStorageService {

	/** 여러 리뷰가 같이 쓰는 더미 사진 경로. 어느 환경에서도 지우지 않는다 */
	private static final String SHARED_DUMMY_PREFIX = "dummy/";

	private final S3Client s3Client;
	private final StorageProperties storageProperties;

	/**
	 * 환경 접두사를 붙여 저장 키를 만든다. DB 에도 이 키를 그대로 저장한다. FUNC-AUTH-013, FUNC-REVIEW-002
	 */
	public String buildKey(String path) {
		return storageProperties.keyPrefix() + path;
	}

	/**
	 * 바이트를 주어진 키로 업로드한다.
	 */
	public void upload(String key, byte[] content, String contentType) {
		try {
			PutObjectRequest request = PutObjectRequest.builder()
				.bucket(storageProperties.bucket())
				.key(key)
				.contentType(contentType)
				.contentLength((long) content.length)
				.build();
			s3Client.putObject(request, RequestBody.fromBytes(content));
		} catch (SdkException e) {
			log.error("[S3_UPLOAD_FAILED] key={}", key, e);
			throw new BusinessException(GlobalErrorCode.SERVICE_UNAVAILABLE);
		}
	}

	/**
	 * 이미 올린 객체들을 삭제한다. 보상(롤백) 용도라 실패해도 예외를 올리지 않고 로그만 남긴다.
	 */
	public void deleteQuietly(Collection<String> keys) {
		for (String key : keys) {
			if (!isDeletable(key)) {
				continue;
			}
			try {
				s3Client.deleteObject(b -> b.bucket(storageProperties.bucket()).key(key));
			} catch (SdkException e) {
				log.warn("[S3_DELETE_FAILED] key={}", key, e);
			}
		}
	}

	/**
	 * 객체 하나를 삭제한다. 없는 키는 S3 가 성공으로 처리한다. 실패를 알아야 하는 곳(미연결 사진 정리)에서 쓴다.
	 * 지울 수 없는 키는 건너뛰고 성공으로 본다.
	 */
	public void delete(String key) {
		if (!isDeletable(key)) {
			return;
		}
		try {
			s3Client.deleteObject(b -> b.bucket(storageProperties.bucket()).key(key));
		} catch (SdkException e) {
			log.error("[S3_DELETE_FAILED] key={}", key, e);
			throw new BusinessException(GlobalErrorCode.SERVICE_UNAVAILABLE);
		}
	}

	/** 공용 더미 사진과 다른 환경이 올린 객체는 지우지 않는다 */
	private boolean isDeletable(String key) {
		if (key.startsWith(SHARED_DUMMY_PREFIX) || !key.startsWith(storageProperties.keyPrefix())) {
			log.info("[S3_DELETE_SKIPPED] key={}", key);
			return false;
		}
		return true;
	}

	/**
	 * 저장 키를 응답용 전체 URL 로 만든다.
	 */
	public String toUrl(String key) {
		String base = storageProperties.publicBaseUrl();
		if (base != null && base.endsWith("/")) {
			base = base.substring(0, base.length() - 1);
		}
		return base + "/" + key;
	}
}
