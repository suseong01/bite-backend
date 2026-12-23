package com.suseong01.bite.domain.auth.controller;

import static com.suseong01.bite.domain.auth.AuthMyTestFixtures.*;
import static com.suseong01.bite.domain.review.ReviewPhotoImages.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.suseong01.bite.domain.auth.service.AuthProfileImageService;
import com.suseong01.bite.domain.auth.service.AuthProfileImageWriter;
import com.suseong01.bite.domain.common.facade.CommonStorageFacade;
import com.suseong01.bite.global.exception.GlobalExceptionHandler;
import com.suseong01.bite.global.security.LoginMember;

/**
 * API-AUTH-015, API-AUTH-016 의 경로, 응답 JSON, 파일 파트 검증. 보안 필터 없이 컨트롤러만 확인한다.
 */
class AuthProfileImageControllerTest {

	private static final String PATH = "/api/me/profile-image";

	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		FakeAuthMyMapper mapper = new FakeAuthMyMapper();
		mapper.put(new FakeMember(7L, "bite@example.com", "라멘러버", null));
		CommonStorageFacade storageFacade = mock(CommonStorageFacade.class);
		when(storageFacade.buildKey(anyString())).thenAnswer(invocation -> invocation.getArgument(0));
		when(storageFacade.toUrl(anyString())).thenReturn("https://cdn.bite.example/profiles/7/a.jpg");
		AuthProfileImageService service = new AuthProfileImageService(storageFacade,
			new AuthProfileImageWriter(mapper));

		SecurityContextHolder.getContext()
			.setAuthentication(new UsernamePasswordAuthenticationToken(new LoginMember(7L, "USER"), null, List.of()));

		mockMvc = MockMvcBuilders.standaloneSetup(new AuthProfileImageController(service))
			.setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
			.setControllerAdvice(new GlobalExceptionHandler())
			.build();
	}

	@AfterEach
	void tearDown() {
		SecurityContextHolder.clearContext();
	}

	private static MockMultipartFile jpeg() {
		return new MockMultipartFile("file", "me.jpg", "image/jpeg", jpegNoExif());
	}

	@Test
	@DisplayName("API-AUTH-015: PUT 은 새 사진의 URL 을 준다")
	void change() throws Exception {
		mockMvc.perform(multipart(HttpMethod.PUT, PATH).file(jpeg()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.success").value(true))
			.andExpect(jsonPath("$.data.profileImageUrl").value("https://cdn.bite.example/profiles/7/a.jpg"));
	}

	@Test
	@DisplayName("API-AUTH-015: file 파트가 없거나 2개면 INVALID_INPUT")
	void wrongFilePart() throws Exception {
		mockMvc.perform(multipart(HttpMethod.PUT, PATH))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("INVALID_INPUT"));
		mockMvc.perform(multipart(HttpMethod.PUT, PATH).file(jpeg()).file(jpeg()))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("INVALID_INPUT"));
	}

	@Test
	@DisplayName("API-AUTH-016: DELETE 는 사진이 없어도 data=null 로 성공한다")
	void remove() throws Exception {
		mockMvc.perform(delete(PATH))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.success").value(true))
			.andExpect(jsonPath("$.data").isEmpty());
	}
}
