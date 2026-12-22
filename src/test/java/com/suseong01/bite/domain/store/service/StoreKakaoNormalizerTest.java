package com.suseong01.bite.domain.store.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** FUNC-STORE-012 이름·주소 정규화 */
class StoreKakaoNormalizerTest {

	@Test
	@DisplayName("이름은 법인 표기·공백·특수문자·지점 접미어를 뗀다")
	void name() {
		assertThat(StoreKakaoNormalizer.name("(주) BHC 치킨·홍대점")).isEqualTo("bhc치킨홍대");
		assertThat(StoreKakaoNormalizer.name("교촌치킨 본점")).isEqualTo("교촌치킨");
		assertThat(StoreKakaoNormalizer.name("점")).isEqualTo("점");
		assertThat(StoreKakaoNormalizer.name(null)).isEmpty();
	}

	@Test
	@DisplayName("괄호 설명은 버리고 &는 앤으로 본다")
	void nameNotes() {
		assertThat(StoreKakaoNormalizer.name("콜렉티보(COLECTIVO) 판교테크원점")).isEqualTo("콜렉티보판교테크원");
		assertThat(StoreKakaoNormalizer.name("라운지 & 바")).isEqualTo(StoreKakaoNormalizer.name("라운지 앤 바"));
		assertThat(StoreKakaoNormalizer.name("(가마솥)")).isEqualTo("가마솥");
	}

	@Test
	@DisplayName("띄어 쓴 지점명만 뗀다")
	void nameWithoutBranch() {
		assertThat(StoreKakaoNormalizer.nameWithoutBranch("몽땅치킨 만수점")).isEqualTo("몽땅치킨");
		assertThat(StoreKakaoNormalizer.nameWithoutBranch("홍콩 반점")).isEqualTo(StoreKakaoNormalizer.name("홍콩 반점"));
		assertThat(StoreKakaoNormalizer.nameWithoutBranch("전주식당")).isEqualTo("전주식당");
	}

	@Test
	@DisplayName("주소는 시도 약칭으로 맞추고 건물번호·번지까지만 남긴다")
	void address() {
		assertThat(StoreKakaoNormalizer.address("서울특별시 강북구 번동 415-4 (지상1층)"))
			.isEqualTo("서울 강북구 번동 415-4");
		assertThat(StoreKakaoNormalizer.address("서울특별시 영등포구 63로 45 (여의도동,시범아파트상가1층9호)"))
			.isEqualTo("서울 영등포구 63로 45");
		assertThat(StoreKakaoNormalizer.address("경상북도 포항시 남구 해도동 79-1 대해종합시장 48호"))
			.isEqualTo("경북 포항시 남구 해도동 79-1");
		assertThat(StoreKakaoNormalizer.address("전남광주통합특별시 동구 충장로 1, 2층"))
			.isEqualTo(StoreKakaoNormalizer.address("광주 동구 충장로 1"));
	}

	@Test
	@DisplayName("번호가 없는 주소는 비교하지 않는다")
	void addressWithoutNumber() {
		assertThat(StoreKakaoNormalizer.address("서울특별시 마포구 서교동")).isEmpty();
		assertThat(StoreKakaoNormalizer.address(null)).isEmpty();
	}

	@Test
	@DisplayName("검색어에 붙일 지역은 시·군·구까지다")
	void district() {
		assertThat(StoreKakaoNormalizer.district("경기도 고양시 덕양구 서정로 5")).isEqualTo("경기 고양시 덕양구");
		assertThat(StoreKakaoNormalizer.district(null)).isEmpty();
	}
}
