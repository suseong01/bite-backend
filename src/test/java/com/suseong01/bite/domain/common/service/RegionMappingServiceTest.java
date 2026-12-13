package com.suseong01.bite.domain.common.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.suseong01.bite.domain.common.CommonTestFixtures;

/**
 * FUNC-COMMON-003 주소 → 시군구 지역 매핑
 */
class RegionMappingServiceTest {

	private final RegionService regionService = new RegionService(CommonTestFixtures::regions);
	private final RegionMappingService mappingService = new RegionMappingService(regionService);

	@Test
	@DisplayName("AC-COMMON-003-01: 서울 마포구 주소는 마포구 region_id를 가진다")
	void seoulMapo() {
		assertThat(mappingService.findRegionId("서울 마포구 월드컵북로 1", null)).contains(100);
		assertThat(mappingService.findRegionId("서울특별시 마포구 월드컵북로 1", null)).contains(100);
	}

	@Test
	@DisplayName("AC-COMMON-003-04: 부산 해운대구 주소는 해운대구 region_id를 가진다")
	void busanHaeundae() {
		assertThat(mappingService.findRegionId("부산 해운대구 해운대해변로 1", null)).contains(110);
	}

	@Test
	@DisplayName("AC-COMMON-003-05: 시 아래 일반구가 있는 주소는 시 단위로 연결한다")
	void suwonJangan() {
		assertThat(mappingService.findRegionId("경기도 수원시 장안구 정자동 1", null)).contains(120);
	}

	@Test
	@DisplayName("AC-COMMON-003-06: 세종특별자치시 주소는 두 번째 토큰과 관계없이 같은 이름의 시군구가 된다")
	void sejong() {
		assertThat(mappingService.findRegionId("세종특별자치시 한누리대로 2130", null)).contains(130);
		assertThat(mappingService.findRegionId("세종특별자치시 조치원읍 새내로 1", null)).contains(130);
		assertThat(mappingService.findRegionId("세종 금남면 1", null)).contains(130);
	}

	@Test
	@DisplayName("AC-COMMON-003-07: 전남광주통합특별시의 광주 구 주소는 광주광역시 아래 구가 된다")
	void jeonnamGwangjuGwangjuGu() {
		assertThat(mappingService.findRegionId("전남광주통합특별시 광산구 첨단과기로 1", null)).contains(140);
		assertThat(mappingService.findRegionId("전남광주통합특별시 남구 봉선로 1", null)).contains(141);
	}

	@Test
	@DisplayName("AC-COMMON-003-08: 전남광주통합특별시의 시·군 주소는 전라남도 아래 시군구가 된다")
	void jeonnamGwangjuJeonnam() {
		assertThat(mappingService.findRegionId("전남광주통합특별시 여수시 여수산단로 1", null)).contains(150);
	}

	@Test
	@DisplayName("인천 개편 이후 구 이름은 그대로 연결하고, 옛 구 이름은 개편 후 구로 보정한다")
	void incheon() {
		assertThat(mappingService.findRegionId("인천광역시 서해구 가정로 1", null)).contains(160);
		assertThat(mappingService.findRegionId("인천광역시 중구 신포로 1", null)).contains(161);
	}

	@Test
	@DisplayName("옛 군 이름은 현재 시로 보정한다")
	void formerCounty() {
		assertThat(mappingService.findRegionId("경기도 여주군 여주읍 1", null)).contains(121);
	}

	@Test
	@DisplayName("AC-COMMON-003-03: 주소가 없거나 해석할 수 없으면 빈 값을 돌려준다")
	void unresolvable() {
		assertThat(mappingService.findRegionId(null, null)).isEmpty();
		assertThat(mappingService.findRegionId("", "  ")).isEmpty();
		assertThat(mappingService.findRegionId("서울", null)).isEmpty();
		assertThat(mappingService.findRegionId("68-5 68동 1", null)).isEmpty();
		assertThat(mappingService.findRegionId("서울특별시 없는구 1", null)).isEmpty();
	}

	@Test
	@DisplayName("도로명 주소를 해석할 수 없으면 지번 주소로 다시 해석한다")
	void fallsBackToJibunAddress() {
		assertThat(mappingService.findRegionId("알 수 없는 주소", "서울 강남구 역삼동 1")).contains(101);
		assertThat(mappingService.findRegionId(null, "서울 강남구 역삼동 1")).contains(101);
	}

	@Test
	@DisplayName("도로명 주소가 해석되면 지번 주소는 보지 않는다")
	void roadAddressFirst() {
		assertThat(mappingService.findRegionId("서울 마포구 1", "서울 강남구 1")).contains(100);
	}
}
