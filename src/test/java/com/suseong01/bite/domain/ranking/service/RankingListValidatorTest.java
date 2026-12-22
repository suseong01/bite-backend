package com.suseong01.bite.domain.ranking.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.suseong01.bite.domain.ranking.dto.RankingListCondition;
import com.suseong01.bite.domain.ranking.dto.RankingRegionRow;
import com.suseong01.bite.domain.ranking.mapper.RankingMapper;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.GlobalErrorCode;

/**
 * 랭킹 조회 입력 검증. FUNC-RANKING-003 (AC-RANKING-003-04)
 */
class RankingListValidatorTest {

	private RankingMapper mapper;
	private RankingListValidator validator;

	@BeforeEach
	void setUp() {
		mapper = mock(RankingMapper.class);
		when(mapper.findRegionName(1)).thenReturn("전국");
		when(mapper.findRegionName(15)).thenReturn("마포구");
		when(mapper.findCategoryName(3)).thenReturn("일식");
		validator = new RankingListValidator(mapper);
	}

	@Test
	@DisplayName("값을 안 주면 전국·전체·Top10 이다")
	void defaults() {
		RankingListCondition condition = validator.validate(null, null, null);

		assertThat(condition).isEqualTo(new RankingListCondition(1, "전국", 0, "전체", 10));
		verify(mapper, never()).findCategoryName(0);
	}

	@Test
	@DisplayName("지역·카테고리 이름과 limit 100 을 그대로 담는다")
	void explicitValues() {
		assertThat(validator.validate(15, 3, 100)).isEqualTo(new RankingListCondition(15, "마포구", 3, "일식", 100));
	}

	@Test
	@DisplayName("AC-003-04: limit 은 10·100 만 허용한다")
	void rejectsOtherLimits() {
		for (int limit : new int[] {0, 1, 50, 99, 101, -10}) {
			assertThatThrownBy(() -> validator.validate(1, 0, limit)).isInstanceOf(BusinessException.class)
				.extracting(e -> ((BusinessException) e).getErrorCode()).isEqualTo(GlobalErrorCode.INVALID_INPUT);
		}
	}

	@Test
	@DisplayName("AC-003-04: 없는 지역·카테고리는 INVALID_INPUT 이다")
	void rejectsUnknownRegionAndCategory() {
		assertThatThrownBy(() -> validator.validate(9999, 0, 10)).isInstanceOf(BusinessException.class)
			.extracting(e -> ((BusinessException) e).getErrorCode()).isEqualTo(GlobalErrorCode.INVALID_INPUT);
		assertThatThrownBy(() -> validator.validate(1, 9999, 10)).isInstanceOf(BusinessException.class)
			.extracting(e -> ((BusinessException) e).getErrorCode()).isEqualTo(GlobalErrorCode.INVALID_INPUT);
		assertThatThrownBy(() -> validator.validate(-1, -1, 10)).isInstanceOf(BusinessException.class);
	}

	private void region(int id, String level, String sidoName) {
		when(mapper.findRegionName(id)).thenReturn("지역" + id);
		when(mapper.findRegion(id)).thenReturn(new RankingRegionRow("지역" + id, level, sidoName));
	}

	@Test
	@DisplayName("동네 랭킹은 대상 시도의 시군구만, 동네 목록은 대상 시도만 받는다")
	void areaRegions() {
		region(15, "SIGUNGU", "서울특별시");
		region(2, "SIDO", "대전광역시");
		region(77, "SIGUNGU", "경기도");
		region(9, "SIDO", "경기도");

		assertThat(validator.validateArea(15, "홍대", null, null).regionId()).isEqualTo(15);
		assertThat(validator.validateAreaList(2, null)).isZero();
		for (int regionId : new int[] {1, 2, 77, 9999}) {
			assertThatThrownBy(() -> validator.validateArea(regionId, "홍대", null, null))
				.isInstanceOf(BusinessException.class);
		}
		for (int regionId : new int[] {1, 15, 9, 9999}) {
			assertThatThrownBy(() -> validator.validateAreaList(regionId, null)).isInstanceOf(BusinessException.class);
		}
		assertThatThrownBy(() -> validator.validateAreaList(null, null)).isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> validator.validateArea(15, " ", null, null)).isInstanceOf(BusinessException.class);
	}
}
