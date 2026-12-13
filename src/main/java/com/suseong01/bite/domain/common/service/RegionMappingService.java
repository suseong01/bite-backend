package com.suseong01.bite.domain.common.service;

import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Service;

import com.suseong01.bite.domain.common.service.RegionService.SigunguKey;

import lombok.RequiredArgsConstructor;

/**
 * 가게 주소의 시도·시군구를 지역 트리의 시군구(SIGUNGU)에 연결한다. FUNC-COMMON-003
 * 도로명 주소를 먼저 해석하고, 안 되면 지번 주소로 다시 해석한다.
 * 해석하지 못하면 빈 값을 돌려주며, 실패 건 기록은 호출하는 쪽(store 동기화)이 한다.
 * (매핑 표는 {@code scripts/preprocess_stores.py} 와 같은 내용이며 이 클래스가 기준이다)
 */
@Service
@RequiredArgsConstructor
public class RegionMappingService {

	private static final String SEJONG = "세종특별자치시";
	private static final String JEONNAM_GWANGJU = "전남광주통합특별시";
	private static final String GWANGJU = "광주광역시";
	private static final String JEONNAM = "전라남도";

	/** 전남광주통합특별시 주소에서 광주광역시에 속하는 구 (나머지 22개 시·군은 전라남도) */
	private static final Set<String> GWANGJU_GU = Set.of("광산구", "남구", "동구", "북구", "서구");

	/** 시도 약칭·옛 이름 → 정식 이름 */
	private static final Map<String, String> SIDO_ALIASES = Map.ofEntries(
		Map.entry("서울", "서울특별시"),
		Map.entry("서울시", "서울특별시"),
		Map.entry("부산", "부산광역시"),
		Map.entry("부산시", "부산광역시"),
		Map.entry("대구", "대구광역시"),
		Map.entry("대구시", "대구광역시"),
		Map.entry("인천", "인천광역시"),
		Map.entry("인천시", "인천광역시"),
		Map.entry("광주", GWANGJU),
		Map.entry("광주시", GWANGJU),
		Map.entry("대전", "대전광역시"),
		Map.entry("대전시", "대전광역시"),
		Map.entry("울산", "울산광역시"),
		Map.entry("울산시", "울산광역시"),
		Map.entry("세종", SEJONG),
		Map.entry("세종시", SEJONG),
		Map.entry("경기", "경기도"),
		Map.entry("강원", "강원특별자치도"),
		Map.entry("강원도", "강원특별자치도"),
		Map.entry("충북", "충청북도"),
		Map.entry("충남", "충청남도"),
		Map.entry("전북", "전북특별자치도"),
		Map.entry("전라북도", "전북특별자치도"),
		Map.entry("전남", JEONNAM),
		Map.entry("경북", "경상북도"),
		Map.entry("경남", "경상남도"),
		Map.entry("제주", "제주특별자치도"),
		Map.entry("제주도", "제주특별자치도"));

	/** 과거 행정구역·통폐합·개편 보정: (정규화한 시도, 원 시군구) → (정식 시도, 정식 시군구) */
	private static final Map<SigunguKey, SigunguKey> SIGUNGU_ALIASES = Map.ofEntries(
		alias("경상북도", "군위군", "대구광역시", "군위군"),
		alias("인천광역시", "남구", "인천광역시", "미추홀구"),
		// 2026.07 개편 이전 옛 인천 구 표기가 남아 있을 경우의 폴백
		alias("인천광역시", "서구", "인천광역시", "서해구"),
		alias("인천광역시", "동구", "인천광역시", "제물포구"),
		alias("인천광역시", "중구", "인천광역시", "제물포구"),
		alias("경기도", "여주군", "경기도", "여주시"),
		alias("경기도", "양주군", "경기도", "양주시"),
		alias("경기도", "포천군", "경기도", "포천시"),
		alias("경기도", "광주군", "경기도", "광주시"),
		alias("경기도", "화성군", "경기도", "화성시"),
		alias("경기도", "김포군", "경기도", "김포시"),
		alias("경기도", "용인군", "경기도", "용인시"),
		alias("경기도", "파주군", "경기도", "파주시"),
		alias("경기도", "이천군", "경기도", "이천시"),
		alias("경기도", "안성군", "경기도", "안성시"),
		alias("충청남도", "당진군", "충청남도", "당진시"),
		alias("충청남도", "연기군", SEJONG, SEJONG),
		alias("충청북도", "청원군", "충청북도", "청주시"),
		alias("경상남도", "마산시", "경상남도", "창원시"),
		alias("경상남도", "진해시", "경상남도", "창원시"),
		alias("경상남도", "창원군", "경상남도", "창원시"),
		alias("경상남도", "양산군", "경상남도", "양산시"),
		alias("경상남도", "김해군", "경상남도", "김해시"),
		alias("경상남도", "거제군", "경상남도", "거제시"),
		alias("경상남도", "사천군", "경상남도", "사천시"),
		alias("경상남도", "통영군", "경상남도", "통영시"),
		alias("경상남도", "밀양군", "경상남도", "밀양시"),
		alias("제주특별자치도", "북제주군", "제주특별자치도", "제주시"),
		alias("제주특별자치도", "남제주군", "제주특별자치도", "서귀포시"),
		alias("울산광역시", "울산군", "울산광역시", "울주군"));

	private final RegionService regionService;

	/**
	 * 주소에 해당하는 시군구 region ID를 찾는다.
	 *
	 * @param roadAddress 도로명 주소(없으면 {@code null})
	 * @param jibunAddress 지번 주소(없으면 {@code null})
	 * @return 시군구 ID. 주소가 없거나 시드에 없는 지역이면 빈 값
	 */
	public Optional<Integer> findRegionId(String roadAddress, String jibunAddress) {
		Map<SigunguKey, Integer> index = regionService.findSigunguIdIndex();

		for (String address : new String[] {roadAddress, jibunAddress}) {
			Optional<Integer> regionId = resolve(address, index);
			if (regionId.isPresent()) {
				return regionId;
			}
		}
		return Optional.empty();
	}

	private Optional<Integer> resolve(String address, Map<SigunguKey, Integer> index) {
		if (address == null || address.isBlank()) {
			return Optional.empty();
		}
		String[] tokens = address.trim().split("\\s+");

		String sido = SIDO_ALIASES.getOrDefault(tokens[0], tokens[0]);

		// 세종특별자치시는 두 번째 토큰이 읍·면·도로명이어도 같은 이름의 시군구 행으로 연결한다
		if (SEJONG.equals(sido)) {
			Integer regionId = index.get(new SigunguKey(SEJONG, SEJONG));
			if (regionId != null) {
				return Optional.of(regionId);
			}
		}

		if (tokens.length < 2) {
			return Optional.empty();
		}
		String sigungu = tokens[1];

		// 전남광주통합특별시: 두 번째 토큰으로 광주광역시 / 전라남도를 나눈다
		if (JEONNAM_GWANGJU.equals(sido)) {
			sido = GWANGJU_GU.contains(sigungu) ? GWANGJU : JEONNAM;
		}

		// 시 아래 일반구(예: 수원시 장안구)는 세 번째 토큰이라 두 번째 토큰(시)까지만 본다
		SigunguKey key = new SigunguKey(sido, sigungu);
		return Optional.ofNullable(index.get(SIGUNGU_ALIASES.getOrDefault(key, key)));
	}

	private static Map.Entry<SigunguKey, SigunguKey> alias(String fromSido, String fromSigungu,
		String toSido, String toSigungu) {
		return Map.entry(new SigunguKey(fromSido, fromSigungu), new SigunguKey(toSido, toSigungu));
	}
}
