package com.suseong01.bite.domain.store.service;

import java.util.Optional;

import org.springframework.stereotype.Service;

import com.suseong01.bite.domain.store.dto.StoreLocation;
import com.suseong01.bite.domain.store.mapper.StoreMapper;

import lombok.RequiredArgsConstructor;

/**
 * store 단건 조회. FUNC-REVIEW-002
 */
@Service
@RequiredArgsConstructor
public class StoreQueryService {

	private final StoreMapper storeMapper;

	/**
	 * 가게의 상태·좌표. 없는 가게면 비어 있다.
	 */
	public Optional<StoreLocation> findLocation(Long storeId) {
		return Optional.ofNullable(storeMapper.findLocation(storeId));
	}
}
