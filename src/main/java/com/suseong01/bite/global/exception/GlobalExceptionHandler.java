package com.suseong01.bite.global.exception;

import java.time.LocalDate;
import java.util.List;

import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.ErrorResponse;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import com.suseong01.bite.global.response.ApiResponse;

/**
 * 전역 예외 처리기. 모든 API 에러 응답은 이 클래스 한 곳에서만 생성한다.
 * 4xx 로그에는 예외 종류와 필드·파라미터 이름만 남기고 요청 값·토큰 등 민감 정보는 남기지 않는다.
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

	@ExceptionHandler(BusinessException.class)
	public ResponseEntity<ApiResponse<Void>> handleBusinessException(BusinessException e) {
		ErrorCode errorCode = e.getErrorCode();
		if (errorCode.getStatus().is5xxServerError()) {
			log.error("[BUSINESS] code={}", errorCode.getCode(), e);
		} else {
			log.warn("[BUSINESS] code={}", errorCode.getCode());
		}
		return toResponse(errorCode);
	}

	@ExceptionHandler({ MethodArgumentNotValidException.class, BindException.class })
	public ResponseEntity<ApiResponse<Void>> handleBindException(BindException e) {
		List<String> fields = e.getBindingResult().getFieldErrors().stream()
			.map(FieldError::getField)
			.toList();
		log.warn("[INVALID_INPUT] fields={}", fields);
		return toResponse(GlobalErrorCode.INVALID_INPUT);
	}

	@ExceptionHandler({
		ConstraintViolationException.class,
		HandlerMethodValidationException.class,
		MissingServletRequestParameterException.class,
		HttpMessageNotReadableException.class
	})
	public ResponseEntity<ApiResponse<Void>> handleInvalidInput(Exception e) {
		log.warn("[INVALID_INPUT] type={}", e.getClass().getSimpleName());
		return toResponse(GlobalErrorCode.INVALID_INPUT);
	}

	@ExceptionHandler(MethodArgumentTypeMismatchException.class)
	public ResponseEntity<ApiResponse<Void>> handleTypeMismatch(MethodArgumentTypeMismatchException e) {
		log.warn("[INVALID_INPUT] parameter={}", e.getName());
		if (LocalDate.class.equals(e.getRequiredType())) {
			return toResponse(GlobalErrorCode.INVALID_DATE_FORMAT);
		}
		return toResponse(GlobalErrorCode.INVALID_INPUT);
	}

	@ExceptionHandler({
		NoResourceFoundException.class,
		HttpRequestMethodNotSupportedException.class
	})
	public ResponseEntity<ApiResponse<Void>> handleApiNotFound(Exception e) {
		log.warn("[API_NOT_FOUND] type={}", e.getClass().getSimpleName());
		return toResponse(GlobalErrorCode.API_NOT_FOUND);
	}

	@ExceptionHandler(MaxUploadSizeExceededException.class)
	public ResponseEntity<ApiResponse<Void>> handleMaxUploadSizeExceeded(MaxUploadSizeExceededException e) {
		log.warn("[FILE_TOO_LARGE]");
		return toResponse(GlobalErrorCode.FILE_TOO_LARGE);
	}

	@ExceptionHandler(AuthenticationException.class)
	public ResponseEntity<ApiResponse<Void>> handleAuthenticationException(AuthenticationException e) {
		log.warn("[UNAUTHORIZED] type={}", e.getClass().getSimpleName());
		return toResponse(GlobalErrorCode.UNAUTHORIZED);
	}

	@ExceptionHandler(AccessDeniedException.class)
	public ResponseEntity<ApiResponse<Void>> handleAccessDeniedException(AccessDeniedException e) {
		log.warn("[FORBIDDEN]");
		return toResponse(GlobalErrorCode.FORBIDDEN);
	}

	@ExceptionHandler(DataAccessResourceFailureException.class)
	public ResponseEntity<ApiResponse<Void>> handleStorageFailure(DataAccessResourceFailureException e) {
		log.error("[SERVICE_UNAVAILABLE] type={}", e.getClass().getName(), e);
		return toResponse(GlobalErrorCode.SERVICE_UNAVAILABLE);
	}

	@ExceptionHandler(Exception.class)
	public ResponseEntity<ApiResponse<Void>> handleUnexpectedException(Exception e) {
		if (e instanceof ErrorResponse er && er.getStatusCode().is4xxClientError()) {
			log.warn("[INVALID_INPUT] type={}", e.getClass().getSimpleName());
			return toResponse(GlobalErrorCode.INVALID_INPUT);
		}
		log.error("[INTERNAL_SERVER_ERROR] type={}", e.getClass().getName(), e);
		return toResponse(GlobalErrorCode.INTERNAL_SERVER_ERROR);
	}

	private ResponseEntity<ApiResponse<Void>> toResponse(ErrorCode errorCode) {
		return ResponseEntity.status(errorCode.getStatus())
			.body(ApiResponse.error(errorCode));
	}

}
