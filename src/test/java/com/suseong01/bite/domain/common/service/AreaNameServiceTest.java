package com.suseong01.bite.domain.common.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * 동네 이름 추출. FUNC-COMMON-004, AC-COMMON-004-01~05
 */
class AreaNameServiceTest {

	private final AreaNameService service = new AreaNameService();

	@ParameterizedTest
	@CsvSource({
		"서울특별시 마포구 합정동 1-1, 합정",
		"서울특별시 마포구 서교동 395-166, 홍대",
		"서울 마포구 동교동 1, 홍대",
		"부산광역시 부산진구 부전동 1, 서면",
		"부산광역시 부산진구 전포동 1, 전포",
		"서울특별시 종로구 명륜4가 1, 대학로",
		"서울특별시 종로구 누하동 1, 서촌",
		"서울특별시 종로구 가회동 1, 북촌",
		"서울특별시 서대문구 창천동 1, 신촌",
		"서울특별시 광진구 화양동 1, 건대",
		"서울특별시 용산구 용산동2가 1, 해방촌",
		"부산광역시 중구 광복동1가 1, 남포",
		"부산광역시 해운대구 중동 1, 해운대",
		"부산광역시 금정구 장전동 1, 부산대",
		"부산광역시 남구 대연동 1, 경성대",
		"대구광역시 중구 삼덕동1가 1, 동성로",
		"대구광역시 중구 동성로2가 1, 동성로",
		"대구광역시 중구 대봉동 1, 김광석길",
		"대전광역시 중구 은행동 1, 은행동",
		"서울특별시 영등포구 당산동3가 1, 당산",
		"서울특별시 성동구 성수동1가 1, 성수",
		"서울특별시 중구 명동1가 1, 명동",
		"서울특별시 중구 을지로3가 1, 을지로",
		"서울특별시 종로구 종로1가 1, 종로",
		"인천광역시 부평구 산곡동 산 12, 산곡",
		"경기도 수원시 장안구 정자동 1, 정자",
		"충청북도 증평군 증평읍 증평리 1, 증평읍",
		"세종특별자치시 장군면 봉안리 375-5, 장군면"
	})
	@DisplayName("지번 주소에서 동네 이름을 뽑아 별칭을 쓰거나 다듬는다")
	void fromJibun(String jibunAddress, String expected) {
		assertThat(service.findAreaName(jibunAddress, null)).isEqualTo(expected);
	}

	@Test
	@DisplayName("별칭은 정해진 지역에서만 쓴다")
	void aliasOnlyInItsRegion() {
		assertThat(service.findAreaName("대구광역시 수성구 부전동 1", null)).isEqualTo("부전");
	}

	@Test
	@DisplayName("지번 주소에서 못 찾으면 도로명 주소 괄호의 동 이름을 쓴다")
	void fromRoadParentheses() {
		assertThat(service.findAreaName(null, "서울특별시 마포구 와우산로 1, 2층 (서교동, 홍익빌딩)")).isEqualTo("홍대");
		assertThat(service.findAreaName("서울특별시 종로구 세종로 100",
			"서울특별시 종로구 종로 1, 110(일부)호 (종로1가)")).isEqualTo("종로");
	}

	@ParameterizedTest
	@CsvSource(delimiter = '|', value = {
		"충청북도 증평군 증평읍 중앙로 215 | 증평군 증평읍",
		"충청북도 청주시 흥덕구 오송읍 오송생명로 1 | 청주시 오송읍",
		"강원특별자치도 고성군 토성면 미시령옛길 1153 | 고성군 토성면",
		"세종특별자치시 조치원읍 새내11길 8 | 세종특별자치시 조치원읍"
	})
	@DisplayName("동 이름이 없으면 도로명 주소의 읍·면을 시·군과 함께 쓴다")
	void fromRoadTown(String roadAddress, String expected) {
		assertThat(service.findAreaName(null, roadAddress)).isEqualTo(expected);
	}

	@Test
	@DisplayName("번지 뒤의 건물 동 이름은 동네로 보지 않는다")
	void ignoresBuildingName() {
		assertThat(service.findAreaName("서울특별시 종로구 세종로 100 상가동 1층", null)).isNull();
	}

	@Test
	@DisplayName("주소가 없거나 뽑지 못하면 null")
	void unknown() {
		assertThat(service.findAreaName(null, null)).isNull();
		assertThat(service.findAreaName("", " ")).isNull();
		assertThat(service.findAreaName(null, "서울특별시 종로구 종로 1")).isNull();
	}
}
