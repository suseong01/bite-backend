package com.suseong01.bite.domain.store.service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;

import com.suseong01.bite.domain.store.dto.StoreSpecialtyRow;

/**
 * 일괄 분류 보고서. 기본·특화별 건수, 특화별 표본, 상호명 분류와 다른 기존 값을 CSV 로 남긴다. FUNC-COMMON-002
 */
class StoreSpecialtyReport {

	static final int SAMPLE_SIZE = 50;
	/** 엑셀에서 한글이 깨지지 않게 붙이는 표시 */
	private static final String BOM = "\uFEFF";

	private final Map<Integer, String> names;
	private final Path mismatchFile;
	private final Map<String, Long> counts = new TreeMap<>();
	private final Map<Integer, List<String>> samples = new HashMap<>();
	private final Map<Integer, Integer> seen = new HashMap<>();
	private final Random random = new Random(0);

	StoreSpecialtyReport(Map<Integer, String> names, Path mismatchFile) {
		this.names = names;
		this.mismatchFile = mismatchFile;
		write(mismatchFile, BOM + "store_id,base,name,current,classified\n");
	}

	/** 값이 바뀌는 가게 */
	void change(StoreSpecialtyRow row, Integer next) {
		String key = String.join(",", name(row.getCategoryId()), name(row.getSpecialtyCategoryId()), name(next));
		counts.merge(key, 1L, Long::sum);
		if (next != null) {
			sample(next, String.join(",", String.valueOf(row.getId()), name(row.getCategoryId()),
				quote(row.getName()), name(next)));
		}
	}

	/** 허용되는 기존 값을 유지하지만 상호명 분류와 다른 가게 */
	void mismatch(StoreSpecialtyRow row, Integer classified) {
		append(mismatchFile, String.join(",", String.valueOf(row.getId()), name(row.getCategoryId()),
			quote(row.getName()), name(row.getSpecialtyCategoryId()), name(classified)) + "\n");
	}

	void save(Path summaryFile, Path sampleFile) {
		StringBuilder summary = new StringBuilder(BOM + "base,before,after,count\n");
		counts.forEach((key, count) -> summary.append(key).append(',').append(count).append('\n'));
		write(summaryFile, summary.toString());

		StringBuilder sampled = new StringBuilder(BOM + "store_id,base,name,specialty\n");
		samples.values().forEach(lines -> lines.forEach(line -> sampled.append(line).append('\n')));
		write(sampleFile, sampled.toString());
	}

	/** 특화마다 같은 확률로 SAMPLE_SIZE 개를 남긴다(ID 앞쪽에 몰리지 않게) */
	private void sample(Integer specialtyId, String line) {
		List<String> lines = samples.computeIfAbsent(specialtyId, key -> new ArrayList<>());
		int count = seen.merge(specialtyId, 1, Integer::sum);
		if (lines.size() < SAMPLE_SIZE) {
			lines.add(line);
			return;
		}
		int at = random.nextInt(count);
		if (at < SAMPLE_SIZE) {
			lines.set(at, line);
		}
	}

	private String name(Integer categoryId) {
		return categoryId == null ? "" : names.getOrDefault(categoryId, String.valueOf(categoryId));
	}

	private static String quote(String value) {
		return '"' + value.replace("\"", "\"\"") + '"';
	}

	static void write(Path file, String content) {
		try {
			Files.createDirectories(file.toAbsolutePath().getParent());
			try (Writer writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8,
				StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING)) {
				writer.write(content);
			}
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	static void append(Path file, String content) {
		try {
			Files.writeString(file, content, StandardCharsets.UTF_8, StandardOpenOption.APPEND);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}
}
