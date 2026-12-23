package com.suseong01.bite.domain.admin.service;

import java.nio.file.Path;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import com.suseong01.bite.domain.store.dto.StoreSpecialtyBackfillMode;

/**
 * 특화 카테고리 일괄 분류 실행 옵션({@code bite-backend.specialty-backfill}). FUNC-COMMON-002
 *
 * @param mode         off(기본) · dry-run · apply · rollback
 * @param startAfterId 이 ID 다음 가게부터 처리한다
 * @param outputDir    보고서와 변경 기록 폴더
 * @param rollbackFile rollback 때 읽는 apply-*-changes.csv
 * @param chunkSize    한 트랜잭션에서 처리하는 가게 수
 */
@ConfigurationProperties("bite-backend.specialty-backfill")
public record AdminSpecialtyBackfillProperties(
	@DefaultValue("off") StoreSpecialtyBackfillMode mode,
	@DefaultValue("0") long startAfterId,
	@DefaultValue("data/specialty_backfill") Path outputDir,
	Path rollbackFile,
	@DefaultValue("1000") int chunkSize) {
}
