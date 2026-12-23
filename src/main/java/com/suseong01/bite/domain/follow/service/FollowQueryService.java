package com.suseong01.bite.domain.follow.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.suseong01.bite.domain.common.facade.CommonStorageFacade;
import com.suseong01.bite.domain.follow.dto.FollowMemberResponse;
import com.suseong01.bite.domain.follow.dto.FollowMemberRow;
import com.suseong01.bite.domain.follow.dto.FollowProfileResponse;
import com.suseong01.bite.domain.follow.dto.FollowProfileRow;
import com.suseong01.bite.domain.follow.exception.FollowErrorCode;
import com.suseong01.bite.domain.follow.mapper.FollowMapper;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.GlobalErrorCode;
import com.suseong01.bite.global.response.PageResponse;

import lombok.RequiredArgsConstructor;

/**
 * 팔로워·팔로잉 목록, 닉네임 검색, 리뷰어 프로필 조회. FUNC-FOLLOW-002, FUNC-FOLLOW-003, FUNC-FOLLOW-005
 */
@Service
@RequiredArgsConstructor
public class FollowQueryService {

	private static final int DEFAULT_SIZE = 20;
	private static final int MAX_SIZE = 50;
	private static final int MAX_KEYWORD_LENGTH = 30;

	private final FollowMapper followMapper;
	private final CommonStorageFacade storageFacade;

	/** FUNC-FOLLOW-002 */
	public PageResponse<FollowMemberResponse> followers(Long myId, Long memberId, Integer page, Integer size) {
		PageQuery query = parsePage(page, size);
		requireActive(memberId, myId);
		return toPage(followMapper.findFollowers(memberId, myId, query.offset(), query.size()), myId, query,
			followMapper.countFollowers(memberId));
	}

	/** FUNC-FOLLOW-002 */
	public PageResponse<FollowMemberResponse> followings(Long myId, Long memberId, Integer page, Integer size) {
		PageQuery query = parsePage(page, size);
		requireActive(memberId, myId);
		return toPage(followMapper.findFollowings(memberId, myId, query.offset(), query.size()), myId, query,
			followMapper.countFollowings(memberId));
	}

	/**
	 * FUNC-FOLLOW-005
	 *
	 * @throws BusinessException 검색어가 없거나 공백뿐이거나 30자를 넘으면 {@code INVALID_INPUT}
	 */
	public PageResponse<FollowMemberResponse> search(Long myId, String nickname, Integer page, Integer size) {
		String keyword = nickname == null ? "" : nickname.strip();
		if (keyword.isEmpty() || keyword.codePointCount(0, keyword.length()) > MAX_KEYWORD_LENGTH) {
			throw new BusinessException(GlobalErrorCode.INVALID_INPUT);
		}
		PageQuery query = parsePage(page, size);
		// 이스케이프 문자는 ! 이고 SQL 의 ESCAPE '!' 와 짝이다
		String pattern = keyword.replace("!", "!!").replace("%", "!%").replace("_", "!_");
		return toPage(followMapper.searchByNickname(keyword, pattern, myId, query.offset(), query.size()), myId, query,
			followMapper.countByNickname(pattern, myId));
	}

	/**
	 * FUNC-FOLLOW-003
	 *
	 * @param myId 로그인 회원 ID. 비회원이면 null
	 */
	public FollowProfileResponse profile(Long myId, Long memberId) {
		FollowProfileRow row = requireActive(memberId, myId);
		return new FollowProfileResponse(
			row.getMemberId(),
			row.getNickname(),
			toUrl(row.getProfileImageKey()),
			row.getReviewCount(),
			followMapper.findCategoryCounts(memberId),
			followMapper.findExpertCategories(memberId),
			row.getFollowerCount(),
			row.getFollowingCount(),
			myId == null ? null : row.isFollowedByMe(),
			memberId.equals(myId));
	}

	private FollowProfileRow requireActive(Long memberId, Long myId) {
		if (memberId < 1) {
			throw new BusinessException(GlobalErrorCode.INVALID_INPUT);
		}
		return followMapper.findProfile(memberId, myId)
			.orElseThrow(() -> new BusinessException(FollowErrorCode.MEMBER_NOT_FOUND));
	}

	private PageQuery parsePage(Integer page, Integer size) {
		int pageNumber = page == null ? 0 : page;
		int pageSize = size == null ? DEFAULT_SIZE : size;
		if (pageNumber < 0 || pageSize < 1 || pageSize > MAX_SIZE) {
			throw new BusinessException(GlobalErrorCode.INVALID_INPUT);
		}
		return new PageQuery(pageNumber, pageSize);
	}

	private PageResponse<FollowMemberResponse> toPage(List<FollowMemberRow> rows, Long myId, PageQuery query,
		long totalCount) {
		List<FollowMemberResponse> items = rows.stream()
			.map(row -> new FollowMemberResponse(row.getMemberId(), row.getNickname(),
				toUrl(row.getProfileImageKey()), row.getReviewCount(), row.isFollowedByMe(),
				row.getMemberId().equals(myId)))
			.toList();
		return PageResponse.of(items, query.page(), query.size(), totalCount);
	}

	private String toUrl(String key) {
		return key == null ? null : storageFacade.toUrl(key);
	}

	private record PageQuery(int page, int size) {

		long offset() {
			return (long) page * size;
		}
	}
}
