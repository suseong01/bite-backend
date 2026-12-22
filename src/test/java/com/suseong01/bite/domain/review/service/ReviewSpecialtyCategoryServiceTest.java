package com.suseong01.bite.domain.review.service;

import static com.suseong01.bite.domain.store.StoreTestFixtures.commonFacade;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.suseong01.bite.domain.common.CommonTestFixtures;
import com.suseong01.bite.domain.common.dto.CommonCategoryRow;
import com.suseong01.bite.domain.review.dto.ReviewScoreBatchResult;
import com.suseong01.bite.domain.review.dto.ReviewSpecialtyVoteRow;
import com.suseong01.bite.domain.review.mapper.ReviewSpecialtyMapper;
import com.suseong01.bite.domain.store.dto.StoreSpecialtyCorrection;
import com.suseong01.bite.domain.store.facade.StoreFacade;

/**
 * 특화 카테고리 2차 보정의 다수결 규칙. FUNC-COMMON-002
 */
class ReviewSpecialtyCategoryServiceTest {

	private static final int KOREAN = 1;
	private static final int CHINESE = 2;
	private static final int GUKBAP = 11;
	private static final int NAENGMYEON = 12;
	private static final int RAMEN = 13;

	private final ReviewSpecialtyMapper mapper = mock(ReviewSpecialtyMapper.class);
	private final StoreFacade storeFacade = mock(StoreFacade.class);
	private final ReviewSpecialtyCategoryService service = new ReviewSpecialtyCategoryService(mapper,
		commonFacade(categories()), storeFacade, new ReviewSpecialtyProperties(5, 60));

	private static List<CommonCategoryRow> categories() {
		List<CommonCategoryRow> rows = new ArrayList<>(CommonTestFixtures.baseCategories());
		rows.add(CommonTestFixtures.category(GUKBAP, "국밥", "SPECIALTY", KOREAN, 1));
		rows.add(CommonTestFixtures.category(NAENGMYEON, "냉면", "SPECIALTY", KOREAN, 2));
		rows.add(CommonTestFixtures.category(RAMEN, "라멘", "SPECIALTY", 3, 3));
		return rows;
	}

	private static ReviewSpecialtyVoteRow vote(long storeId, int categoryId, int specialtyId, int count) {
		return new ReviewSpecialtyVoteRow(storeId, categoryId, specialtyId, count);
	}

	private ReviewScoreBatchResult run(ReviewSpecialtyVoteRow... votes) {
		when(mapper.findSpecialtyVotes()).thenReturn(List.of(votes));
		return service.run();
	}

	@Test
	@DisplayName("AC-COMMON-002-03: 유효 선택 5건 이상이고 1위가 60% 이상이면 보정한다")
	void appliesMajority() {
		when(storeFacade.applySpecialtyCorrections(anyList())).thenReturn(2);

		ReviewScoreBatchResult result = run(
			vote(1, KOREAN, GUKBAP, 3), vote(1, KOREAN, NAENGMYEON, 2),
			vote(2, KOREAN, RAMEN, 5));

		verify(storeFacade).applySpecialtyCorrections(List.of(
			new StoreSpecialtyCorrection(1L, KOREAN, GUKBAP),
			new StoreSpecialtyCorrection(2L, KOREAN, RAMEN)));
		assertThat(result.processedCount()).isEqualTo(2);
		assertThat(result.summary()).contains("기준 충족 2곳", "변경 2곳");
	}

	@Test
	@DisplayName("AC-COMMON-002-04: 4건, 60% 미만, 동률은 기존 값을 둔다")
	void keepsBelowThreshold() {
		run(
			vote(1, KOREAN, GUKBAP, 4),
			vote(2, KOREAN, GUKBAP, 4), vote(2, KOREAN, NAENGMYEON, 3),
			vote(3, KOREAN, GUKBAP, 3), vote(3, KOREAN, NAENGMYEON, 3));

		verify(storeFacade, never()).applySpecialtyCorrections(anyList());
	}

	@Test
	@DisplayName("현재 기본에서 허용되지 않는 선택은 분모에서도 뺀다")
	void excludesDisallowedVotes() {
		// 중식은 냉면·국밥을 허용하지 않는다. 한식 가게의 허용 선택은 4건뿐이라 기준 미달
		run(vote(1, CHINESE, GUKBAP, 10), vote(2, KOREAN, GUKBAP, 4), vote(2, KOREAN, 999, 10));
		verify(storeFacade, never()).applySpecialtyCorrections(anyList());

		// 비허용 10건을 빼면 국밥 3 / 5 = 60%
		run(vote(3, KOREAN, GUKBAP, 3), vote(3, KOREAN, NAENGMYEON, 2), vote(3, KOREAN, 999, 10));
		verify(storeFacade).applySpecialtyCorrections(List.of(new StoreSpecialtyCorrection(3L, KOREAN, GUKBAP)));
	}
}
