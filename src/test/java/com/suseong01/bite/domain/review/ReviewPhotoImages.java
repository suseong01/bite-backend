package com.suseong01.bite.domain.review;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;

/**
 * 리뷰 사진 테스트용 이미지 바이트 생성기. GPS EXIF 가 박힌/없는 jpg·png·webp 를 손으로 만든다.
 * 재인코딩 없이 EXIF 를 제거한다는 요구(AC-REVIEW-002-02)를 검증하려면 실제로 GPS 가 읽히는 파일이 필요하다.
 */
public final class ReviewPhotoImages {

	private ReviewPhotoImages() {
	}

	/** 위도 37.0 / 경도 127.0 GPS 가 들어 있는 TIFF(EXIF 본체). big-endian "MM" */
	public static byte[] tiffWithGps() {
		try {
			ByteArrayOutputStream baos = new ByteArrayOutputStream();
			DataOutputStream d = new DataOutputStream(baos);
			d.writeShort(0x4D4D);          // "MM" big-endian
			d.writeShort(0x002A);          // magic 42
			d.writeInt(8);                 // IFD0 offset

			// IFD0: GPS IFD 포인터 하나
			d.writeShort(1);               // entry count
			entry(d, 0x8825, 4, 1, 26);    // GPSInfo IFD pointer -> offset 26
			d.writeInt(0);                 // next IFD 없음

			// GPS IFD (offset 26): 위도/경도 + 레퍼런스
			d.writeShort(4);               // entry count
			entry(d, 0x0001, 2, 2, 'N' << 24); // GPSLatitudeRef = "N"
			entry(d, 0x0002, 5, 3, 80);        // GPSLatitude  -> rationals offset 80
			entry(d, 0x0003, 2, 2, 'E' << 24); // GPSLongitudeRef = "E"
			entry(d, 0x0004, 5, 3, 104);       // GPSLongitude -> rationals offset 104
			d.writeInt(0);                 // next IFD 없음

			// 위도 rationals (offset 80): 37/1, 0/1, 0/1
			rational(d, 37);
			// 경도 rationals (offset 104): 127/1, 0/1, 0/1
			rational(d, 127);
			return baos.toByteArray();
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private static void entry(DataOutputStream d, int tag, int type, int count, int value) throws IOException {
		d.writeShort(tag);
		d.writeShort(type);
		d.writeInt(count);
		d.writeInt(value);
	}

	/** degrees/1, 0/1, 0/1 (분·초 0) */
	private static void rational(DataOutputStream d, int degrees) throws IOException {
		d.writeInt(degrees);
		d.writeInt(1);
		d.writeInt(0);
		d.writeInt(1);
		d.writeInt(0);
		d.writeInt(1);
	}

	/** GPS EXIF(APP1)가 들어 있는 JPEG */
	public static byte[] jpegWithGps() {
		byte[] tiff = tiffWithGps();
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		out.write(0xFF);
		out.write(0xD8);               // SOI
		out.write(0xFF);
		out.write(0xE1);               // APP1
		int length = 2 + 6 + tiff.length; // 길이 2바이트 + "Exif\0\0"(6) + TIFF
		out.write((length >> 8) & 0xFF);
		out.write(length & 0xFF);
		out.writeBytes(new byte[] {'E', 'x', 'i', 'f', 0, 0});
		out.writeBytes(tiff);
		out.write(0xFF);
		out.write(0xD9);               // EOI
		return out.toByteArray();
	}

	/** EXIF 가 없는 최소 JPEG */
	public static byte[] jpegNoExif() {
		return new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xD9};
	}

	/** eXIf 청크에 GPS TIFF 가 든 PNG */
	public static byte[] pngWithGps() {
		byte[] tiff = tiffWithGps();
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		out.writeBytes(new byte[] {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A}); // 시그니처
		chunk(out, "IHDR", new byte[13]);   // 더미 헤더(길이만 맞음)
		chunk(out, "eXIf", tiff);           // EXIF
		chunk(out, "IDAT", new byte[] {1, 2, 3});
		chunk(out, "IEND", new byte[0]);
		return out.toByteArray();
	}

	private static void chunk(ByteArrayOutputStream out, String type, byte[] data) {
		int len = data.length;
		out.write((len >> 24) & 0xFF);
		out.write((len >> 16) & 0xFF);
		out.write((len >> 8) & 0xFF);
		out.write(len & 0xFF);
		out.writeBytes(type.getBytes(java.nio.charset.StandardCharsets.US_ASCII));
		out.writeBytes(data);
		out.writeBytes(new byte[] {0, 0, 0, 0}); // CRC 자리(검증 안 함)
	}

	/** VP8X 확장 헤더와 EXIF 청크가 든 WebP */
	public static byte[] webpWithGps() {
		byte[] tiff = tiffWithGps();
		ByteArrayOutputStream body = new ByteArrayOutputStream();
		// VP8X: flags 바이트에 EXIF 비트(0x08) 켜기
		byte[] vp8x = new byte[10];
		vp8x[0] = 0x08;
		riffChunk(body, "VP8X", vp8x);
		riffChunk(body, "EXIF", tiff);
		byte[] bodyBytes = body.toByteArray();

		ByteArrayOutputStream out = new ByteArrayOutputStream();
		out.writeBytes("RIFF".getBytes(java.nio.charset.StandardCharsets.US_ASCII));
		writeU32le(out, 4 + bodyBytes.length);
		out.writeBytes("WEBP".getBytes(java.nio.charset.StandardCharsets.US_ASCII));
		out.writeBytes(bodyBytes);
		return out.toByteArray();
	}

	private static void riffChunk(ByteArrayOutputStream out, String fourcc, byte[] data) {
		out.writeBytes(fourcc.getBytes(java.nio.charset.StandardCharsets.US_ASCII));
		writeU32le(out, data.length);
		out.writeBytes(data);
		if ((data.length & 1) == 1) {
			out.write(0); // 짝수 패딩
		}
	}

	private static void writeU32le(ByteArrayOutputStream out, int v) {
		out.write(v & 0xFF);
		out.write((v >> 8) & 0xFF);
		out.write((v >> 16) & 0xFF);
		out.write((v >> 24) & 0xFF);
	}

	/** GIF(허용하지 않는 형식) */
	public static byte[] gif() {
		return new byte[] {'G', 'I', 'F', '8', '9', 'a', 0, 0};
	}

	/** 바이트 배열 안에 부분 배열이 들어 있는지 */
	public static boolean contains(byte[] haystack, byte[] needle) {
		outer:
		for (int i = 0; i <= haystack.length - needle.length; i++) {
			for (int j = 0; j < needle.length; j++) {
				if (haystack[i + j] != needle[j]) {
					continue outer;
				}
			}
			return true;
		}
		return false;
	}
}
