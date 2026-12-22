package com.suseong01.bite.domain.store.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.suseong01.bite.domain.store.dto.StoreSpecialtyCorrection;
import com.suseong01.bite.domain.store.mapper.StoreSpecialtyMapper;

import lombok.RequiredArgsConstructor;

/**
 * 리뷰 다수결 보정 결과를 {@code store}에 반영한다. FUNC-COMMON-002
 * 한 트랜잭션이라 중간에 실패하면 모두 롤백된다.
 */
@Service
@RequiredArgsConstructor
public class StoreSpecialtyCorrectionService {

	private final StoreSpecialtyMapper storeSpecialtyMapper;

	/** @return 값이 바뀐 가게 수. 이미 같은 값이거나 기본 카테고리가 바뀐 가게는 빠진다 */
	@Transactional
	public int apply(List<StoreSpecialtyCorrection> corrections) {
		return (int)corrections.stream()
			.filter(correction -> storeSpecialtyMapper.correctSpecialty(correction) == 1)
			.count();
	}
}
