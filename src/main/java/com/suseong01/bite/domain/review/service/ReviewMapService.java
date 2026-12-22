package com.suseong01.bite.domain.review.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.suseong01.bite.domain.common.facade.CommonFacade;
import com.suseong01.bite.domain.common.facade.CommonStorageFacade;
import com.suseong01.bite.domain.review.dto.ReviewMapArea;
import com.suseong01.bite.domain.review.dto.ReviewMapCluster;
import com.suseong01.bite.domain.review.dto.ReviewMapFilter;
import com.suseong01.bite.domain.review.dto.ReviewMapPin;
import com.suseong01.bite.domain.review.dto.ReviewMapPinRow;
import com.suseong01.bite.domain.review.dto.ReviewMapPins;
import com.suseong01.bite.domain.review.dto.ReviewMapStoreRow;
import com.suseong01.bite.domain.review.dto.ReviewMapSummary;
import com.suseong01.bite.domain.review.mapper.ReviewMapMapper;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.GlobalErrorCode;

/**
 * 내 리뷰 지도: 지역 묶음·가게 핀·평균 요약. FUNC-MYP-006·008·010
 * 모든 입력 오류는 {@code INVALID_INPUT} 이다.
 */
@Service
public class ReviewMapService {

	static final int PIN_LIMIT = 500;
	static final int PREVIEW_LENGTH = 50;
	private static final int MIN_YEAR = 2000;
	private static final ZoneId KST = ZoneId.of("Asia/Seoul");
	private static final BigDecimal MAX_LAT = BigDecimal.valueOf(90);
	private static final BigDecimal MAX_LNG = BigDecimal.valueOf(180);

	private final ReviewMapMapper mapMapper;
	private final CommonFacade commonFacade;
	private final CommonStorageFacade storageFacade;
	private final Clock clock;

	@Autowired
	public ReviewMapService(ReviewMapMapper mapMapper, CommonFacade commonFacade, CommonStorageFacade storageFacade) {
		this(mapMapper, commonFacade, storageFacade, Clock.system(KST));
	}

	ReviewMapService(ReviewMapMapper mapMapper, CommonFacade commonFacade, CommonStorageFacade storageFacade,
		Clock clock) {
		this.mapMapper = mapMapper;
		this.commonFacade = commonFacade;
		this.storageFacade = storageFacade;
		this.clock = clock;
	}

	/** 가게 수 내림차순, 같으면 regionId 오름차순. 내 리뷰만 읽어 페이징하지 않는다 */
	public List<ReviewMapCluster> clusters(Long memberId, Integer year, Integer categoryId) {
		Map<Integer, List<ReviewMapStoreRow>> byRegion = mapMapper.findStores(filter(memberId, year, categoryId))
			.stream()
			.collect(Collectors.groupingBy(ReviewMapStoreRow::getRegionId, LinkedHashMap::new, Collectors.toList()));
		return byRegion.values().stream()
			.map(this::toCluster)
			.sorted(Comparator.comparingInt(ReviewMapCluster::storeCount).reversed()
				.thenComparing(ReviewMapCluster::regionId))
			.toList();
	}

	/** regionId 와 화면 영역 중 정확히 하나를 받는다 */
	public ReviewMapPins pins(Long memberId, ReviewMapArea area, Integer year, Integer categoryId) {
		validateArea(area);
		List<ReviewMapPinRow> rows = mapMapper.findPins(filter(memberId, year, categoryId), area, PIN_LIMIT + 1);
		boolean truncated = rows.size() > PIN_LIMIT;
		return new ReviewMapPins(rows.stream().limit(PIN_LIMIT).map(this::toPin).toList(), truncated);
	}

	public ReviewMapSummary summary(Long memberId, Integer year, Integer categoryId, Integer regionId) {
		if (regionId != null) {
			requireSubRegion(regionId);
		}
		return mapMapper.summarize(filter(memberId, year, categoryId), regionId);
	}

	private ReviewMapFilter filter(Long memberId, Integer year, Integer categoryId) {
		if (year != null && (year < MIN_YEAR || year > LocalDate.now(clock.withZone(KST)).getYear())) {
			throw invalidInput();
		}
		if (categoryId != null && !commonFacade.isBaseCategory(categoryId)) {
			throw invalidInput();
		}
		LocalDateTime from = year == null ? null : LocalDate.of(year, 1, 1).atStartOfDay();
		return new ReviewMapFilter(memberId, from, from == null ? null : from.plusYears(1), categoryId);
	}

	private void validateArea(ReviewMapArea area) {
		List<BigDecimal> bounds = java.util.Arrays.asList(area.swLat(), area.swLng(), area.neLat(), area.neLng());
		if (area.regionId() != null) {
			if (bounds.stream().anyMatch(java.util.Objects::nonNull)) {
				throw invalidInput();
			}
			requireSubRegion(area.regionId());
			return;
		}
		if (bounds.stream().anyMatch(java.util.Objects::isNull)) {
			throw invalidInput();
		}
		boolean inRange = area.swLat().abs().compareTo(MAX_LAT) <= 0 && area.neLat().abs().compareTo(MAX_LAT) <= 0
			&& area.swLng().abs().compareTo(MAX_LNG) <= 0 && area.neLng().abs().compareTo(MAX_LNG) <= 0;
		if (!inRange || area.swLat().compareTo(area.neLat()) >= 0 || area.swLng().compareTo(area.neLng()) >= 0) {
			throw invalidInput();
		}
	}

	private void requireSubRegion(Integer regionId) {
		if (!commonFacade.isSubRegion(regionId)) {
			throw invalidInput();
		}
	}

	private ReviewMapCluster toCluster(List<ReviewMapStoreRow> rows) {
		ReviewMapStoreRow first = rows.get(0);
		List<ReviewMapCluster.Store> stores = rows.stream()
			.map(row -> new ReviewMapCluster.Store(row.getStoreId(), row.getName(), row.getRating()))
			.toList();
		return new ReviewMapCluster(first.getRegionId(), first.getRegionName(),
			average(rows, ReviewMapStoreRow::getLat, 7), average(rows, ReviewMapStoreRow::getLng, 7),
			rows.size(), average(rows, ReviewMapStoreRow::getRating, 2), stores);
	}

	private BigDecimal average(List<ReviewMapStoreRow> rows, Function<ReviewMapStoreRow, BigDecimal> value,
		int scale) {
		return rows.stream().map(value).reduce(BigDecimal.ZERO, BigDecimal::add)
			.divide(BigDecimal.valueOf(rows.size()), scale, RoundingMode.HALF_UP);
	}

	private ReviewMapPin toPin(ReviewMapPinRow row) {
		String thumbnailUrl = row.getImageKey() == null ? null : storageFacade.toUrl(row.getImageKey());
		return new ReviewMapPin(row.getStoreId(), row.getReviewId(), row.getName(), row.getLat(), row.getLng(),
			row.getCategoryId(), row.getStatus(), row.getRating(),
			row.getCreatedAt().atZone(KST).toOffsetDateTime(), thumbnailUrl, preview(row.getContent()));
	}

	/** 앞 50자. 넘으면 말줄임을 붙인다. 이모지가 반으로 잘리지 않게 코드 포인트로 센다 */
	private String preview(String content) {
		if (content == null || content.isEmpty()) {
			return null;
		}
		if (content.codePointCount(0, content.length()) <= PREVIEW_LENGTH) {
			return content;
		}
		return content.substring(0, content.offsetByCodePoints(0, PREVIEW_LENGTH)) + "…";
	}

	private BusinessException invalidInput() {
		return new BusinessException(GlobalErrorCode.INVALID_INPUT);
	}
}
