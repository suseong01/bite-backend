package com.suseong01.bite.domain.common.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import com.suseong01.bite.domain.common.dto.CommonRegionListResponse;
import com.suseong01.bite.domain.common.dto.CommonRegionNode;
import com.suseong01.bite.domain.common.dto.CommonRegionRow;
import com.suseong01.bite.domain.common.mapper.RegionMapper;

import lombok.RequiredArgsConstructor;

/**
 * 지역 마스터 조회(서버 메모리 캐시). FUNC-COMMON-003, API-COMMON-002
 */
@Service
@RequiredArgsConstructor
public class RegionService {

	private static final String LEVEL_COUNTRY = "COUNTRY";
	private static final String LEVEL_SIGUNGU = "SIGUNGU";

	private final RegionMapper regionMapper;

	/** 시도 이름과 시군구 이름으로 시군구를 찾는 키 */
	public record SigunguKey(String sidoName, String sigunguName) {

	}

	/** 전국 > 시도 > 시군구 트리. 각 단계는 이름 가나다순이며 최상위는 전국 1개다 */
	@Cacheable("regionTree")
	public CommonRegionListResponse getRegionTree() {
		List<CommonRegionRow> rows = regionMapper.selectAll();

		Map<Integer, List<CommonRegionRow>> childrenByParent = new HashMap<>();
		for (CommonRegionRow row : rows) {
			if (row.getParentId() != null) {
				childrenByParent.computeIfAbsent(row.getParentId(), k -> new ArrayList<>()).add(row);
			}
		}

		List<CommonRegionNode> roots = rows.stream()
			.filter(row -> LEVEL_COUNTRY.equals(row.getLevel()))
			.sorted(byName())
			.map(row -> toNode(row, childrenByParent))
			.toList();
		return CommonRegionListResponse.builder()
			.items(roots)
			.build();
	}

	/** (시도 이름, 시군구 이름) → 시군구 region ID. 주소 매핑(FUNC-COMMON-003)이 쓴다 */
	@Cacheable("sigunguIndex")
	public Map<SigunguKey, Integer> findSigunguIdIndex() {
		List<CommonRegionRow> rows = regionMapper.selectAll();

		Map<Integer, String> namesById = new HashMap<>();
		for (CommonRegionRow row : rows) {
			namesById.put(row.getId(), row.getName());
		}

		Map<SigunguKey, Integer> index = new HashMap<>();
		for (CommonRegionRow row : rows) {
			if (LEVEL_SIGUNGU.equals(row.getLevel()) && row.getParentId() != null) {
				String sidoName = namesById.get(row.getParentId());
				if (sidoName != null) {
					index.put(new SigunguKey(sidoName, row.getName()), row.getId());
				}
			}
		}
		return Map.copyOf(index);
	}

	/**
	 * 지역 ID 가 지역 트리(전국·시도·시군구)에 있는지 확인한다. 가게 목록 필터의 regionId 검증이 쓴다. FUNC-STORE-004
	 * null 이나 없는 ID 는 false 다.
	 */
	public boolean existsRegion(Integer regionId) {
		if (regionId == null) {
			return false;
		}
		return getRegionTree().items().stream().anyMatch(node -> contains(node, regionId));
	}

	/** 전국 아래의 지역(시도·시군구) ID 인지 */
	public boolean isSubRegion(Integer regionId) {
		if (regionId == null) {
			return false;
		}
		return getRegionTree().items().stream()
			.flatMap(country -> country.children().stream())
			.anyMatch(node -> contains(node, regionId));
	}

	private boolean contains(CommonRegionNode node, int regionId) {
		return node.regionId() == regionId || node.children().stream().anyMatch(child -> contains(child, regionId));
	}

	/** 지역 캐시를 비운다. 다음 조회 때 DB에서 다시 읽는다 (가게 동기화 시작 시 호출) */
	@CacheEvict(cacheNames = {"regionTree", "sigunguIndex"}, allEntries = true)
	public void evictCache() {
		// 캐시 비우기는 @CacheEvict 가 처리한다
	}

	private CommonRegionNode toNode(CommonRegionRow row, Map<Integer, List<CommonRegionRow>> childrenByParent) {
		List<CommonRegionNode> children = childrenByParent.getOrDefault(row.getId(), List.of())
			.stream()
			.sorted(byName())
			.map(child -> toNode(child, childrenByParent))
			.toList();
		return CommonRegionNode.builder()
			.regionId(row.getId())
			.name(row.getName())
			.level(row.getLevel())
			.children(children)
			.build();
	}

	/** 한글 음절은 유니코드 순서가 가나다순이라 문자열 비교로 충분하다 */
	private Comparator<CommonRegionRow> byName() {
		return Comparator.comparing(CommonRegionRow::getName);
	}
}
