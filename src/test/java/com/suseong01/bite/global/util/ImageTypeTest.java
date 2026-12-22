package com.suseong01.bite.global.util;

import static com.suseong01.bite.domain.review.ReviewPhotoImages.*;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 매직바이트로 허용 형식(jpg·png·webp)을 판별한다. FUNC-REVIEW-002
 */
class ImageTypeTest {

	@Test
	@DisplayName("jpg·png·webp 를 판별한다")
	void detectsSupported() {
		assertThat(ImageType.detect(jpegNoExif())).isEqualTo(ImageType.JPEG);
		assertThat(ImageType.detect(pngWithGps())).isEqualTo(ImageType.PNG);
		assertThat(ImageType.detect(webpWithGps())).isEqualTo(ImageType.WEBP);
	}

	@Test
	@DisplayName("허용하지 않는 형식(gif 등)은 null")
	void rejectsUnsupported() {
		assertThat(ImageType.detect(gif())).isNull();
		assertThat(ImageType.detect(new byte[] {0, 1, 2, 3})).isNull();
	}

	@Test
	@DisplayName("확장자·콘텐츠 타입이 형식과 맞는다")
	void extensionsAndContentTypes() {
		assertThat(ImageType.JPEG.extension()).isEqualTo("jpg");
		assertThat(ImageType.JPEG.contentType()).isEqualTo("image/jpeg");
		assertThat(ImageType.PNG.contentType()).isEqualTo("image/png");
		assertThat(ImageType.WEBP.contentType()).isEqualTo("image/webp");
	}
}
