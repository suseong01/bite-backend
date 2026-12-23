package com.suseong01.bite.domain.store.service;

import java.util.List;
import java.util.function.Consumer;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.suseong01.bite.domain.store.dto.StoreSpecialtyChange;
import com.suseong01.bite.domain.store.mapper.StoreSpecialtyMapper;

import lombok.RequiredArgsConstructor;

/**
 * 일괄 분류의 한 묶음을 한 트랜잭션으로 쓴다. FUNC-COMMON-002
 */
@Component
@RequiredArgsConstructor
public class StoreSpecialtyChunkWriter {

	private final StoreSpecialtyMapper storeSpecialtyMapper;

	/**
	 * @param beforeCommit 실제로 바뀐 것만 받는다. 커밋 전에 불러 변경 기록이 DB 보다 먼저 남게 한다
	 * @return 바꾼 가게 수
	 */
	@Transactional
	public int apply(List<StoreSpecialtyChange> changes, Consumer<List<StoreSpecialtyChange>> beforeCommit) {
		List<StoreSpecialtyChange> applied = changes.stream()
			.filter(change -> storeSpecialtyMapper.updateSpecialty(change) == 1)
			.toList();
		beforeCommit.accept(applied);
		return applied.size();
	}

	/** @return 되돌린 가게 수 */
	@Transactional
	public int restore(List<StoreSpecialtyChange> changes) {
		return (int)changes.stream()
			.filter(change -> storeSpecialtyMapper.restoreSpecialty(change) == 1)
			.count();
	}
}
