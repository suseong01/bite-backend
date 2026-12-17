package com.suseong01.bite.domain.review.dto;

/**
 * 리뷰 사진으로 허용하는 이미지 형식. 확장자·콘텐츠 타입과 매직바이트 판별을 가진다. FUNC-REVIEW-002
 * 파일 이름·Content-Type 헤더는 신뢰하지 않고 실제 바이트로 판별한다.
 */
public enum ReviewPhotoImageType {

	JPEG("jpg", "image/jpeg"),
	PNG("png", "image/png"),
	WEBP("webp", "image/webp");

	private final String extension;
	private final String contentType;

	ReviewPhotoImageType(String extension, String contentType) {
		this.extension = extension;
		this.contentType = contentType;
	}

	public String extension() {
		return extension;
	}

	public String contentType() {
		return contentType;
	}

	/**
	 * 바이트 앞부분의 매직넘버로 형식을 판별한다. 허용하지 않는 형식이면 {@code null}.
	 */
	public static ReviewPhotoImageType detect(byte[] d) {
		if (isJpeg(d)) {
			return JPEG;
		}
		if (isPng(d)) {
			return PNG;
		}
		if (isWebp(d)) {
			return WEBP;
		}
		return null;
	}

	private static boolean isJpeg(byte[] d) {
		return d.length >= 3 && (d[0] & 0xFF) == 0xFF && (d[1] & 0xFF) == 0xD8 && (d[2] & 0xFF) == 0xFF;
	}

	private static boolean isPng(byte[] d) {
		return d.length >= 8
			&& (d[0] & 0xFF) == 0x89 && d[1] == 'P' && d[2] == 'N' && d[3] == 'G'
			&& (d[4] & 0xFF) == 0x0D && (d[5] & 0xFF) == 0x0A && (d[6] & 0xFF) == 0x1A && (d[7] & 0xFF) == 0x0A;
	}

	private static boolean isWebp(byte[] d) {
		return d.length >= 12
			&& d[0] == 'R' && d[1] == 'I' && d[2] == 'F' && d[3] == 'F'
			&& d[8] == 'W' && d[9] == 'E' && d[10] == 'B' && d[11] == 'P';
	}
}
