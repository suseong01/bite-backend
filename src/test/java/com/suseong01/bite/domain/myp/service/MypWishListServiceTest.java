package com.suseong01.bite.domain.myp.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;

import com.suseong01.bite.domain.common.facade.CommonStorageFacade;
import com.suseong01.bite.domain.myp.dto.MypWishListCreateRequest;
import com.suseong01.bite.domain.myp.dto.MypWishListInsertRow;
import com.suseong01.bite.domain.myp.dto.MypWishListResponse;
import com.suseong01.bite.domain.myp.dto.MypWishListRow;
import com.suseong01.bite.domain.myp.dto.MypWishListThumbnailRow;
import com.suseong01.bite.domain.myp.dto.MypWishListUpdateRequest;
import com.suseong01.bite.domain.myp.dto.MypWishListsResponse;
import com.suseong01.bite.domain.myp.exception.MypErrorCode;
import com.suseong01.bite.domain.myp.mapper.MypWishListMapper;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.ErrorCode;
import com.suseong01.bite.global.exception.GlobalErrorCode;
import com.suseong01.bite.global.security.MemberSanctionChecker;

/**
 * 저장 목록 만들기·조회·수정·삭제 서비스. 중복 이름, 남의 목록 접근, 조립. FUNC-MYP-012
 * 매퍼·facade 는 mock 이고 검증기는 실제 객체다. SQL 결과는 MypWishListMapperTest 가 맡는다.
 */
class MypWishListServiceTest {

	private static final long ME = 7L;
	private static final long LIST_ID = 7L;
	private static final LocalDateTime CREATED = LocalDateTime.of(2026, 12, 20, 15, 10, 0);

	private MemberSanctionChecker sanctionChecker;
	private MypWishListMapper mapper;
	private CommonStorageFacade storageFacade;
	private MypWishListService service;

	@BeforeEach
	void setUp() {
		sanctionChecker = mock(MemberSanctionChecker.class);
		mapper = mock(MypWishListMapper.class);
		storageFacade = mock(CommonStorageFacade.class);
		when(storageFacade.toUrl(any())).thenAnswer(call -> "https://cdn.test/" + call.getArgument(0));
		service = new MypWishListService(sanctionChecker, new MypWishListValidator(), mapper, storageFacade);
	}

	private static MypWishListRow row(long id, String name, String memo, long storeCount) {
		return new MypWishListRow(id, name, memo, storeCount, CREATED, CREATED);
	}

	private void assertError(Runnable action, ErrorCode expected) {
		assertThatThrownBy(action::run).isInstanceOfSatisfying(BusinessException.class,
			e -> assertThat(e.getErrorCode()).isEqualTo(expected));
	}

	/** insert 호출 때 생성 키를 채워 준다 */
	private void generatedId(long id) {
		doAnswer(call -> {
			MypWishListInsertRow insertRow = call.getArgument(0);
			org.springframework.test.util.ReflectionTestUtils.setField(insertRow, "id", id);
			return 1;
		}).when(mapper).insert(any());
	}

	@Test
	@DisplayName("목록을 만들면 정규화한 이름·메모로 저장하고 storeCount 0 인 목록을 돌려준다 (AC-MYP-012-01)")
	void createsList() {
		generatedId(LIST_ID);
		when(mapper.findByIdAndMember(LIST_ID, ME)).thenReturn(Optional.of(row(LIST_ID, "주말 브런치", "홍대", 0)));

		MypWishListResponse response = service.create(ME, new MypWishListCreateRequest(" 주말 브런치 ", " 홍대 "));

		assertThat(response.listId()).isEqualTo(LIST_ID);
		assertThat(response.name()).isEqualTo("주말 브런치");
		assertThat(response.storeCount()).isZero();
		assertThat(response.createdAt().getOffset()).isEqualTo(ZoneOffset.ofHours(9));
		verify(mapper).insert(any(MypWishListInsertRow.class));
	}

	@Test
	@DisplayName("내게 이미 있는 이름으로 만들면 WISH_LIST_NAME_DUPLICATE (AC-MYP-012-02)")
	void duplicateNameOnCreate() {
		doThrow(new DuplicateKeyException("uk_wish_list_member_name")).when(mapper).insert(any());

		assertError(() -> service.create(ME, new MypWishListCreateRequest("주말 브런치", null)),
			MypErrorCode.WISH_LIST_NAME_DUPLICATE);
	}

	@Test
	@DisplayName("제재 중인 회원은 목록을 만들 수 없고 DB 를 건드리지 않는다")
	void sanctionedCannotCreate() {
		when(sanctionChecker.isSanctioned(ME)).thenReturn(true);

		assertError(() -> service.create(ME, new MypWishListCreateRequest("a", null)),
			GlobalErrorCode.MEMBER_SANCTIONED);
		verifyNoInteractions(mapper);
	}

	@Test
	@DisplayName("잘못된 입력이면 INVALID_INPUT 이고 저장하지 않는다")
	void invalidInputDoesNotInsert() {
		assertError(() -> service.create(ME, new MypWishListCreateRequest(" ", null)), GlobalErrorCode.INVALID_INPUT);
		verify(mapper, never()).insert(any());
	}

	@Test
	@DisplayName("내 목록을 조회하면 가게 수·대표 사진 URL·전체 저장 개수를 조립한다 (AC-MYP-012-10)")
	void listAssemblesCards() {
		when(mapper.findAllByMember(ME)).thenReturn(List.of(row(2, "B", null, 1), row(1, "A", "메모", 5)));
		when(mapper.countWishes(ME)).thenReturn(12L);
		when(mapper.findTotalThumbnails(ME)).thenReturn(List.of("reviews/t.webp"));
		when(mapper.findThumbnails(ME)).thenReturn(List.of(new MypWishListThumbnailRow(1L, "reviews/a.webp"),
			new MypWishListThumbnailRow(1L, "reviews/b.webp")));

		MypWishListsResponse response = service.list(ME);

		assertThat(response.totalWishCount()).isEqualTo(12);
		assertThat(response.totalThumbnails()).containsExactly("https://cdn.test/reviews/t.webp");
		assertThat(response.items()).hasSize(2);
		assertThat(response.items().get(0).thumbnails()).isEmpty();
		assertThat(response.items().get(1).storeCount()).isEqualTo(5);
		assertThat(response.items().get(1).thumbnails())
			.containsExactly("https://cdn.test/reviews/a.webp", "https://cdn.test/reviews/b.webp");
	}

	@Test
	@DisplayName("목록이 없어도 전체 저장 개수·대표 사진은 내려주고 목록 사진 쿼리는 부르지 않는다")
	void listWhenEmpty() {
		when(mapper.findAllByMember(ME)).thenReturn(List.of());
		when(mapper.countWishes(ME)).thenReturn(3L);
		when(mapper.findTotalThumbnails(ME)).thenReturn(List.of("reviews/t.webp"));

		MypWishListsResponse response = service.list(ME);

		assertThat(response.items()).isEmpty();
		assertThat(response.totalWishCount()).isEqualTo(3);
		assertThat(response.totalThumbnails()).containsExactly("https://cdn.test/reviews/t.webp");
		verify(mapper, never()).findThumbnails(anyLong());
	}

	@Test
	@DisplayName("남의 목록(또는 없는 목록)을 수정하면 WISH_LIST_NOT_FOUND 다 (AC-MYP-012-03)")
	void updateOthersList() {
		when(mapper.update(eq(99L), eq(ME), anyBoolean(), any(), anyBoolean(), any())).thenReturn(0);
		MypWishListUpdateRequest request = new MypWishListUpdateRequest();
		request.setName("새 이름");

		assertError(() -> service.update(ME, 99L, request), MypErrorCode.WISH_LIST_NOT_FOUND);
	}

	@Test
	@DisplayName("다른 목록과 같은 이름으로 바꾸면 WISH_LIST_NAME_DUPLICATE")
	void updateDuplicateName() {
		doThrow(new DuplicateKeyException("uk_wish_list_member_name")).when(mapper)
			.update(eq(LIST_ID), eq(ME), anyBoolean(), any(), anyBoolean(), any());
		MypWishListUpdateRequest request = new MypWishListUpdateRequest();
		request.setName("겹치는 이름");

		assertError(() -> service.update(ME, LIST_ID, request), MypErrorCode.WISH_LIST_NAME_DUPLICATE);
	}

	@Test
	@DisplayName("memo 만 null 로 보내면 메모만 지우고 이름은 건드리지 않는다")
	void updateClearsMemoOnly() {
		when(mapper.update(LIST_ID, ME, false, null, true, null)).thenReturn(1);
		when(mapper.findByIdAndMember(LIST_ID, ME)).thenReturn(Optional.of(row(LIST_ID, "그대로", null, 2)));
		MypWishListUpdateRequest request = new MypWishListUpdateRequest();
		request.setMemo(null);

		MypWishListResponse response = service.update(ME, LIST_ID, request);

		assertThat(response.name()).isEqualTo("그대로");
		assertThat(response.memo()).isNull();
		verify(mapper).update(LIST_ID, ME, false, null, true, null);
	}

	@Test
	@DisplayName("name·memo 를 모두 안 보내면 INVALID_INPUT 이고 DB 를 부르지 않는다")
	void updateWithoutFields() {
		assertError(() -> service.update(ME, LIST_ID, new MypWishListUpdateRequest()), GlobalErrorCode.INVALID_INPUT);
		verifyNoInteractions(mapper);
	}

	@Test
	@DisplayName("남의 목록을 지우면 WISH_LIST_NOT_FOUND, 두 번 지워도 두 번째는 WISH_LIST_NOT_FOUND")
	void deleteOthersOrTwice() {
		when(mapper.delete(LIST_ID, ME)).thenReturn(1, 0);

		service.delete(ME, LIST_ID);

		assertError(() -> service.delete(ME, LIST_ID), MypErrorCode.WISH_LIST_NOT_FOUND);
	}

	@Test
	@DisplayName("경로의 listId 가 1 미만이면 INVALID_INPUT")
	void invalidListId() {
		assertError(() -> service.delete(ME, 0L), GlobalErrorCode.INVALID_INPUT);
		assertError(() -> service.update(ME, -1L, new MypWishListUpdateRequest()), GlobalErrorCode.INVALID_INPUT);
	}

}
