package com.suseong01.bite.domain.store.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.suseong01.bite.domain.common.facade.CommonFacade;
import com.suseong01.bite.domain.store.dto.StoreSuggestionResponse;
import com.suseong01.bite.domain.store.dto.StoreSuggestionRow;
import com.suseong01.bite.domain.store.mapper.StoreListMapper;

/**
 * 검색어 미리보기. FUNC-STORE-005
 */
class StoreSuggestionServiceTest {

	private final StoreListMapper mapper = mock(StoreListMapper.class);
	private final CommonFacade commonFacade = mock(CommonFacade.class);
	private final StoreSuggestionService service = new StoreSuggestionService(new StoreSuggestionValidator(), mapper,
		commonFacade);

	@Test
	@DisplayName("이스케이프한 검색어와 limit 로 조회해 다섯 필드만 돌려준다")
	void suggest() {
		when(mapper.suggest("멘야", 8)).thenReturn(List.of(
			StoreSuggestionRow.builder().storeId(1024L).name("멘야하나비 홍대점").categoryName("일식").regionName("마포구")
				.jibunAddress("서울 마포구 서교동 1").build()));
		when(commonFacade.findAreaName("서울 마포구 서교동 1", null)).thenReturn("홍대");

		StoreSuggestionResponse response = service.suggest(" 멘야 ", null);

		assertThat(response.items()).containsExactly(
			new StoreSuggestionResponse.Item(1024L, "멘야하나비 홍대점", "일식", "마포구", "홍대"));
	}

	@Test
	@DisplayName("결과가 없으면 items 는 []")
	void empty() {
		when(mapper.suggest("없는가게", 8)).thenReturn(List.of());

		assertThat(service.suggest("없는가게", null).items()).isEmpty();
	}

	@Test
	@DisplayName("검증에 실패하면 DB 를 조회하지 않는다")
	void invalidInputSkipsQuery() {
		StoreListMapper untouched = mock(StoreListMapper.class);
		StoreSuggestionService guarded = new StoreSuggestionService(new StoreSuggestionValidator(), untouched,
			commonFacade);

		try {
			guarded.suggest("", null);
		} catch (RuntimeException expected) {
			// INVALID_INPUT
		}

		verifyNoInteractions(untouched);
	}
}
