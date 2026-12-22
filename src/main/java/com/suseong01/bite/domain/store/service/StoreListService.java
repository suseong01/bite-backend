package com.suseong01.bite.domain.store.service;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.stereotype.Service;

import com.suseong01.bite.domain.store.dto.StoreCardResponse;
import com.suseong01.bite.domain.store.dto.StoreCardRow;
import com.suseong01.bite.domain.store.dto.StoreListCondition;
import com.suseong01.bite.domain.store.mapper.StoreListMapper;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.response.PageResponse;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * 가게 목록. 입력 검증 → 한 페이지 조회 → 썸네일·배지를 한 번씩 조회해 붙이기 → 최근 검색어 저장. FUNC-STORE-004
 * 가게 수와 관계없이 쿼리 수가 고정이다(N+1 방지). 비회원도 쓰며, 로그인했을 때만 최근 검색어를 저장한다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StoreListService {

	private final StoreListValidator validator;
	private final StoreListMapper storeListMapper;
	private final StoreSearchHistoryWriter searchHistoryWriter;
	private final StoreCardService cardService;

	/**
	 * @param memberId 로그인 회원 ID. 비회원이면 null
	 * @throws BusinessException 입력 오류는 {@code INVALID_INPUT}, 정렬 오류는 {@code INVALID_SORT}
	 */
	public PageResponse<StoreCardResponse> list(Long memberId, Integer regionId, Integer categoryId,
		Integer specialtyId, BigDecimal ratingMin, BigDecimal ratingMax, Integer minReviews, String keyword,
		String award, String sort, Integer page, Integer size) {
		StoreListCondition condition = validator.validate(regionId, categoryId, specialtyId, ratingMin, ratingMax,
			minReviews, keyword, award, sort, page, size);

		List<StoreCardRow> rows = storeListMapper.findPage(condition);
		long totalCount = storeListMapper.count(condition);
		saveRecentKeyword(memberId, condition);
		return PageResponse.of(cardService.toCards(rows), condition.page(), condition.size(), totalCount);
	}

	/**
	 * 로그인 + keyword + 첫 페이지일 때만 저장한다(다음 페이지 조회로 중복 저장하지 않는다).
	 * 저장에 실패해도 목록 응답은 성공이어야 하므로 예외를 삼키고 로그만 남긴다. 검색어·회원 정보는 로그에 남기지 않는다.
	 */
	private void saveRecentKeyword(Long memberId, StoreListCondition condition) {
		if (memberId == null || condition.keyword() == null || condition.page() != 0) {
			return;
		}
		try {
			searchHistoryWriter.save(memberId, condition.keyword());
		} catch (RuntimeException e) {
			log.warn("최근 검색어 저장에 실패했습니다. ({})", e.getClass().getSimpleName());
		}
	}
}
