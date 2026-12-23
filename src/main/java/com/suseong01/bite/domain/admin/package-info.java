/**
 * admin - 운영 관리(제재·신고·보정·수상) 및 배치 실행·이력 관리 (/api/admin/**).
 * 담당 기능: FUNC-ADMIN-001~006
 * 소유 테이블: member_sanction, batch_job_history
 * 최상위 호출 도메인: 순환 참조 방지를 위해 배치 진입점과 batch_job_history 기록 전담 (외부 facade 없음)
 */
package com.suseong01.bite.domain.admin;
