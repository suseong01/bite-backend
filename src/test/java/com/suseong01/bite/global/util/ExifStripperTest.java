package com.suseong01.bite.global.util;

import static com.suseong01.bite.domain.review.ReviewPhotoImages.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * EXIF 제거(AC-REVIEW-002-02). 재인코딩 없이 메타데이터만 들어내고, 깨진 구조는 fail-closed 로 막는다. FUNC-REVIEW-002
 */
class ExifStripperTest {

	private static final byte[] EXIF_MARKER = "Exif".getBytes(StandardCharsets.US_ASCII);
	private static final byte[] GPS_TIFF = tiffWithGps();

	@Test
	@DisplayName("JPEG: 원본에는 GPS 가 읽히고, 제거본에는 GPS·EXIF 가 남지 않는다")
	void stripJpegRemovesGps() {
		byte[] original = jpegWithGps();
		assertThat(ExifReader.read(original).hasCoordinates()).isTrue();

		byte[] stripped = ExifStripper.strip(original);

		assertThat(ExifReader.read(stripped).hasCoordinates()).isFalse();
		assertThat(contains(stripped, EXIF_MARKER)).isFalse();
		assertThat(contains(stripped, GPS_TIFF)).isFalse();
		// SOI·EOI 는 유지한다
		assertThat(stripped[0] & 0xFF).isEqualTo(0xFF);
		assertThat(stripped[1] & 0xFF).isEqualTo(0xD8);
	}

	@Test
	@DisplayName("PNG: eXIf 청크를 들어내고 IHDR·IDAT·IEND 는 남긴다")
	void stripPngRemovesExifChunk() {
		byte[] stripped = ExifStripper.strip(pngWithGps());

		assertThat(contains(stripped, "eXIf".getBytes(StandardCharsets.US_ASCII))).isFalse();
		assertThat(contains(stripped, GPS_TIFF)).isFalse();
		assertThat(contains(stripped, "IHDR".getBytes(StandardCharsets.US_ASCII))).isTrue();
		assertThat(contains(stripped, "IDAT".getBytes(StandardCharsets.US_ASCII))).isTrue();
		assertThat(contains(stripped, "IEND".getBytes(StandardCharsets.US_ASCII))).isTrue();
	}

	@Test
	@DisplayName("WebP: EXIF 청크를 들어내고 VP8X 의 EXIF 플래그 비트를 끈다")
	void stripWebpRemovesExifChunkAndClearsFlag() {
		byte[] stripped = ExifStripper.strip(webpWithGps());

		assertThat(contains(stripped, "EXIF".getBytes(StandardCharsets.US_ASCII))).isFalse();
		assertThat(contains(stripped, GPS_TIFF)).isFalse();
		assertThat(contains(stripped, "VP8X".getBytes(StandardCharsets.US_ASCII))).isTrue();
		// VP8X payload 첫 바이트(flags)에서 EXIF(0x08) 비트가 꺼져 있어야 한다
		int vp8x = indexOf(stripped, "VP8X".getBytes(StandardCharsets.US_ASCII));
		byte flags = stripped[vp8x + 8]; // fourcc(4) + size(4) 다음이 payload
		assertThat(flags & 0x08).isZero();
	}

	@Test
	@DisplayName("WebP: RIFF 크기 필드가 실제 본문 크기와 맞게 다시 계산된다")
	void stripWebpFixesRiffSize() {
		byte[] stripped = ExifStripper.strip(webpWithGps());

		long riffSize = (stripped[4] & 0xFFL) | ((stripped[5] & 0xFFL) << 8)
			| ((stripped[6] & 0xFFL) << 16) | ((stripped[7] & 0xFFL) << 24);
		assertThat(riffSize).isEqualTo(stripped.length - 8L);
	}

	@Test
	@DisplayName("지원하지 않는 형식은 예외로 막는다(fail-closed)")
	void unsupportedThrows() {
		assertThatThrownBy(() -> ExifStripper.strip(gif()))
			.isInstanceOf(IllegalStateException.class);
	}

	private static int indexOf(byte[] haystack, byte[] needle) {
		outer:
		for (int i = 0; i <= haystack.length - needle.length; i++) {
			for (int j = 0; j < needle.length; j++) {
				if (haystack[i + j] != needle[j]) {
					continue outer;
				}
			}
			return i;
		}
		return -1;
	}
}
