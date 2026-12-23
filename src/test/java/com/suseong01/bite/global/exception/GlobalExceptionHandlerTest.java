package com.suseong01.bite.global.exception;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import com.suseong01.bite.global.response.ApiResponse;

class GlobalExceptionHandlerTest {

	private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

	@Test
	void handleBusinessExceptionReturnsErrorCodeStatusAndBody() {
		ResponseEntity<ApiResponse<Void>> response = handler.handleBusinessException(
			new BusinessException(GlobalErrorCode.TOKEN_EXPIRED)
		);

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
		assertThat(response.getBody()).isNotNull();
		assertThat(response.getBody().success()).isFalse();
		assertThat(response.getBody().code()).isEqualTo("TOKEN_EXPIRED");
		assertThat(response.getBody().message()).isEqualTo("로그인이 만료되었습니다.");
		assertThat(response.getBody().data()).isNull();
	}

	@Test
	void handleBindExceptionReturnsInvalidInput() {
		BeanPropertyBindingResult bindingResult = new BeanPropertyBindingResult(new Object(), "target");
		bindingResult.addError(new FieldError("target", "rating", "invalid"));

		ResponseEntity<ApiResponse<Void>> response = handler.handleBindException(new BindException(bindingResult));

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
		assertThat(response.getBody()).isNotNull();
		assertThat(response.getBody().code()).isEqualTo("INVALID_INPUT");
	}

	@Test
	void handleTypeMismatchForLocalDateReturnsInvalidDateFormat() {
		MethodArgumentTypeMismatchException ex = new MethodArgumentTypeMismatchException(
			"2026-99-99", LocalDate.class, "date", null, null
		);

		ResponseEntity<ApiResponse<Void>> response = handler.handleTypeMismatch(ex);

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
		assertThat(response.getBody()).isNotNull();
		assertThat(response.getBody().code()).isEqualTo("INVALID_DATE_FORMAT");
	}

	@Test
	void handleUnsupportedMethodReturnsApiNotFound404() {
		ResponseEntity<ApiResponse<Void>> response = handler.handleApiNotFound(
			new HttpRequestMethodNotSupportedException("DELETE")
		);

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
		assertThat(response.getBody()).isNotNull();
		assertThat(response.getBody().code()).isEqualTo("API_NOT_FOUND");
	}

	@Test
	void handleMaxUploadSizeExceededReturns413() {
		ResponseEntity<ApiResponse<Void>> response = handler.handleMaxUploadSizeExceeded(
			new MaxUploadSizeExceededException(10L)
		);

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONTENT_TOO_LARGE);
		assertThat(response.getBody()).isNotNull();
		assertThat(response.getBody().code()).isEqualTo("FILE_TOO_LARGE");
	}

	@Test
	void handleSecurityExceptionsReturn401And403() {
		ResponseEntity<ApiResponse<Void>> unauthorized = handler.handleAuthenticationException(
			new BadCredentialsException("bad")
		);
		ResponseEntity<ApiResponse<Void>> forbidden = handler.handleAccessDeniedException(
			new AccessDeniedException("denied")
		);

		assertThat(unauthorized.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
		assertThat(unauthorized.getBody().code()).isEqualTo("UNAUTHORIZED");
		assertThat(forbidden.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
		assertThat(forbidden.getBody().code()).isEqualTo("FORBIDDEN");
	}

	@Test
	void handleStorageFailureAndUnexpectedExceptionsReturn503And500And4xxFallback() {
		ResponseEntity<ApiResponse<Void>> unavailable = handler.handleStorageFailure(
			new DataAccessResourceFailureException("db down")
		);
		ResponseEntity<ApiResponse<Void>> clientFallback = handler.handleUnexpectedException(
			new HttpMediaTypeNotSupportedException("unsupported")
		);
		ResponseEntity<ApiResponse<Void>> internal = handler.handleUnexpectedException(
			new RuntimeException("boom")
		);

		assertThat(unavailable.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
		assertThat(unavailable.getBody().code()).isEqualTo("SERVICE_UNAVAILABLE");
		assertThat(clientFallback.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
		assertThat(clientFallback.getBody().code()).isEqualTo("INVALID_INPUT");
		assertThat(internal.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
		assertThat(internal.getBody().code()).isEqualTo("INTERNAL_SERVER_ERROR");
	}

}
