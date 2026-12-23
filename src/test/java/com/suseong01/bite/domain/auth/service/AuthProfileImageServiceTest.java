package com.suseong01.bite.domain.auth.service;

import static com.suseong01.bite.domain.auth.AuthMyTestFixtures.*;
import static com.suseong01.bite.domain.review.ReviewPhotoImages.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import java.util.List;

import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import com.suseong01.bite.domain.auth.exception.AuthErrorCode;
import com.suseong01.bite.domain.common.facade.CommonStorageFacade;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.ErrorCode;
import com.suseong01.bite.global.exception.GlobalErrorCode;

/**
 * FUNC-AUTH-013 프로필 사진 변경·삭제의 수용 기준. DB 와 S3 는 가짜를 쓴다.
 */
class AuthProfileImageServiceTest {

	private static final Long ID = 7L;
	private static final String OLD_KEY = "profiles/7/old.jpg";

	private final FakeAuthMyMapper mapper = new FakeAuthMyMapper();
	private final CommonStorageFacade storageFacade = mock(CommonStorageFacade.class);
	private final AuthProfileImageService service = new AuthProfileImageService(storageFacade,
		new AuthProfileImageWriter(mapper));

	private FakeMember me;

	@BeforeEach
	void setUp() {
		me = mapper.put(new FakeMember(ID, "bite@example.com", "라멘러버", null));
		when(storageFacade.buildKey(anyString())).thenAnswer(invocation -> invocation.getArgument(0));
		when(storageFacade.toUrl(anyString()))
			.thenAnswer(invocation -> "https://cdn.bite.example/" + invocation.getArgument(0));
	}

	private static MultipartFile file(String name, byte[] content) {
		return new MockMultipartFile("file", name, "image/jpeg", content);
	}

	private void assertError(ThrowingCallable call, ErrorCode expected) {
		assertThatThrownBy(call).isInstanceOfSatisfying(BusinessException.class,
			e -> assertThat(e.getErrorCode()).isEqualTo(expected));
	}

	@Test
	@DisplayName("AC-AUTH-013-01, 03: 올리면 새 키를 저장해 전체 URL 을 주고 예전 객체를 지운다")
	void changeReplacesImage() {
		me.profileImageKey = OLD_KEY;

		String url = service.change(ID, List.of(file("me.JPG", jpegNoExif()))).profileImageUrl();

		assertThat(me.profileImageKey).matches("profiles/7/[0-9a-f]{32}\\.jpg");
		assertThat(url).isEqualTo("https://cdn.bite.example/" + me.profileImageKey);
		verify(storageFacade).upload(eq(me.profileImageKey), any(), eq("image/jpeg"));
		verify(storageFacade).deleteQuietly(List.of(OLD_KEY));
	}

	@Test
	@DisplayName("FUNC-AUTH-013: 환경 접두사가 붙은 키로 올리고 DB 에도 같은 키를 저장한다")
	void changeUsesKeyPrefix() {
		when(storageFacade.buildKey(anyString())).thenAnswer(invocation -> "local/" + invocation.getArgument(0));

		service.change(ID, List.of(file("me.jpg", jpegNoExif())));

		assertThat(me.profileImageKey).matches("local/profiles/7/[0-9a-f]{32}\\.jpg");
		verify(storageFacade).upload(eq(me.profileImageKey), any(), eq("image/jpeg"));
	}

	@Test
	@DisplayName("AC-AUTH-013-02: 저장하는 사진에는 EXIF 위치 정보가 없다")
	void uploadedImageHasNoExif() {
		byte[] original = jpegWithGps();

		service.change(ID, List.of(file("me.jpg", original)));

		ArgumentCaptor<byte[]> uploaded = ArgumentCaptor.forClass(byte[].class);
		verify(storageFacade).upload(anyString(), uploaded.capture(), anyString());
		assertThat(contains(original, "Exif".getBytes())).isTrue();
		assertThat(contains(uploaded.getValue(), "Exif".getBytes())).isFalse();
	}

	@Test
	@DisplayName("AC-AUTH-013-04: 10MB 초과, gif, 허용하지 않는 확장자는 거절한다")
	void rejectsInvalidFiles() {
		assertError(() -> service.change(ID, List.of(file("me.jpg", new byte[10 * 1024 * 1024 + 1]))),
			GlobalErrorCode.FILE_TOO_LARGE);
		assertError(() -> service.change(ID, List.of(file("me.jpg", gif()))), GlobalErrorCode.UNSUPPORTED_FILE_TYPE);
		assertError(() -> service.change(ID, List.of(file("me.gif", jpegNoExif()))),
			GlobalErrorCode.UNSUPPORTED_FILE_TYPE);
		assertError(() -> service.change(ID, List.of(file("me", jpegNoExif()))),
			GlobalErrorCode.UNSUPPORTED_FILE_TYPE);
		verify(storageFacade, never()).upload(anyString(), any(), anyString());
	}

	@Test
	@DisplayName("파일이 없거나 비었거나 2개 이상이면 INVALID_INPUT")
	void rejectsWrongFileCount() {
		MultipartFile valid = file("me.jpg", jpegNoExif());

		assertError(() -> service.change(ID, List.of()), GlobalErrorCode.INVALID_INPUT);
		assertError(() -> service.change(ID, List.of(file("me.jpg", new byte[0]))), GlobalErrorCode.INVALID_INPUT);
		assertError(() -> service.change(ID, List.of(valid, valid)), GlobalErrorCode.INVALID_INPUT);
	}

	@Test
	@DisplayName("S3 업로드에 실패하면 EXTERNAL_API_ERROR 이고 DB 는 그대로다")
	void uploadFailureKeepsDatabase() {
		me.profileImageKey = OLD_KEY;
		doThrow(new BusinessException(GlobalErrorCode.SERVICE_UNAVAILABLE))
			.when(storageFacade).upload(anyString(), any(), anyString());

		assertError(() -> service.change(ID, List.of(file("me.jpg", jpegNoExif()))),
			GlobalErrorCode.EXTERNAL_API_ERROR);
		assertThat(me.profileImageKey).isEqualTo(OLD_KEY);
	}

	@Test
	@DisplayName("DB 갱신에 실패하면 새로 올린 객체를 지운다")
	void databaseFailureDeletesNewObject() {
		me.status = "WITHDRAWN";

		assertError(() -> service.change(ID, List.of(file("me.jpg", jpegNoExif()))),
			AuthErrorCode.MEMBER_NOT_FOUND);

		ArgumentCaptor<String> key = ArgumentCaptor.forClass(String.class);
		verify(storageFacade).upload(key.capture(), any(), anyString());
		verify(storageFacade).deleteQuietly(List.of(key.getValue()));
	}

	@Test
	@DisplayName("AC-AUTH-013-05: 삭제하면 키가 비고, 사진이 없을 때 다시 삭제해도 성공한다")
	void deleteIsIdempotent() {
		me.profileImageKey = OLD_KEY;

		service.delete(ID);
		service.delete(ID);

		assertThat(me.profileImageKey).isNull();
		verify(storageFacade, times(1)).deleteQuietly(List.of(OLD_KEY));
	}
}
