package com.suseong01.bite.domain.common.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.function.Consumer;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.suseong01.bite.global.config.StorageProperties;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.GlobalErrorCode;

import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;

/**
 * S3 객체 삭제. FUNC-REVIEW-002
 */
class S3FileStorageServiceTest {

	private final S3Client s3Client = mock(S3Client.class);
	private final S3FileStorageService service = new S3FileStorageService(s3Client,
		new StorageProperties("test-bucket", "ap-northeast-2", "https://cdn.test"));

	@Test
	@DisplayName("설정된 버킷에서 키의 객체를 지운다")
	@SuppressWarnings("unchecked")
	void deletesObject() {
		service.delete("reviews/a.jpg");

		ArgumentCaptor<Consumer<DeleteObjectRequest.Builder>> captor = ArgumentCaptor.forClass(Consumer.class);
		verify(s3Client).deleteObject(captor.capture());
		DeleteObjectRequest request = DeleteObjectRequest.builder().applyMutation(captor.getValue()).build();
		assertThat(request.bucket()).isEqualTo("test-bucket");
		assertThat(request.key()).isEqualTo("reviews/a.jpg");
	}

	@Test
	@DisplayName("S3 장애는 SERVICE_UNAVAILABLE 로 올린다")
	@SuppressWarnings("unchecked")
	void failureIsThrown() {
		when(s3Client.deleteObject(any(Consumer.class))).thenThrow(SdkClientException.create("boom"));

		assertThatThrownBy(() -> service.delete("reviews/a.jpg"))
			.isInstanceOfSatisfying(BusinessException.class,
				e -> assertThat(e.getErrorCode()).isEqualTo(GlobalErrorCode.SERVICE_UNAVAILABLE));
	}
}
