package com.suseong01.bite.domain.auth.service;

import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import com.suseong01.bite.domain.auth.dto.AuthProfileImageResponse;
import com.suseong01.bite.domain.common.facade.CommonStorageFacade;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.GlobalErrorCode;
import com.suseong01.bite.global.util.ExifStripper;
import com.suseong01.bite.global.util.ImageType;

import lombok.RequiredArgsConstructor;

/**
 * 프로필 사진 변경·삭제. 파일 검증 → EXIF 제거 → S3 업로드 → DB 갱신 → 예전 객체 삭제. FUNC-AUTH-013
 */
@Service
@RequiredArgsConstructor
public class AuthProfileImageService {

	private static final long MAX_FILE_SIZE = 10L * 1024 * 1024;
	private static final Set<String> EXTENSIONS = Set.of("jpg", "jpeg", "png", "webp");

	private final CommonStorageFacade storageFacade;
	private final AuthProfileImageWriter writer;

	/** FUNC-AUTH-013: 새 키로 올리고 DB 를 바꾼 뒤에 예전 객체를 지운다. */
	public AuthProfileImageResponse change(Long memberId, List<MultipartFile> files) {
		if (files == null || files.size() != 1 || files.get(0).isEmpty()) {
			throw new BusinessException(GlobalErrorCode.INVALID_INPUT);
		}
		MultipartFile file = files.get(0);
		if (file.getSize() > MAX_FILE_SIZE) {
			throw new BusinessException(GlobalErrorCode.FILE_TOO_LARGE);
		}
		byte[] bytes = readBytes(file);
		ImageType type = detectType(file.getOriginalFilename(), bytes);
		byte[] stripped = stripExif(bytes);

		String key = storageFacade.buildKey("profiles/%d/%s.%s".formatted(memberId,
			UUID.randomUUID().toString().replace("-", ""), type.extension()));
		upload(key, stripped, type);

		String oldKey;
		try {
			oldKey = writer.replaceKey(memberId, key);
		} catch (RuntimeException e) {
			// DB 가 새 키를 가리키지 않으므로 방금 올린 객체를 지운다.
			storageFacade.deleteQuietly(List.of(key));
			throw e;
		}
		deleteOld(oldKey);
		return new AuthProfileImageResponse(storageFacade.toUrl(key));
	}

	/** FUNC-AUTH-013: 기본 이미지로 되돌린다. 사진이 없어도 성공이다. */
	public void delete(Long memberId) {
		deleteOld(writer.replaceKey(memberId, null));
	}

	private void deleteOld(String oldKey) {
		if (oldKey != null) {
			storageFacade.deleteQuietly(List.of(oldKey));
		}
	}

	/** 확장자와 파일 시그니처를 모두 확인한다. 저장 형식은 시그니처를 따른다. */
	private ImageType detectType(String filename, byte[] bytes) {
		String extension = StringUtils.getFilenameExtension(filename);
		ImageType type = ImageType.detect(bytes);
		if (extension == null || !EXTENSIONS.contains(extension.toLowerCase(Locale.ROOT)) || type == null) {
			throw new BusinessException(GlobalErrorCode.UNSUPPORTED_FILE_TYPE);
		}
		return type;
	}

	private byte[] readBytes(MultipartFile file) {
		try {
			return file.getBytes();
		} catch (IOException e) {
			throw new BusinessException(GlobalErrorCode.SERVICE_UNAVAILABLE);
		}
	}

	private byte[] stripExif(byte[] bytes) {
		try {
			return ExifStripper.strip(bytes);
		} catch (IllegalStateException e) {
			// 구조가 깨진 파일은 위치 정보를 지웠다고 보장할 수 없어 받지 않는다.
			throw new BusinessException(GlobalErrorCode.UNSUPPORTED_FILE_TYPE);
		}
	}

	/** S3 업로드 실패는 이 API 명세에 따라 EXTERNAL_API_ERROR 로 알린다. */
	private void upload(String key, byte[] content, ImageType type) {
		try {
			storageFacade.upload(key, content, type.contentType());
		} catch (BusinessException e) {
			throw new BusinessException(GlobalErrorCode.EXTERNAL_API_ERROR);
		}
	}
}
