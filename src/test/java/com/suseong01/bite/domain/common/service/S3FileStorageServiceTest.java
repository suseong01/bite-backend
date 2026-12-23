package com.suseong01.bite.domain.common.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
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
 * S3 저장 키 접두사와 객체 삭제. FUNC-REVIEW-002
 */
class S3FileStorageServiceTest {

	private final S3Client s3Client = mock(S3Client.class);
	private final S3FileStorageService service = serviceWithPrefix("");

	private S3FileStorageService serviceWithPrefix(String keyPrefix) {
		return new S3FileStorageService(s3Client,
			new StorageProperties("test-bucket", "ap-northeast-2", "https://cdn.test", keyPrefix));
	}

	@Test
	@DisplayName("접두사가 있으면 키 앞에 붙이고, 끝 슬래시가 없어도 채운다. 없으면 그대로 둔다")
	void buildsKeyWithPrefix() {
		assertThat(serviceWithPrefix("local/").buildKey("profiles/7/a.jpg")).isEqualTo("local/profiles/7/a.jpg");
		assertThat(serviceWithPrefix("local").buildKey("profiles/7/a.jpg")).isEqualTo("local/profiles/7/a.jpg");
		assertThat(serviceWithPrefix("").buildKey("profiles/7/a.jpg")).isEqualTo("profiles/7/a.jpg");
		assertThat(serviceWithPrefix(null).buildKey("profiles/7/a.jpg")).isEqualTo("profiles/7/a.jpg");
	}

	@Test
	@DisplayName("접두사가 있는 환경은 자기 접두사의 객체만 지운다")
	@SuppressWarnings("unchecked")
	void deletesOnlyOwnPrefix() {
		S3FileStorageService local = serviceWithPrefix("local/");

		local.delete("reviews/a.jpg");
		local.deleteQuietly(List.of("profiles/7/a.jpg"));
		verify(s3Client, never()).deleteObject(any(Consumer.class));

		local.delete("local/reviews/a.jpg");
		local.deleteQuietly(List.of("profiles/7/a.jpg", "local/profiles/7/a.jpg"));
		verify(s3Client, times(2)).deleteObject(any(Consumer.class));
	}

	@Test
	@DisplayName("공용 더미 사진은 접두사가 없는 환경에서도 지우지 않는다")
	@SuppressWarnings("unchecked")
	void neverDeletesSharedDummy() {
		service.delete("dummy/1/15.jpg");
		service.deleteQuietly(List.of("dummy/1/15.jpg"));

		verify(s3Client, never()).deleteObject(any(Consumer.class));
	}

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
