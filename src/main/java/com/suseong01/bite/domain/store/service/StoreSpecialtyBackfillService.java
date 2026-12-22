package com.suseong01.bite.domain.store.service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import com.suseong01.bite.domain.common.dto.CommonSpecialtyClassification;
import com.suseong01.bite.domain.common.facade.CommonFacade;
import com.suseong01.bite.domain.store.dto.StoreSpecialtyBackfillMode;
import com.suseong01.bite.domain.store.dto.StoreSpecialtyBackfillRequest;
import com.suseong01.bite.domain.store.dto.StoreSpecialtyBackfillResult;
import com.suseong01.bite.domain.store.dto.StoreSpecialtyCategoryName;
import com.suseong01.bite.domain.store.dto.StoreSpecialtyChange;
import com.suseong01.bite.domain.store.dto.StoreSpecialtyRow;
import com.suseong01.bite.domain.store.mapper.StoreSpecialtyMapper;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * 이미 적재된 가게의 특화 카테고리를 일괄 분류한다. FUNC-COMMON-002
 * 판정은 동기화와 같은 {@link StoreSpecialtyDecider}를 쓴다. ID 순서로 나눠 읽어 전체를 메모리에 올리지 않고,
 * 값이 바뀌는 가게만 쓴다. 중간에 멈추면 처음부터 다시 돌리거나 startAfterId 로 이어서 돌린다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StoreSpecialtyBackfillService {

	private static final String CHANGE_HEADER = "store_id,category_id,previous_id,specialty_id";
	private static final int PROGRESS_LOG_INTERVAL = 50;
	private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS");

	private final StoreSpecialtyMapper storeSpecialtyMapper;
	private final CommonFacade commonFacade;
	private final StoreSpecialtyDecider storeSpecialtyDecider;
	private final StoreSpecialtyChunkWriter storeSpecialtyChunkWriter;

	public StoreSpecialtyBackfillResult backfill(StoreSpecialtyBackfillRequest request) {
		return switch (request.mode()) {
			case DRY_RUN, APPLY -> classify(request);
			case ROLLBACK -> rollback(request);
			case OFF -> throw new IllegalArgumentException("실행 방식이 off 입니다");
		};
	}

	private StoreSpecialtyBackfillResult classify(StoreSpecialtyBackfillRequest request) {
		boolean apply = request.mode() == StoreSpecialtyBackfillMode.APPLY;
		// 캐시가 시드 적용 전의 트리를 들고 있으면 아무것도 분류하지 못한다
		commonFacade.refreshMasterData();

		String stamp = LocalDateTime.now().format(STAMP);
		String prefix = (apply ? "apply-" : "dry-run-") + stamp;
		Map<Integer, String> names = storeSpecialtyMapper.findCategoryNames().stream()
			.collect(Collectors.toMap(StoreSpecialtyCategoryName::getId, StoreSpecialtyCategoryName::getName));
		StoreSpecialtyReport report = new StoreSpecialtyReport(names,
			request.outputDir().resolve(prefix + "-mismatches.csv"));
		Path summaryFile = request.outputDir().resolve(prefix + "-summary.csv");
		Path changeFile = request.outputDir().resolve(prefix + "-changes.csv");
		if (apply) {
			StoreSpecialtyReport.write(changeFile, CHANGE_HEADER + "\n");
		}

		Counter counter = new Counter();
		long afterId = request.startAfterId();
		int chunks = 0;
		List<StoreSpecialtyRow> rows = storeSpecialtyMapper.findChunk(afterId, request.chunkSize());
		while (!rows.isEmpty()) {
			List<StoreSpecialtyChange> changes = new ArrayList<>();
			for (StoreSpecialtyRow row : rows) {
				decide(row, report, counter, changes);
			}
			if (apply && !changes.isEmpty()) {
				int applied = storeSpecialtyChunkWriter.apply(changes, done -> record(changeFile, done));
				counter.changed += applied;
				counter.conflicted += changes.size() - applied;
			}
			afterId = rows.get(rows.size() - 1).getId();
			if (++chunks % PROGRESS_LOG_INTERVAL == 0) {
				log.info("특화 일괄 분류 진행: 마지막 ID {}, 읽음 {}", afterId, counter.scanned);
			}
			rows = storeSpecialtyMapper.findChunk(afterId, request.chunkSize());
		}

		report.save(summaryFile, request.outputDir().resolve(prefix + "-samples.csv"));
		return counter.result(afterId, apply ? changeFile : summaryFile);
	}

	private void decide(StoreSpecialtyRow row, StoreSpecialtyReport report, Counter counter,
		List<StoreSpecialtyChange> changes) {
		counter.scanned++;
		Integer current = row.getSpecialtyCategoryId();
		Integer next = storeSpecialtyDecider.decide(current, row.getSourceKey(), row.getName(), row.getCategoryId());
		CommonSpecialtyClassification classified =
			commonFacade.classifySpecialty(row.getSourceKey(), row.getName(), row.getCategoryId());

		if (next == null && classified.held()) {
			counter.held++;
		}
		if (current != null && current.equals(next)) {
			if (classified.categoryId() != null && !classified.categoryId().equals(current)) {
				counter.mismatched++;
				report.mismatch(row, classified.categoryId());
			}
			return;
		}
		if (Objects.equals(current, next)) {
			return;
		}
		if (next == null) {
			counter.cleared++;
		} else {
			counter.assigned++;
		}
		report.change(row, next);
		changes.add(new StoreSpecialtyChange(row.getId(), row.getCategoryId(), row.getName(), current, next));
	}

	private static void record(Path changeFile, List<StoreSpecialtyChange> applied) {
		StringBuilder lines = new StringBuilder();
		applied.forEach(change -> lines.append(change.getStoreId()).append(',')
			.append(change.getCategoryId()).append(',')
			.append(Objects.toString(change.getPreviousId(), "")).append(',')
			.append(Objects.toString(change.getSpecialtyId(), "")).append('\n'));
		StoreSpecialtyReport.append(changeFile, lines.toString());
	}

	private StoreSpecialtyBackfillResult rollback(StoreSpecialtyBackfillRequest request) {
		if (request.rollbackFile() == null) {
			throw new IllegalArgumentException("되돌릴 변경 기록 파일이 필요합니다(rollback-file)");
		}
		List<StoreSpecialtyChange> changes = readChanges(request.rollbackFile());
		Counter counter = new Counter();
		counter.scanned = changes.size();
		for (int from = 0; from < changes.size(); from += request.chunkSize()) {
			List<StoreSpecialtyChange> chunk =
				changes.subList(from, Math.min(from + request.chunkSize(), changes.size()));
			int restored = storeSpecialtyChunkWriter.restore(chunk);
			counter.changed += restored;
			counter.conflicted += chunk.size() - restored;
		}
		long lastId = changes.isEmpty() ? 0 : changes.get(changes.size() - 1).getStoreId();
		return counter.result(lastId, request.rollbackFile());
	}

	private static List<StoreSpecialtyChange> readChanges(Path file) {
		try {
			List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
			if (lines.isEmpty() || !CHANGE_HEADER.equals(lines.get(0))) {
				throw new IllegalArgumentException("변경 기록 파일이 아닙니다: " + file);
			}
			return lines.stream()
				.skip(1)
				.filter(line -> !line.isBlank())
				.map(line -> line.split(",", -1))
				.map(cells -> new StoreSpecialtyChange(Long.valueOf(cells[0]), Integer.valueOf(cells[1]), null,
					toId(cells[2]), toId(cells[3])))
				.toList();
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private static Integer toId(String cell) {
		return cell.isEmpty() ? null : Integer.valueOf(cell);
	}

	private static final class Counter {

		private long scanned;
		private long changed;
		private long assigned;
		private long cleared;
		private long held;
		private long mismatched;
		private long conflicted;

		private StoreSpecialtyBackfillResult result(long lastId, Path outputFile) {
			return new StoreSpecialtyBackfillResult(scanned, changed, assigned, cleared, held, mismatched,
				conflicted, lastId, outputFile);
		}
	}
}
