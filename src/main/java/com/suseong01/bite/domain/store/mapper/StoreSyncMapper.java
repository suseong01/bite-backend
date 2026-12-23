package com.suseong01.bite.domain.store.mapper;

import java.time.LocalDateTime;
import java.util.Optional;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.suseong01.bite.domain.store.dto.StoreSyncCurrentRow;
import com.suseong01.bite.domain.store.dto.StoreSyncWriteRow;

/**
 * 가게 동기화의 store·store_report 접근. FUNC-STORE-001, FUNC-STORE-002
 */
@Mapper
public interface StoreSyncMapper {

	/** 관리번호로 기존 가게를 찾는다. 없으면 빈 값 */
	Optional<StoreSyncCurrentRow> findBySourceKey(@Param("sourceKey") String sourceKey);

	/** 새 가게를 넣는다. 카카오 매칭 대기(PENDING)로 시작한다 */
	void insertStore(StoreSyncWriteRow row);

	/** 기존 가게를 고친다. updateLocation이 false면 lat·lng·geocode_status는 그대로 둔다 */
	int updateStore(StoreSyncWriteRow row);

	/** 가게 중 공공데이터 원본 갱신 시각({@code source_modified_at})의 최댓값. 가게가 없으면 null */
	LocalDateTime findLastSourceModifiedAt();

	/** 이 가게에 주어진 상태(PENDING·ACCEPTED)의 폐업 신고가 있는지 */
	boolean existsClosureReport(@Param("storeId") Long storeId, @Param("status") String status);

	/** 이 가게의 대기 중 폐업 신고를 모두 ACCEPTED로 닫는다(시스템 처리라 handled_by는 비운다) */
	int acceptPendingClosureReports(@Param("storeId") Long storeId, @Param("now") LocalDateTime now);
}
