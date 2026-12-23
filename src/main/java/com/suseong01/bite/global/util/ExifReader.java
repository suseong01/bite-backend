package com.suseong01.bite.global.util;

import java.io.ByteArrayInputStream;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import com.drew.imaging.ImageMetadataReader;
import com.drew.lang.GeoLocation;
import com.drew.metadata.Metadata;
import com.drew.metadata.exif.ExifSubIFDDirectory;
import com.drew.metadata.exif.GpsDirectory;

import lombok.extern.slf4j.Slf4j;

/**
 * 사진 EXIF 에서 촬영 위치(GPS)와 촬영 시각만 읽는다. 좌표 자체는 저장하지 않고 반경 판정에만 쓴다. FUNC-REVIEW-002
 * EXIF 가 없거나 읽기에 실패하면 모든 값이 {@code null} 인 결과를 돌려준다(업로드는 성공, geoVerified=0).
 */
@Slf4j
public final class ExifReader {

	/** EXIF DateTimeOriginal 형식(타임존 없는 벽시계 시각) */
	private static final DateTimeFormatter EXIF_DATE_TIME = DateTimeFormatter.ofPattern("yyyy:MM:dd HH:mm:ss");

	private ExifReader() {
	}

	/**
	 * @return 촬영 위치·시각. 값이 없으면 해당 필드는 {@code null}
	 */
	public static ExifData read(byte[] data) {
		try {
			Metadata metadata = ImageMetadataReader.readMetadata(new ByteArrayInputStream(data));
			return new ExifData(readLatitude(metadata), readLongitude(metadata), readTakenAt(metadata));
		} catch (Exception e) {
			// EXIF 없음/손상/미지원 형식: 위치 인증 없이 업로드만 진행
			log.debug("EXIF 읽기 실패: {}", e.getClass().getSimpleName());
			return ExifData.empty();
		}
	}

	private static Double readLatitude(Metadata metadata) {
		GeoLocation location = geoLocation(metadata);
		return location == null ? null : location.getLatitude();
	}

	private static Double readLongitude(Metadata metadata) {
		GeoLocation location = geoLocation(metadata);
		return location == null ? null : location.getLongitude();
	}

	private static GeoLocation geoLocation(Metadata metadata) {
		GpsDirectory gps = metadata.getFirstDirectoryOfType(GpsDirectory.class);
		if (gps == null) {
			return null;
		}
		GeoLocation location = gps.getGeoLocation();
		if (location == null || location.isZero()) {
			return null;
		}
		return location;
	}

	private static LocalDateTime readTakenAt(Metadata metadata) {
		ExifSubIFDDirectory exif = metadata.getFirstDirectoryOfType(ExifSubIFDDirectory.class);
		if (exif == null) {
			return null;
		}
		String raw = exif.getString(ExifSubIFDDirectory.TAG_DATETIME_ORIGINAL);
		if (raw == null || raw.isBlank()) {
			return null;
		}
		try {
			return LocalDateTime.parse(raw.trim(), EXIF_DATE_TIME);
		} catch (Exception e) {
			return null;
		}
	}

	/**
	 * EXIF 에서 읽은 촬영 위치·시각. 좌표는 반경 판정에만 쓰고 저장하지 않는다.
	 *
	 * @param latitude  촬영 위도(없으면 null)
	 * @param longitude 촬영 경도(없으면 null)
	 * @param takenAt   촬영 시각, 타임존 없는 벽시계 값(없으면 null)
	 */
	public record ExifData(Double latitude, Double longitude, LocalDateTime takenAt) {

		static ExifData empty() {
			return new ExifData(null, null, null);
		}

		public boolean hasCoordinates() {
			return latitude != null && longitude != null;
		}
	}
}
