package com.suseong01.bite.domain.myp.service;

import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import com.suseong01.bite.domain.common.facade.CommonStorageFacade;
import com.suseong01.bite.domain.myp.dto.MypWishListCreateRequest;
import com.suseong01.bite.domain.myp.dto.MypWishListInput;
import com.suseong01.bite.domain.myp.dto.MypWishListInsertRow;
import com.suseong01.bite.domain.myp.dto.MypWishListResponse;
import com.suseong01.bite.domain.myp.dto.MypWishListRow;
import com.suseong01.bite.domain.myp.dto.MypWishListSummaryResponse;
import com.suseong01.bite.domain.myp.dto.MypWishListThumbnailRow;
import com.suseong01.bite.domain.myp.dto.MypWishListUpdateRequest;
import com.suseong01.bite.domain.myp.dto.MypWishListsResponse;
import com.suseong01.bite.domain.myp.exception.MypErrorCode;
import com.suseong01.bite.domain.myp.mapper.MypWishListMapper;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.GlobalErrorCode;
import com.suseong01.bite.global.security.MemberSanctionChecker;

import lombok.RequiredArgsConstructor;

/**
 * 저장 목록 만들기·조회·수정·삭제. FUNC-MYP-012, API-MYP-013·014·016·017
 * 소유 확인은 모든 SQL 의 member_id 조건으로 하고, 없거나 남의 목록이면 똑같이 WISH_LIST_NOT_FOUND 다(존재를 숨긴다).
 * 이름 중복은 미리 조회하지 않고 UNIQUE(member_id, name) 위반으로 판단해 동시 요청에도 안전하다.
 */
@Service
@RequiredArgsConstructor
public class MypWishListService {

	/** 한국 표준시. DB 벽시계 시각에 +09:00 을 붙일 때 쓴다 */
	private static final ZoneId KST = ZoneId.of("Asia/Seoul");

	private final MemberSanctionChecker memberSanctionChecker;
	private final MypWishListValidator validator;
	private final MypWishListMapper mapper;
	private final CommonStorageFacade storageFacade;

	/**
	 * 목록을 만든다. 새 기록이라 제재 중인 회원은 막는다.
	 *
	 * @throws BusinessException {@code MEMBER_SANCTIONED}, {@code INVALID_INPUT}, {@code WISH_LIST_NAME_DUPLICATE}
	 */
	public MypWishListResponse create(Long memberId, MypWishListCreateRequest request) {
		if (memberSanctionChecker.isSanctioned(memberId)) {
			throw new BusinessException(GlobalErrorCode.MEMBER_SANCTIONED);
		}
		MypWishListInput input = validator.validateCreate(request);
		MypWishListInsertRow row = MypWishListInsertRow.builder()
			.memberId(memberId)
			.name(input.name())
			.memo(input.memo())
			.build();
		try {
			mapper.insert(row);
		} catch (DuplicateKeyException duplicate) {
			throw new BusinessException(MypErrorCode.WISH_LIST_NAME_DUPLICATE);
		}
		return toResponse(requireOwned(row.getId(), memberId));
	}

	/** 내 목록 전체와 "전체 저장" 개수·대표 사진. 쿼리 수는 목록 수와 관계없이 고정이다(N+1 방지) */
	public MypWishListsResponse list(Long memberId) {
		List<MypWishListRow> rows = mapper.findAllByMember(memberId);
		long totalWishCount = mapper.countWishes(memberId);
		// 목록이 없어도 저장한 가게는 있을 수 있어 아래 반환보다 먼저 읽는다
		List<String> totalThumbnails = mapper.findTotalThumbnails(memberId).stream()
			.map(storageFacade::toUrl)
			.toList();
		if (rows.isEmpty()) {
			return new MypWishListsResponse(totalWishCount, totalThumbnails, List.of());
		}
		Map<Long, List<String>> thumbnails = mapper.findThumbnails(memberId).stream()
			.collect(Collectors.groupingBy(MypWishListThumbnailRow::getListId,
				Collectors.mapping(thumbnail -> storageFacade.toUrl(thumbnail.getImageKey()), Collectors.toList())));
		List<MypWishListSummaryResponse> items = rows.stream()
			.map(row -> new MypWishListSummaryResponse(row.getListId(), row.getName(), row.getMemo(),
				row.getStoreCount(), thumbnails.getOrDefault(row.getListId(), List.of()),
				row.getCreatedAt().atZone(KST).toOffsetDateTime(), row.getUpdatedAt().atZone(KST).toOffsetDateTime()))
			.toList();
		return new MypWishListsResponse(totalWishCount, totalThumbnails, items);
	}

	/**
	 * 보낸 필드만 바꾼다. 자기 자신의 현재 이름과 같은 값은 중복이 아니다(UNIQUE 는 다른 행만 걸린다).
	 *
	 * @throws BusinessException {@code INVALID_INPUT}, {@code WISH_LIST_NOT_FOUND}, {@code WISH_LIST_NAME_DUPLICATE}
	 */
	public MypWishListResponse update(Long memberId, Long listId, MypWishListUpdateRequest request) {
		requirePositive(listId);
		MypWishListInput input = validator.validateUpdate(request);
		int updated;
		try {
			updated = mapper.update(listId, memberId, input.nameSent(), input.name(), input.memoSent(), input.memo());
		} catch (DuplicateKeyException duplicate) {
			throw new BusinessException(MypErrorCode.WISH_LIST_NAME_DUPLICATE);
		}
		if (updated == 0) {
			throw new BusinessException(MypErrorCode.WISH_LIST_NOT_FOUND);
		}
		return toResponse(requireOwned(listId, memberId));
	}

	/**
	 * 목록을 지운다. 담긴 가게와의 연결만 함께 지워지고 wish 는 그대로다. 복구 기능은 없다.
	 *
	 * @throws BusinessException {@code WISH_LIST_NOT_FOUND}(없거나 이미 지웠거나 남의 목록)
	 */
	public void delete(Long memberId, Long listId) {
		requirePositive(listId);
		if (mapper.delete(listId, memberId) == 0) {
			throw new BusinessException(MypErrorCode.WISH_LIST_NOT_FOUND);
		}
	}

	/** 경로의 ID 는 1 이상 정수여야 한다 */
	private void requirePositive(Long id) {
		if (id == null || id <= 0) {
			throw new BusinessException(GlobalErrorCode.INVALID_INPUT);
		}
	}

	private MypWishListRow requireOwned(Long listId, Long memberId) {
		return mapper.findByIdAndMember(listId, memberId)
			.orElseThrow(() -> new BusinessException(MypErrorCode.WISH_LIST_NOT_FOUND));
	}

	private MypWishListResponse toResponse(MypWishListRow row) {
		return new MypWishListResponse(row.getListId(), row.getName(), row.getMemo(), row.getStoreCount(),
			row.getCreatedAt().atZone(KST).toOffsetDateTime(), row.getUpdatedAt().atZone(KST).toOffsetDateTime());
	}

}
