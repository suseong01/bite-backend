package com.suseong01.bite.domain.store.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

import org.locationtech.proj4j.CRSFactory;
import org.locationtech.proj4j.CoordinateReferenceSystem;
import org.locationtech.proj4j.CoordinateTransform;
import org.locationtech.proj4j.CoordinateTransformFactory;
import org.locationtech.proj4j.ProjCoordinate;
import org.springframework.stereotype.Service;

import com.suseong01.bite.domain.store.dto.StoreGeocodeResult;

/**
 * 공공데이터 원본 좌표(EPSG:5174, 중부원점 TM)를 지도·거리 계산용 위경도(WGS84, EPSG:4326)로 변환한다. FUNC-STORE-010
 * 외부 지오코딩 API를 호출하지 않고 좌표계 변환만 한다.
 * 실제 {@code store} 반영과 관리자 보정 가게 제외 판단은 호출하는 쪽(가게 동기화 FUNC-STORE-001)이 한다.
 * (변환 파라미터는 {@code scripts/preprocess_stores.py} 와 같으며, 초기 적재 데이터와 결과를 맞춘다)
 */
@Service
public class StoreGeocodeService {

	/** EPSG:5174 (Bessel 중부원점 TM) + 국토지리정보원 7-parameter 보정 */
	private static final String EPSG_5174_PROJ4 =
		"+proj=tmerc +lat_0=38 +lon_0=127.0028902777778 +k=1 "
			+ "+x_0=200000 +y_0=500000 +ellps=bessel +units=m +no_defs "
			+ "+towgs84=-115.80,474.99,674.11,1.16,-2.31,-1.63,6.43";

	/** EPSG:4326 (WGS84 경위도). EPSG 코드 조회(별도 리소스 파일 필요) 대신 파라미터로 직접 정의한다 */
	private static final String EPSG_4326_PROJ4 = "+proj=longlat +datum=WGS84 +no_defs";

	/** 국내 범위 검증 (위도 33~39, 경도 124~132) */
	private static final double LAT_MIN = 33.0;
	private static final double LAT_MAX = 39.0;
	private static final double LNG_MIN = 124.0;
	private static final double LNG_MAX = 132.0;

	/** 위경도 저장 소수 자릿수 (DB {@code DECIMAL(10,7)}) */
	private static final int COORD_SCALE = 7;

	private final CoordinateTransformFactory transformFactory = new CoordinateTransformFactory();
	private final CoordinateReferenceSystem sourceCrs;
	private final CoordinateReferenceSystem wgs84Crs;

	public StoreGeocodeService() {
		CRSFactory crsFactory = new CRSFactory();
		this.sourceCrs = crsFactory.createFromParameters("EPSG:5174", EPSG_5174_PROJ4);
		this.wgs84Crs = crsFactory.createFromParameters("EPSG:4326", EPSG_4326_PROJ4);
	}

	/**
	 * FUNC-STORE-010: 원본 좌표를 위경도로 변환하고 변환 상태를 판정한다.
	 *
	 * @param srcX 원본 X (EPSG:5174), 없으면 {@code null}
	 * @param srcY 원본 Y (EPSG:5174), 없으면 {@code null}
	 * @return 변환 결과. 좌표 없음은 {@code MISSING}, 변환 오류·국내 범위 밖은 {@code FAILED}
	 */
	public StoreGeocodeResult convert(Double srcX, Double srcY) {
		// 원본 좌표 없음: 공공데이터는 미입력을 null 또는 (0, 0)으로 준다
		if (srcX == null || srcY == null || (srcX == 0.0 && srcY == 0.0)) {
			return StoreGeocodeResult.missing();
		}

		ProjCoordinate converted;
		try {
			CoordinateTransform transform = transformFactory.createTransform(sourceCrs, wgs84Crs);
			converted = transform.transform(new ProjCoordinate(srcX, srcY), new ProjCoordinate());
		} catch (RuntimeException e) {
			return StoreGeocodeResult.failed();
		}

		double lng = converted.x;
		double lat = converted.y;
		if (lat < LAT_MIN || lat > LAT_MAX || lng < LNG_MIN || lng > LNG_MAX) {
			return StoreGeocodeResult.failed();
		}

		return StoreGeocodeResult.ok(round(lat), round(lng));
	}

	private static BigDecimal round(double value) {
		return BigDecimal.valueOf(value).setScale(COORD_SCALE, RoundingMode.HALF_UP);
	}
}
