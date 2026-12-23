package com.suseong01.bite.global.util;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Set;

/**
 * 사진에서 위치 정보를 포함한 메타데이터를 제거한다. 재인코딩·리사이즈 없이 세그먼트/청크 단위로만 들어낸다. FUNC-REVIEW-002
 * GPS 는 어디에도 저장하지 않는다는 요구(AC-REVIEW-002-02)를 위해 fail-closed 로 동작한다:
 * 구조가 깨져 있으면 원본을 그대로 돌려주지 않고 {@link IllegalStateException} 을 던진다.
 */
public final class ExifStripper {

	/** 제거할 PNG 청크(EXIF·텍스트·시각). 색·픽셀 청크는 유지한다 */
	private static final Set<String> PNG_STRIP_CHUNKS = Set.of("eXIf", "tEXt", "zTXt", "iTXt", "tIME");

	private ExifStripper() {
	}

	/**
	 * 형식(jpg·png·webp)을 매직바이트로 판별해 메타데이터를 제거한 새 바이트 배열을 돌려준다.
	 */
	public static byte[] strip(byte[] data) {
		if (isJpeg(data)) {
			return stripJpeg(data);
		}
		if (isPng(data)) {
			return stripPng(data);
		}
		if (isWebp(data)) {
			return stripWebp(data);
		}
		throw new IllegalStateException("지원하지 않는 이미지 형식");
	}

	// --- JPEG ---------------------------------------------------------------
	// APPn(0xE0~0xEF, EXIF/XMP/JFIF 등)과 COM(0xFE) 세그먼트를 들어낸다. SOS 이후 압축 데이터는 그대로 복사한다.

	private static byte[] stripJpeg(byte[] d) {
		ByteArrayOutputStream out = new ByteArrayOutputStream(d.length);
		out.write(0xFF);
		out.write(0xD8); // SOI
		int i = 2;
		while (i + 1 < d.length) {
			if ((d[i] & 0xFF) != 0xFF) {
				throw new IllegalStateException("JPEG 구조 오류: 마커 위치가 아님");
			}
			int marker = d[i + 1] & 0xFF;
			if (marker == 0xFF) { // 채움(fill) 바이트
				i++;
				continue;
			}
			if (marker == 0xD9) { // EOI
				out.write(0xFF);
				out.write(0xD9);
				return out.toByteArray();
			}
			if (marker == 0xDA) { // SOS: 이후 스캔 데이터는 메타데이터를 담지 않으므로 끝까지 그대로 복사
				out.write(d, i, d.length - i);
				return out.toByteArray();
			}
			if (i + 3 >= d.length) {
				throw new IllegalStateException("JPEG 구조 오류: 세그먼트 길이 없음");
			}
			int length = u16be(d, i + 2); // 길이 2바이트를 포함한 값
			int segEnd = i + 2 + length;
			if (length < 2 || segEnd > d.length) {
				throw new IllegalStateException("JPEG 구조 오류: 세그먼트 길이 범위 초과");
			}
			boolean metadata = (marker >= 0xE0 && marker <= 0xEF) || marker == 0xFE;
			if (!metadata) {
				out.write(d, i, segEnd - i);
			}
			i = segEnd;
		}
		return out.toByteArray();
	}

	// --- PNG ----------------------------------------------------------------

	private static byte[] stripPng(byte[] d) {
		ByteArrayOutputStream out = new ByteArrayOutputStream(d.length);
		out.write(d, 0, 8); // 시그니처
		int i = 8;
		while (i + 8 <= d.length) {
			long length = u32be(d, i);
			if (length < 0 || length > Integer.MAX_VALUE - 12) {
				throw new IllegalStateException("PNG 구조 오류: 청크 길이 비정상");
			}
			String type = new String(d, i + 4, 4, StandardCharsets.US_ASCII);
			int total = 12 + (int) length; // length(4) + type(4) + data + crc(4)
			if (i + total > d.length) {
				throw new IllegalStateException("PNG 구조 오류: 청크 길이 범위 초과");
			}
			if (!PNG_STRIP_CHUNKS.contains(type)) {
				out.write(d, i, total);
			}
			i += total;
			if ("IEND".equals(type)) {
				break;
			}
		}
		return out.toByteArray();
	}

	// --- WebP (RIFF) --------------------------------------------------------
	// EXIF·XMP 청크를 들어내고, VP8X 확장 헤더가 있으면 EXIF/XMP 플래그 비트를 끈 뒤 RIFF 크기를 다시 계산한다.

	private static byte[] stripWebp(byte[] d) {
		if (d.length < 12) {
			throw new IllegalStateException("WebP 구조 오류: 헤더가 너무 짧음");
		}
		ByteArrayOutputStream body = new ByteArrayOutputStream(d.length);
		int i = 12; // "RIFF"(4) + size(4) + "WEBP"(4) 다음
		while (i + 8 <= d.length) {
			String fourcc = new String(d, i, 4, StandardCharsets.US_ASCII);
			long size = u32le(d, i + 4);
			int dataStart = i + 8;
			int padded = (int) (size + (size & 1)); // 청크는 짝수 경계로 패딩
			if (dataStart + padded > d.length) {
				// 마지막 청크에 패딩 바이트가 없는 경우 허용
				if (dataStart + (int) size > d.length) {
					throw new IllegalStateException("WebP 구조 오류: 청크 길이 범위 초과");
				}
				padded = (int) size;
			}
			if ("EXIF".equals(fourcc) || "XMP ".equals(fourcc)) {
				// 제거
			} else if ("VP8X".equals(fourcc) && size >= 1) {
				byte cleared = (byte) (d[dataStart] & ~0x0C); // EXIF(0x08)·XMP(0x04) 플래그 끄기
				body.write(d, i, 8); // fourcc + size
				body.write(cleared);
				body.write(d, dataStart + 1, (int) size - 1);
				if ((size & 1) == 1) {
					body.write(0); // 패딩 복원
				}
			} else {
				body.write(d, i, 8 + padded);
			}
			i = dataStart + padded;
		}
		byte[] bodyBytes = body.toByteArray();
		ByteArrayOutputStream out = new ByteArrayOutputStream(12 + bodyBytes.length);
		out.write("RIFF".getBytes(StandardCharsets.US_ASCII), 0, 4);
		writeU32le(out, 4L + bodyBytes.length); // "WEBP" + body 크기
		out.write("WEBP".getBytes(StandardCharsets.US_ASCII), 0, 4);
		out.write(bodyBytes, 0, bodyBytes.length);
		return out.toByteArray();
	}

	// --- 매직바이트 판별 ----------------------------------------------------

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

	// --- 바이트 읽기/쓰기 ---------------------------------------------------

	private static int u16be(byte[] d, int i) {
		return ((d[i] & 0xFF) << 8) | (d[i + 1] & 0xFF);
	}

	private static long u32be(byte[] d, int i) {
		return ((long) (d[i] & 0xFF) << 24) | ((d[i + 1] & 0xFF) << 16)
			| ((d[i + 2] & 0xFF) << 8) | (d[i + 3] & 0xFF);
	}

	private static long u32le(byte[] d, int i) {
		return (d[i] & 0xFF) | ((d[i + 1] & 0xFF) << 8)
			| ((d[i + 2] & 0xFF) << 16) | ((long) (d[i + 3] & 0xFF) << 24);
	}

	private static void writeU32le(ByteArrayOutputStream out, long v) {
		out.write((int) (v & 0xFF));
		out.write((int) ((v >> 8) & 0xFF));
		out.write((int) ((v >> 16) & 0xFF));
		out.write((int) ((v >> 24) & 0xFF));
	}
}
