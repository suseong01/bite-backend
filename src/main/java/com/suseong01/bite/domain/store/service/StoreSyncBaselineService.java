package com.suseong01.bite.domain.store.service;

import java.time.LocalDateTime;

import org.springframework.stereotype.Service;

import com.suseong01.bite.domain.store.mapper.StoreSyncMapper;

import lombok.RequiredArgsConstructor;

/**
 * 동기화 이력이 없을 때 쓸 변경분 기준 시각. FUNC-STORE-001 3단계
 * 초기 적재(CSV)로 이미 들어 있는 가게가 있으면 그 중 가장 늦은 원본 갱신 시각을 기준으로 삼아
 * 이미 받은 전체를 다시 받지 않게 한다. 가게가 하나도 없으면 null(전체 수신)이다.
 */
@Service
@RequiredArgsConstructor
public class StoreSyncBaselineService {

	private final StoreSyncMapper storeSyncMapper;

	/** 가게 중 원본 갱신 시각의 최댓값. 가게가 없으면 null */
	public LocalDateTime findLastSourceModifiedAt() {
		return storeSyncMapper.findLastSourceModifiedAt();
	}
}
