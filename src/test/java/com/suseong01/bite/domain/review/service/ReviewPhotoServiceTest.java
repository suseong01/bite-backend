package com.suseong01.bite.domain.review.service;

import static com.suseong01.bite.domain.review.ReviewPhotoImages.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import com.suseong01.bite.domain.common.facade.CommonStorageFacade;
import com.suseong01.bite.domain.review.dto.ReviewPhotoUploadResponse;
import com.suseong01.bite.domain.review.exception.ReviewErrorCode;
import com.suseong01.bite.domain.store.dto.StoreLocation;
import com.suseong01.bite.domain.store.dto.StoreStatus;
import com.suseong01.bite.domain.store.facade.StoreFacade;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.ErrorCode;
import com.suseong01.bite.global.exception.GlobalErrorCode;
import com.suseong01.bite.global.security.MemberSanctionChecker;

/**
 * 리뷰 사진 업로드 서비스. 검증·위치 판정·EXIF 제거 저장·실패 롤백. FUNC-REVIEW-002
 */
class ReviewPhotoServiceTest {

	private static final long MEMBER_ID = 7L;
	private static final long STORE_ID = 1024L;

	private MemberSanctionChecker sanctionChecker;
	private StoreFacade storeFacade;
	private CommonStorageFacade storageFacade;
	private FakeReviewPhotoMapper mapper;
	private ReviewPhotoService service;

	@BeforeEach
	void setUp() {
		sanctionChecker = mock(MemberSanctionChecker.class);
		storeFacade = mock(StoreFacade.class);
		storageFacade = mock(CommonStorageFacade.class);
		mapper = new FakeReviewPhotoMapper();
		when(storageFacade.buildKey(anyString())).thenAnswer(inv -> inv.getArgument(0));
		when(storageFacade.toUrl(anyString())).thenAnswer(inv -> "https://cdn.bite.example/" + inv.getArgument(0));
		openStoreAt(37.0, 127.0);
		service = new ReviewPhotoService(sanctionChecker, storeFacade, storageFacade,
			new ReviewPhotoWriter(mapper), new ReviewPhotoProperties(500));
	}

	private void openStoreAt(Double lat, Double lng) {
		when(storeFacade.findLocation(STORE_ID))
			.thenReturn(Optional.of(StoreLocation.builder().status(StoreStatus.OPEN).lat(lat).lng(lng).build()));
	}

	private MockMultipartFile file(byte[] bytes) {
		return new MockMultipartFile("files", "photo", "image/jpeg", bytes);
	}

	private ReviewPhotoUploadResponse upload(List<MultipartFile> files) {
		return service.upload(MEMBER_ID, STORE_ID, files);
	}

	@Test
	@DisplayName("제재 중인 회원은 MEMBER_SANCTIONED 로 막고 업로드하지 않는다")
	void sanctioned() {
		when(sanctionChecker.isSanctioned(MEMBER_ID)).thenReturn(true);

		assertError(() -> upload(List.of(file(jpegNoExif()))), GlobalErrorCode.MEMBER_SANCTIONED);
		verify(storageFacade, never()).upload(anyString(), any(), anyString());
		assertThat(mapper.inserted).isEmpty();
	}

	@Test
	@DisplayName("files 가 없으면 INVALID_INPUT")
	void emptyFiles() {
		assertError(() -> upload(List.of()), GlobalErrorCode.INVALID_INPUT);
	}

	@Test
	@DisplayName("11장이면 PHOTO_LIMIT_EXCEEDED, 업로드하지 않는다")
	void tooManyPhotos() {
		List<MultipartFile> files = new java.util.ArrayList<>();
		for (int i = 0; i < 11; i++) {
			files.add(file(jpegNoExif()));
		}
		assertError(() -> upload(files), ReviewErrorCode.PHOTO_LIMIT_EXCEEDED);
		verify(storageFacade, never()).upload(anyString(), any(), anyString());
	}

	@Test
	@DisplayName("10MB 초과 파일은 FILE_TOO_LARGE")
	void fileTooLarge() {
		byte[] big = new byte[10 * 1024 * 1024 + 1];
		big[0] = (byte) 0xFF;
		big[1] = (byte) 0xD8;
		big[2] = (byte) 0xFF;
		assertError(() -> upload(List.of(file(big))), GlobalErrorCode.FILE_TOO_LARGE);
	}

	@Test
	@DisplayName("허용하지 않는 형식(gif)은 UNSUPPORTED_FILE_TYPE")
	void unsupportedType() {
		assertError(() -> upload(List.of(file(gif()))), GlobalErrorCode.UNSUPPORTED_FILE_TYPE);
	}

	@Test
	@DisplayName("없는 가게는 STORE_NOT_FOUND")
	void storeNotFound() {
		when(storeFacade.findLocation(STORE_ID)).thenReturn(Optional.empty());
		assertError(() -> upload(List.of(file(jpegNoExif()))), ReviewErrorCode.STORE_NOT_FOUND);
	}

	@Test
	@DisplayName("폐업한 가게는 STORE_CLOSED")
	void storeClosed() {
		when(storeFacade.findLocation(STORE_ID))
			.thenReturn(Optional.of(StoreLocation.builder().status(StoreStatus.CLOSED).lat(37.0).lng(127.0).build()));
		assertError(() -> upload(List.of(file(jpegNoExif()))), ReviewErrorCode.STORE_CLOSED);
	}

	@Test
	@DisplayName("반경 안에서 찍은 사진은 geoVerified=true, photoId·url 을 돌려주고 행을 저장한다")
	void successGeoVerified() {
		ReviewPhotoUploadResponse response = upload(List.of(file(jpegWithGps())));

		assertThat(response.items()).hasSize(1);
		ReviewPhotoUploadResponse.Item item = response.items().get(0);
		assertThat(item.geoVerified()).isTrue();
		assertThat(item.photoId()).isNotNull();
		assertThat(item.url()).startsWith("https://cdn.bite.example/reviews/");
		assertThat(mapper.inserted).hasSize(1);
		assertThat(mapper.inserted.get(0).isGeoVerified()).isTrue();
		assertThat(mapper.inserted.get(0).getStoreId()).isEqualTo(STORE_ID);
		verify(storageFacade).upload(anyString(), any(), anyString());
	}

	@Test
	@DisplayName("환경 접두사가 붙은 키로 올리고 DB 에도 같은 키를 저장한다")
	void usesKeyPrefix() {
		when(storageFacade.buildKey(anyString())).thenAnswer(inv -> "local/" + inv.getArgument(0));

		upload(List.of(file(jpegNoExif())));

		String key = mapper.inserted.get(0).getImageKey();
		assertThat(key).matches("local/reviews/\\d{4}/\\d{2}/[0-9a-f]{32}\\.jpg");
		ArgumentCaptor<String> uploaded = ArgumentCaptor.forClass(String.class);
		verify(storageFacade).upload(uploaded.capture(), any(), anyString());
		assertThat(uploaded.getValue()).isEqualTo(key);
	}

	@Test
	@DisplayName("EXIF 가 없는 사진은 geoVerified=false")
	void noExifIsNotVerified() {
		ReviewPhotoUploadResponse response = upload(List.of(file(jpegNoExif())));

		assertThat(response.items().get(0).geoVerified()).isFalse();
		assertThat(response.items().get(0).takenAt()).isNull();
	}

	@Test
	@DisplayName("가게 좌표가 없으면 사진에 GPS 가 있어도 geoVerified=false(면제)")
	void storeWithoutCoordinatesIsNotVerified() {
		openStoreAt(null, null);

		ReviewPhotoUploadResponse response = upload(List.of(file(jpegWithGps())));

		assertThat(response.items().get(0).geoVerified()).isFalse();
	}

	@Test
	@DisplayName("DB 저장이 실패하면 이미 올린 S3 객체를 지우고 전체 실패한다(AC-REVIEW-002-04)")
	void rollbackDeletesUploaded() {
		mapper.failAt = 2; // 2장 중 두 번째 INSERT 에서 실패

		assertThatThrownBy(() -> upload(List.of(file(jpegWithGps()), file(jpegNoExif()))))
			.isInstanceOf(RuntimeException.class);

		ArgumentCaptor<String> uploaded = ArgumentCaptor.forClass(String.class);
		verify(storageFacade, org.mockito.Mockito.times(2)).upload(uploaded.capture(), any(), anyString());
		verify(storageFacade).deleteQuietly(uploaded.getAllValues());
	}

	@Test
	@DisplayName("업로드 도중 실패하면 그때까지 올린 객체를 지운다")
	void uploadFailureDeletesAlreadyUploaded() {
		ArgumentCaptor<String> uploaded = ArgumentCaptor.forClass(String.class);
		doThrow(new BusinessException(GlobalErrorCode.SERVICE_UNAVAILABLE))
			.when(storageFacade).upload(anyString(), any(), anyString());

		assertError(() -> upload(List.of(file(jpegWithGps()))), GlobalErrorCode.SERVICE_UNAVAILABLE);

		verify(storageFacade).deleteQuietly(any());
		assertThat(mapper.inserted).isEmpty();
	}

	private void assertError(org.assertj.core.api.ThrowableAssert.ThrowingCallable callable, ErrorCode expected) {
		assertThatThrownBy(callable)
			.isInstanceOfSatisfying(BusinessException.class,
				e -> assertThat(e.getErrorCode()).isEqualTo(expected));
	}
}
