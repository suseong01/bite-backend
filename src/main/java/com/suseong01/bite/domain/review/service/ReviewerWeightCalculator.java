package com.suseong01.bite.domain.review.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.suseong01.bite.domain.review.dto.ReviewScoreInputRow;
import com.suseong01.bite.domain.review.dto.ReviewWeightUpsertRow;
import com.suseong01.bite.domain.review.dto.ReviewerExpertiseUpsertRow;
import com.suseong01.bite.domain.review.dto.ReviewerStatUpsertRow;
import com.suseong01.bite.domain.review.dto.ReviewerWeightResult;

import lombok.RequiredArgsConstructor;

/**
 * 리뷰어 가중치 계산(DB 없음). FUNC-RANKING-006 3-1~3-4
 * 반영 리뷰 전체를 받아 리뷰어 통계·분야 전문도·리뷰 반영도를 계산한다. 1바퀴(임시) 값은 이 안에서만 쓰고 돌려주지 않는다.
 * 중간 계산은 double, 결과는 소수 3자리(DECIMAL(4,3))로 반올림한다.
 */
@Component
@RequiredArgsConstructor
public class ReviewerWeightCalculator {

	private static final String[] DIST_KEYS = {"1.0-1.4", "1.5-1.9", "2.0-2.4", "2.5-2.9", "3.0-3.4", "3.5-3.9",
		"4.0-4.4", "4.5-5.0"};
	private static final double MIN_ADJUSTED = 1.0;
	private static final double MAX_ADJUSTED = 5.0;

	private final ReviewScoreProperties props;

	/** 한 리뷰어의 중간 계산값 */
	private static final class Member {

		int n;
		double avg;
		double shrunkAvg;
		double biasGlobal;
		int followers;
		double followerFactor;
		double discrimination;
		/** 비교 가능한 리뷰 수 m_u, 차이 e 의 합과 제곱합 */
		int comparable;
		double sumE;
		double sumE2;
		double bias;
		double agreement = 1.0;
		int[] dist = new int[DIST_KEYS.length];
		Map<Integer, Integer> categoryCounts = new HashMap<>();
	}

	/**
	 * @param reviews 반영 리뷰 전체
	 * @param followerCounts 회원별 팔로워 수(없으면 0)
	 */
	public ReviewerWeightResult calculate(List<ReviewScoreInputRow> reviews, Map<Long, Integer> followerCounts) {
		if (reviews.isEmpty()) {
			return ReviewerWeightResult.empty();
		}
		double mu = reviews.stream().mapToDouble(ReviewScoreInputRow::getRating).average().orElse(0);
		double sigma = Math.sqrt(reviews.stream().mapToDouble(r -> Math.pow(r.getRating() - mu, 2)).average()
			.orElse(0));

		Map<Long, Member> members = buildMembers(reviews, followerCounts, mu, sigma);
		Map<Long, Double> burst = burstFactors(reviews, members);

		Map<Long, Double> firstPassWeight = new HashMap<>();
		Map<Long, double[]> storeSums = new HashMap<>();
		for (ReviewScoreInputRow r : reviews) {
			Member m = members.get(r.getMemberId());
			double w0 = Math.min(props.weightCap(), expertiseWeight(m, r.getCategoryId())
				* burst.get(r.getReviewId()));
			firstPassWeight.put(r.getReviewId(), w0);
			double[] sums = storeSums.computeIfAbsent(r.getStoreId(), k -> new double[2]);
			sums[0] += w0;
			sums[1] += w0 * r.getRating();
		}
		collectComparisons(reviews, members, burst, firstPassWeight, storeSums, mu);
		members.values().forEach(this::settleBiasAndAgreement);

		return buildResult(reviews, members, burst, mu);
	}

	private Map<Long, Member> buildMembers(List<ReviewScoreInputRow> reviews, Map<Long, Integer> followerCounts,
		double mu, double sigma) {
		Map<Long, List<ReviewScoreInputRow>> byMember = reviews.stream()
			.collect(Collectors.groupingBy(ReviewScoreInputRow::getMemberId));
		Map<Long, Member> members = new HashMap<>();
		byMember.forEach((memberId, list) -> {
			Member m = new Member();
			m.n = list.size();
			m.avg = list.stream().mapToDouble(ReviewScoreInputRow::getRating).average().orElse(0);
			m.shrunkAvg = (m.n * m.avg + props.shrinkageK() * mu) / (m.n + props.shrinkageK());
			m.biasGlobal = m.shrunkAvg - mu;
			m.followers = followerCounts.getOrDefault(memberId, 0);
			double sf = Math.min(1.0, Math.log10(1 + m.followers) / props.follower().countScale());
			double sn = m.n / (m.n + props.follower().reviewHalfCount());
			m.followerFactor = 1 + props.follower().maxBonus() * sf * sn;
			m.discrimination = discrimination(list, m, sigma);
			for (ReviewScoreInputRow r : list) {
				m.categoryCounts.merge(r.getCategoryId(), 1, Integer::sum);
				m.dist[distIndex(r.getRating())]++;
			}
			members.put(memberId, m);
		});
		return members;
	}

	/** 변별력 D. n=1 이거나 σg=0 이면 상한 */
	private double discrimination(List<ReviewScoreInputRow> list, Member m, double sigma) {
		var d = props.discrimination();
		if (m.n == 1 || sigma == 0) {
			return d.max();
		}
		double sumSq = list.stream().mapToDouble(r -> Math.pow(r.getRating() - m.avg, 2)).sum();
		double variance = sumSq / (m.n - 1);
		double s2 = ((m.n - 1) * variance + d.priorWeight() * sigma * sigma) / ((m.n - 1) + d.priorWeight());
		return clamp(Math.sqrt(s2) / sigma, d.min(), d.max());
	}

	/** 분야 전문도 weight. 변별력이 낮으면 경험으로 덜 센다 */
	private double expertiseWeight(Member m, int categoryId) {
		var e = props.expertise();
		double nEff = m.categoryCounts.get(categoryId) * m.discrimination;
		if (nEff <= 1) {
			return e.minWeight();
		}
		return e.minWeight() + (e.maxWeight() - e.minWeight()) * (1 - Math.exp(-(nEff - 1) / e.timeConstant()));
	}

	/** 리뷰별 몰림 감쇠 B. 고득점 신규 리뷰가 같은 가게에서 ±windowDays 안에 몰리면 낮아진다 */
	private Map<Long, Double> burstFactors(List<ReviewScoreInputRow> reviews, Map<Long, Member> members) {
		var b = props.burst();
		Map<Long, Double> factors = new HashMap<>();
		Map<Long, List<ReviewScoreInputRow>> highByStore = new HashMap<>();
		for (ReviewScoreInputRow r : reviews) {
			factors.put(r.getReviewId(), 1.0);
			boolean high = r.getRating() >= b.minRating() && members.get(r.getMemberId()).n <= b.maxAuthorReviewCount();
			if (high) {
				highByStore.computeIfAbsent(r.getStoreId(), k -> new ArrayList<>()).add(r);
			}
		}
		Duration window = Duration.ofDays(b.windowDays());
		for (List<ReviewScoreInputRow> high : highByStore.values()) {
			high.sort(Comparator.comparing(ReviewScoreInputRow::getCreatedAt));
			int lo = 0;
			int hi = 0;
			for (int i = 0; i < high.size(); i++) {
				LocalDateTime t = high.get(i).getCreatedAt();
				while (Duration.between(high.get(lo).getCreatedAt(), t).compareTo(window) > 0) {
					lo++;
				}
				while (hi + 1 < high.size()
					&& Duration.between(t, high.get(hi + 1).getCreatedAt()).compareTo(window) <= 0) {
					hi++;
				}
				int others = hi - lo;
				factors.put(high.get(i).getReviewId(), 1.0 / (1 + b.decay() * Math.max(0, others - b.freeCount())));
			}
		}
		return factors;
	}

	/** 1바퀴 결과로 자기 리뷰를 뺀 가게 임시 평균과의 차이 e 를 리뷰어별로 모은다. 몰림 감쇠 리뷰는 제외 */
	private void collectComparisons(List<ReviewScoreInputRow> reviews, Map<Long, Member> members,
		Map<Long, Double> burst, Map<Long, Double> w0, Map<Long, double[]> storeSums, double mu) {
		for (ReviewScoreInputRow r : reviews) {
			double own = w0.get(r.getReviewId());
			double[] sums = storeSums.get(r.getStoreId());
			double refWeight = sums[0] - own;
			if (burst.get(r.getReviewId()) < 1.0 || refWeight < props.bias().minReferenceWeightSum()) {
				continue;
			}
			double storeMean = (props.priorWeight() * mu + (sums[1] - own * r.getRating()))
				/ (props.priorWeight() + refWeight);
			double e = r.getRating() - storeMean;
			Member m = members.get(r.getMemberId());
			m.comparable++;
			m.sumE += e;
			m.sumE2 += e * e;
		}
	}

	/** 최종 성향 b_u 와 합의 일치 A */
	private void settleBiasAndAgreement(Member m) {
		double bp = props.bias().priorWeight();
		if (m.comparable == 0) {
			m.bias = m.biasGlobal;
			return;
		}
		double biasResid = m.sumE / (m.comparable + bp);
		double lambda = m.comparable / (m.comparable + bp);
		m.bias = lambda * biasResid + (1 - lambda) * m.biasGlobal;
		if (m.comparable >= props.agreement().minComparableCount()) {
			double tau2 = m.sumE2 / m.comparable;
			double sumSq = m.sumE2 - 2 * biasResid * m.sumE + m.comparable * biasResid * biasResid;
			double v = (sumSq + bp * tau2) / (m.comparable + bp);
			if (v > 0) {
				m.agreement = clamp(Math.sqrt(tau2 / v), props.agreement().min(), props.agreement().max());
			}
		}
	}

	private ReviewerWeightResult buildResult(List<ReviewScoreInputRow> reviews, Map<Long, Member> members,
		Map<Long, Double> burst, double mu) {
		List<ReviewerStatUpsertRow> stats = new ArrayList<>();
		List<ReviewerExpertiseUpsertRow> expertise = new ArrayList<>();
		members.forEach((memberId, m) -> {
			stats.add(ReviewerStatUpsertRow.builder().memberId(memberId).reviewCount(m.n)
				.avgRating(round3(m.avg)).shrunkAvg(round3(m.shrunkAvg)).biasOffset(round3(m.bias))
				.followerCount(m.followers).followerFactor(round3(m.followerFactor))
				.discrimination(round3(m.discrimination)).agreement(round3(m.agreement))
				.comparableCount(m.comparable).ratingDist(distJson(m.dist)).build());
			m.categoryCounts.forEach((categoryId, count) -> expertise.add(new ReviewerExpertiseUpsertRow(memberId,
				categoryId, count, round3(expertiseWeight(m, categoryId)))));
		});

		List<ReviewWeightUpsertRow> weights = new ArrayList<>();
		for (ReviewScoreInputRow r : reviews) {
			Member m = members.get(r.getMemberId());
			double b = burst.get(r.getReviewId());
			double adjusted = clamp(r.getRating() - m.bias, MIN_ADJUSTED, MAX_ADJUSTED);
			double weight = Math.min(props.weightCap(), expertiseWeight(m, r.getCategoryId()) * m.discrimination
				* m.agreement * m.followerFactor * b);
			weights.add(new ReviewWeightUpsertRow(r.getReviewId(), round3(adjusted), round3(weight), round3(b)));
		}
		return new ReviewerWeightResult(round3(mu), stats, expertise, weights);
	}

	/** 0.5점 단위 8구간 인덱스. 5.0 은 마지막 구간 */
	private int distIndex(double rating) {
		long tenths = Math.round(rating * 10);
		return (int)Math.max(0, Math.min(DIST_KEYS.length - 1, (tenths - 10) / 5));
	}

	private String distJson(int[] dist) {
		StringBuilder sb = new StringBuilder("{");
		for (int i = 0; i < DIST_KEYS.length; i++) {
			sb.append(i == 0 ? "" : ",").append('"').append(DIST_KEYS[i]).append("\":").append(dist[i]);
		}
		return sb.append('}').toString();
	}

	private static double clamp(double v, double min, double max) {
		return Math.max(min, Math.min(max, v));
	}

	private static BigDecimal round3(double v) {
		return BigDecimal.valueOf(v).setScale(3, RoundingMode.HALF_UP);
	}
}
