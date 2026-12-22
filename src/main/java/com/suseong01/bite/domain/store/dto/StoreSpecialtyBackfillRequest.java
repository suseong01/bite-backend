package com.suseong01.bite.domain.store.dto;

import java.nio.file.Path;

/**
 * 특화 카테고리 일괄 분류 요청. FUNC-COMMON-002
 *
 * @param startAfterId 이 ID 다음 가게부터 처리한다(중단 후 재시작)
 * @param outputDir    보고서와 변경 기록을 쓰는 폴더
 * @param rollbackFile ROLLBACK 때 읽는 변경 기록. 다른 방식에서는 {@code null}
 * @param chunkSize    한 트랜잭션에서 처리하는 가게 수
 */
public record StoreSpecialtyBackfillRequest(StoreSpecialtyBackfillMode mode, long startAfterId, Path outputDir,
	Path rollbackFile, int chunkSize) {
}
