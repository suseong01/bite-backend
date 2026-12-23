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

	private final S3Client s3Client;
	private final StorageProperties storageProperties;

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
			try {
				s3Client.deleteObject(b -> b.bucket(storageProperties.bucket()).key(key));
			} catch (SdkException e) {
				log.warn("[S3_DELETE_FAILED] key={}", key, e);
			}
		}
	}

	/**
	 * 객체 하나를 삭제한다. 없는 키는 S3 가 성공으로 처리한다. 실패를 알아야 하는 곳(미연결 사진 정리)에서 쓴다.
	 */
	public void delete(String key) {
		try {
			s3Client.deleteObject(b -> b.bucket(storageProperties.bucket()).key(key));
		} catch (SdkException e) {
			log.error("[S3_DELETE_FAILED] key={}", key, e);
			throw new BusinessException(GlobalErrorCode.SERVICE_UNAVAILABLE);
		}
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
