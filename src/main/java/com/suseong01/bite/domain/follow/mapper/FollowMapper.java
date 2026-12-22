package com.suseong01.bite.domain.follow.mapper;

import java.util.List;
import java.util.Optional;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.suseong01.bite.domain.follow.dto.FollowCategoryCount;
import com.suseong01.bite.domain.follow.dto.FollowMemberRow;
import com.suseong01.bite.domain.follow.dto.FollowProfileRow;

/**
 * member_follow 접근과 회원 목록·프로필 조회. FUNC-FOLLOW-001, 002, 003, 005
 * member·review·store·category·reviewer_expertise 는 읽기만 한다. 탈퇴 회원은 조건으로 뺀다.
 * {@code viewerId} 는 로그인 회원이며 followedByMe 계산에 쓴다.
 */
@Mapper
public interface FollowMapper {

	/** 이미 있으면 아무것도 하지 않는다 */
	void insertIgnore(@Param("followerId") Long followerId, @Param("followingId") Long followingId);

	void delete(@Param("followerId") Long followerId, @Param("followingId") Long followingId);

	/** memberId 를 팔로우하는 회원. 최근 팔로우순 */
	List<FollowMemberRow> findFollowers(@Param("memberId") Long memberId, @Param("viewerId") Long viewerId,
		@Param("offset") long offset, @Param("size") int size);

	long countFollowers(@Param("memberId") Long memberId);

	/** memberId 가 팔로우하는 회원. 최근 팔로우순 */
	List<FollowMemberRow> findFollowings(@Param("memberId") Long memberId, @Param("viewerId") Long viewerId,
		@Param("offset") long offset, @Param("size") int size);

	long countFollowings(@Param("memberId") Long memberId);

	/**
	 * 본인을 뺀 ACTIVE 회원의 닉네임 부분 일치 검색. 완전 일치, 앞부분 일치, 그 외 순
	 *
	 * @param keyword 완전 일치 비교에 쓰는 원래 검색어
	 * @param pattern {@code !} 로 이스케이프한 LIKE 용 검색어
	 */
	List<FollowMemberRow> searchByNickname(@Param("keyword") String keyword, @Param("pattern") String pattern,
		@Param("viewerId") Long viewerId, @Param("offset") long offset, @Param("size") int size);

	long countByNickname(@Param("pattern") String pattern, @Param("viewerId") Long viewerId);

	/** ACTIVE 회원이 아니면 빈 값. viewerId 는 비회원이면 null */
	Optional<FollowProfileRow> findProfile(@Param("memberId") Long memberId, @Param("viewerId") Long viewerId);

	/** 공개 리뷰가 있는 기본 카테고리만, 리뷰 많은 순 */
	List<FollowCategoryCount> findCategoryCounts(@Param("memberId") Long memberId);

	/** 전문 분야 이름, 리뷰 수 많은 순 */
	List<String> findExpertCategories(@Param("memberId") Long memberId);
}
