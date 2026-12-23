package com.suseong01.bite.domain.review.dto;

/**
 * 검증을 마친 가게별 리뷰 목록 조회 조건. 매퍼에 그대로 넘긴다. FUNC-REVIEW-005
 * 정렬은 enum 두 개로만 표현하므로 사용자 입력 문자열이 SQL 에 들어가지 않는다.
 *
 * @param storeId       가게 ID
 * @param memberId      로그인 회원 ID. 비회원이면 null (북마크·내 리뷰 표시에만 쓴다)
 * @param sortField     정렬 기준
 * @param sortDirection 정렬 방향. 값이 같으면 reviewId 내림차순으로 한 번 더 정렬한다
 * @param page          0부터 시작하는 페이지 번호
 * @param size          페이지 크기(1~50)
 */
public record ReviewListCondition(
	Long storeId,
	Long memberId,
	ReviewListSortField sortField,
	ReviewListSortDirection sortDirection,
	int page,
	int size) {

	/** SQL {@code LIMIT} 에 넘길 건너뛸 행 수 */
	public long offset() {
		return (long) page * size;
	}
}
