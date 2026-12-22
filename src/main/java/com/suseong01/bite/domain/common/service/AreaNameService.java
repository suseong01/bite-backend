package com.suseong01.bite.domain.common.service;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.stereotype.Service;

/**
 * 가게 주소에서 화면에 보여 줄 동네 이름을 뽑는다. 저장하지 않고 응답을 만들 때 계산한다. FUNC-COMMON-004
 */
@Service
public class AreaNameService {

	/** 지번 주소의 동·읍·면·N가 토큰 */
	private static final Pattern JIBUN_AREA = Pattern.compile("[가-힣][가-힣0-9·.]*(동|읍|면|[0-9]가)");

	/** 번지가 시작하는 토큰. 그 뒤는 건물명이라 보지 않는다("산곡동" 같은 동 이름은 번지가 아니다) */
	private static final Pattern LOT_NUMBER = Pattern.compile("(산$|산?[0-9]).*");

	/** 도로명 주소 괄호의 첫 항목이 동·N가인 경우 */
	private static final Pattern ROAD_AREA = Pattern.compile("\\(\\s*([가-힣][가-힣0-9·.]*(?:동|[0-9]가))\\s*[,)]");

	private static final Pattern EUP_MYEON = Pattern.compile("[가-힣][가-힣0-9·.]*(읍|면)");

	private static final Pattern STREET_SECTION = Pattern.compile("[0-9]+가$");

	/** 동 이름 대신 상권 이름을 쓰는 곳. 키는 (시도 약칭, 시군구, 동) */
	private static final Map<AliasKey, String> ALIASES = Map.of(
		new AliasKey("서울", "마포구", "서교동"), "홍대",
		new AliasKey("서울", "마포구", "동교동"), "홍대",
		new AliasKey("부산", "부산진구", "부전동"), "서면");

	/**
	 * 지번 주소에서 먼저 찾고, 없으면 도로명 주소 괄호에서 찾는다.
	 * 둘 다 없으면 도로명 주소 본문의 읍·면을 "시·군 읍·면"(예: 진천군 덕산읍)으로 그대로 쓴다.
	 *
	 * @param jibunAddress 지번 주소(없으면 {@code null})
	 * @param roadAddress  도로명 주소(없으면 {@code null})
	 * @return 동네 이름. 뽑지 못하면 {@code null}
	 */
	public String findAreaName(String jibunAddress, String roadAddress) {
		String area = findInJibun(jibunAddress);
		if (area != null) {
			return toDisplayName(jibunAddress, area);
		}
		area = findInRoad(roadAddress);
		return area == null ? findCityAndTown(roadAddress) : toDisplayName(roadAddress, area);
	}

	private String findInJibun(String address) {
		if (address == null) {
			return null;
		}
		String[] tokens = address.strip().split("\\s+");
		// 첫 토큰은 시도라 건너뛴다
		for (int i = 1; i < tokens.length; i++) {
			if (LOT_NUMBER.matcher(tokens[i]).matches()) {
				break;
			}
			if (JIBUN_AREA.matcher(tokens[i]).matches()) {
				return tokens[i];
			}
		}
		return null;
	}

	/** 법정동 괄호는 주소 끝에 붙으므로 마지막으로 맞는 것을 쓴다 */
	private String findInRoad(String address) {
		if (address == null) {
			return null;
		}
		Matcher matcher = ROAD_AREA.matcher(address);
		String area = null;
		while (matcher.find()) {
			area = matcher.group(1);
		}
		return area;
	}

	private String findCityAndTown(String address) {
		if (address == null) {
			return null;
		}
		String[] tokens = address.strip().split("\\s+");
		for (int i = 1; i < tokens.length; i++) {
			if (LOT_NUMBER.matcher(tokens[i]).matches()) {
				break;
			}
			if (EUP_MYEON.matcher(tokens[i]).matches()) {
				// 세종처럼 시·군 없이 읍·면이 바로 오면 시도 이름을 붙인다
				return tokens[i == 1 ? 0 : 1] + " " + tokens[i];
			}
		}
		return null;
	}

	private String toDisplayName(String address, String area) {
		String[] tokens = address.strip().split("\\s+");
		if (tokens.length > 1 && tokens[0].length() >= 2) {
			String alias = ALIASES.get(new AliasKey(tokens[0].substring(0, 2), tokens[1], area));
			if (alias != null) {
				return alias;
			}
		}
		String name = STREET_SECTION.matcher(area).replaceFirst("");
		// "명동"처럼 떼면 한 글자만 남는 이름은 그대로 둔다
		return name.endsWith("동") && name.length() > 2 ? name.substring(0, name.length() - 1) : name;
	}

	private record AliasKey(String sido, String sigungu, String dong) {
	}
}
