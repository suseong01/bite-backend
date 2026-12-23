package com.suseong01.bite.domain.admin.mapper;

import java.time.LocalDateTime;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * member_sanction 테이블 접근. FUNC-AUTH-003, FUNC-AUTH-004
 */
@Mapper
public interface AdminSanctionMapper {

	/** now 가 제재 기간 안이고 해제되지 않은 행이 있으면 true */
	boolean existsActiveSanction(@Param("memberId") Long memberId, @Param("now") LocalDateTime now);

}
