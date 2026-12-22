package com.suseong01.bite.domain.store.dto;

import java.nio.file.Path;

/**
 * 특화 카테고리 일괄 분류 결과. FUNC-COMMON-002
 *
 * @param scanned    읽은 가게(ROLLBACK 은 변경 기록의 행) 수
 * @param changed    실제로 바꾼 가게 수. DRY_RUN 은 0
 * @param assigned   특화를 새로 지정(할) 가게 수
 * @param cleared    허용되지 않아 비우(ㄹ) 가게 수
 * @param held       후보가 갈려 비워 둔 가게 수
 * @param mismatched 허용되는 기존 값을 유지했지만 상호명 분류와 다른 가게 수
 * @param conflicted 읽은 뒤 다른 작업이 바꿔 건너뛴 가게 수
 * @param lastId     마지막으로 처리한 가게 ID
 * @param outputFile DRY_RUN 은 요약 보고서, APPLY 는 변경 기록, ROLLBACK 은 읽은 파일
 */
public record StoreSpecialtyBackfillResult(long scanned, long changed, long assigned, long cleared, long held,
	long mismatched, long conflicted, long lastId, Path outputFile) {

	public String summary() {
		return "읽음 %d, 변경 %d, 지정 %d, 해제 %d, 보류 %d, 불일치 %d, 충돌 %d, 마지막 ID %d".formatted(
			scanned, changed, assigned, cleared, held, mismatched, conflicted, lastId);
	}
}
