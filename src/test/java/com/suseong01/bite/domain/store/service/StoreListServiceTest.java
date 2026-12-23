package com.suseong01.bite.domain.store.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;

import com.suseong01.bite.domain.common.facade.CommonFacade;
import com.suseong01.bite.domain.common.facade.CommonStorageFacade;
import com.suseong01.bite.domain.store.dto.StoreAwardBadgeRow;
import com.suseong01.bite.domain.store.dto.StoreAwardType;
import com.suseong01.bite.domain.store.dto.StoreBadgesResponse;
import com.suseong01.bite.domain.store.dto.StoreBite100BadgeRow;
import com.suseong01.bite.domain.store.dto.StoreCardResponse;
import com.suseong01.bite.domain.store.dto.StoreCardRow;
import com.suseong01.bite.domain.store.dto.StoreListCondition;
import com.suseong01.bite.domain.store.dto.StoreRankingBadgeRow;
import com.suseong01.bite.domain.store.dto.StoreStatus;
import com.suseong01.bite.domain.store.dto.StoreThumbnailRow;
import com.suseong01.bite.domain.store.mapper.StoreListMapper;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.GlobalErrorCode;
import com.suseong01.bite.global.response.PageResponse;

/**
 * 가게 목록 서비스: 카드 조립, 빈 결과, 최근 검색어 저장 조건. FUNC-STORE-004, AC-STORE-004-05·06
 */
class StoreListServiceTest {

	private StoreListMapper mapper;
	private StoreSearchHistoryWriter historyWriter;
	private CommonStorageFacade storageFacade;
	private StoreListService service;

	@BeforeEach
	void setUp() {
		mapper = mock(StoreListMapper.class);
		historyWriter = mock(StoreSearchHistoryWriter.class);
		storageFacade = mock(CommonStorageFacade.class);
		CommonFacade commonFacade = mock(CommonFacade.class);
		when(commonFacade.existsRegion(1)).thenReturn(true);
		service = new StoreListService(new StoreListValidator(commonFacade), mapper, historyWriter,
			new StoreCardService(mapper, new StoreBadgeService(mapper), storageFacade, commonFacade,
				mock(StoreImageLoader.class)));
	}

	private PageResponse<StoreCardResponse> list(Long memberId, String keyword, Integer page) {
		return service.list(memberId, null, null, null, null, null, null, keyword, null, null, page, null);
	}

	private StoreCardRow row(long id, String name) {
		return StoreCardRow.builder().storeId(id).name(name).categoryName("일식").specialtyName("라멘")
			.regionName("마포구").roadAddress("서울 마포구 와우산로 00").weightedScore(new BigDecimal("4.312"))
			.reviewCount(57).status(StoreStatus.OPEN).build();
	}

	@Test
	@DisplayName("카드에 썸네일 URL·랭킹·BITE 100·수상 배지가 가게별로 붙고 부가 정보는 쿼리 한 번씩만 조회한다")
	void buildsCardsWithBadges() {
		when(mapper.findPage(any())).thenReturn(List.of(row(1024L, "멘야하나비"), row(2210L, "배지없는가게")));
		when(mapper.count(any())).thenReturn(134L);
		when(mapper.findThumbnails(anyList())).thenReturn(List.of(
			StoreThumbnailRow.builder().storeId(1024L).imageKey("reviews/88/1.webp").build()));
		when(storageFacade.toUrl("reviews/88/1.webp")).thenReturn("https://cdn.bite.example/reviews/88/1.webp");
		when(mapper.findRankingBadges(anyList())).thenReturn(List.of(
			StoreRankingBadgeRow.builder().storeId(1024L).regionName("마포구").categoryName("일식").rankNo(2).build()));
		when(mapper.findBite100Badges(anyList())).thenReturn(List.of(
			StoreBite100BadgeRow.builder().storeId(1024L).awardYear(2026).regionName("서울").categoryName("일식")
				.consecutiveYears(2).build()));
		when(mapper.findAwards(anyList())).thenReturn(List.of(
			StoreAwardBadgeRow.builder().storeId(1024L).awardType(StoreAwardType.MICHELIN).grade("빕구르망")
				.awardYear(2025).build()));

		PageResponse<StoreCardResponse> response = list(null, null, null);

		assertThat(response.totalCount()).isEqualTo(134);
		assertThat(response.hasNext()).isTrue();
		StoreCardResponse first = response.items().get(0);
		assertThat(first.storeId()).isEqualTo(1024L);
		assertThat(first.thumbnailUrl()).isEqualTo("https://cdn.bite.example/reviews/88/1.webp");
		assertThat(first.weightedScore()).isEqualByComparingTo("4.312");
		assertThat(first.badges().ranking()).isEqualTo(new StoreBadgesResponse.Ranking("마포구", "일식", 2));
		assertThat(first.badges().bite100())
			.containsExactly(new StoreBadgesResponse.Bite100(2026, "서울", "일식", 2));
		assertThat(first.badges().awards())
			.containsExactly(new StoreBadgesResponse.Award(StoreAwardType.MICHELIN, "빕구르망", 2025));
		StoreCardResponse second = response.items().get(1);
		assertThat(second.thumbnailUrl()).isNull();
		assertThat(second.badges().ranking()).isNull();
		assertThat(second.badges().bite100()).isEmpty();
		assertThat(second.badges().awards()).isEmpty();
		// 배지·썸네일은 가게 수와 상관없이 쿼리 한 번씩(N+1 방지)
		verify(mapper).findThumbnails(List.of(1024L, 2210L));
		verify(mapper).findRankingBadges(List.of(1024L, 2210L));
		verify(mapper).findBite100Badges(List.of(1024L, 2210L));
		verify(mapper).findAwards(List.of(1024L, 2210L));
	}

	@Test
	@DisplayName("결과가 없으면 빈 목록과 totalCount 0 이고 부가 정보 쿼리를 부르지 않는다 (AC-004-06)")
	void emptyResult() {
		when(mapper.findPage(any())).thenReturn(List.of());
		when(mapper.count(any())).thenReturn(0L);

		PageResponse<StoreCardResponse> response = list(null, null, null);

		assertThat(response.items()).isEmpty();
		assertThat(response.totalCount()).isZero();
		assertThat(response.hasNext()).isFalse();
		verify(mapper, never()).findThumbnails(anyList());
		verify(mapper, never()).findRankingBadges(anyList());
		verify(mapper, never()).findBite100Badges(anyList());
		verify(mapper, never()).findAwards(anyList());
	}

	@Test
	@DisplayName("로그인한 회원이 keyword 로 첫 페이지를 조회하면 trim 한 검색어를 한 번 저장한다 (AC-004-05)")
	void savesKeywordOnFirstPage() {
		when(mapper.findPage(any())).thenReturn(List.of());

		list(7L, "  멘야  ", null);
		list(7L, "멘야", 0);

		verify(historyWriter, org.mockito.Mockito.times(2)).save(7L, "멘야");
	}

	@Test
	@DisplayName("검색어 저장 조건이 아니면 저장하지 않는다: 비회원, keyword 없음, 둘째 페이지부터")
	void doesNotSaveOtherwise() {
		when(mapper.findPage(any())).thenReturn(List.of());

		list(null, "멘야", null);
		list(7L, null, null);
		list(7L, "멘야", 1);

		verify(historyWriter, never()).save(anyLong(), anyString());
	}

	@Test
	@DisplayName("검색어 저장이 실패해도 목록 응답은 성공한다")
	void historyFailureDoesNotFailList() {
		when(mapper.findPage(any())).thenReturn(List.of(row(1024L, "멘야하나비")));
		when(mapper.count(any())).thenReturn(1L);
		doThrow(new DataAccessResourceFailureException("db down")).when(historyWriter).save(7L, "멘야");

		PageResponse<StoreCardResponse> response = list(7L, "멘야", null);

		assertThat(response.items()).hasSize(1);
	}

	@Test
	@DisplayName("입력이 잘못되면 DB 를 조회하지 않고 검색어도 저장하지 않는다 (AC-004-04)")
	void invalidInputSkipsEverything() {
		assertThatThrownBy(() -> service.list(7L, null, null, null, null, null, null, "멘야", null, "name", null, null))
			.isInstanceOfSatisfying(BusinessException.class,
				e -> assertThat(e.getErrorCode()).isEqualTo(GlobalErrorCode.INVALID_SORT));
		assertThatThrownBy(() -> service.list(7L, null, null, null, null, null, null, "멘야", null, null, null, 51))
			.isInstanceOfSatisfying(BusinessException.class,
				e -> assertThat(e.getErrorCode()).isEqualTo(GlobalErrorCode.INVALID_INPUT));

		verify(mapper, never()).findPage(any(StoreListCondition.class));
		verify(historyWriter, never()).save(anyLong(), anyString());
	}
}
