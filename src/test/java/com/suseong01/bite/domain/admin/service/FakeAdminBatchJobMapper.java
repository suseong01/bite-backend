package com.suseong01.bite.domain.admin.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import com.suseong01.bite.domain.admin.dto.AdminBatchJobInsertRow;
import com.suseong01.bite.domain.admin.mapper.AdminBatchJobMapper;

/** 메모리에 batch_job_history 를 흉내 내는 가짜 매퍼 */
public class FakeAdminBatchJobMapper implements AdminBatchJobMapper {

	public static class Job {
		public Long id;
		public String jobName;
		public String status;
		public String triggeredBy;
		public LocalDateTime startedAt;
		public LocalDateTime finishedAt;
		public int processedCnt;
		public int failedCnt;
		public String message;
	}

	public final List<Job> jobs = new ArrayList<>();

	public Job addJob(String status, LocalDateTime startedAt) {
		return addJob("STORE_SYNC", status, startedAt);
	}

	public Job addJob(String jobName, String status, LocalDateTime startedAt) {
		Job job = new Job();
		job.id = (long)jobs.size() + 1;
		job.jobName = jobName;
		job.status = status;
		job.startedAt = startedAt;
		jobs.add(job);
		return job;
	}

	@Override
	public void insertRunning(AdminBatchJobInsertRow row) {
		Job job = addJob(row.getJobName(), "RUNNING", row.getStartedAt());
		job.triggeredBy = row.getTriggeredBy();
		row.setId(job.id);
	}

	@Override
	public boolean existsRunning(String jobName) {
		return jobs.stream().anyMatch(j -> j.jobName.equals(jobName) && j.status.equals("RUNNING"));
	}

	@Override
	public int failStaleRunning(String jobName, LocalDateTime threshold, LocalDateTime finishedAt, String message) {
		int count = 0;
		for (Job j : jobs) {
			if (j.jobName.equals(jobName) && j.status.equals("RUNNING") && j.startedAt.isBefore(threshold)) {
				j.status = "FAILED";
				j.finishedAt = finishedAt;
				j.message = message;
				count++;
			}
		}
		return count;
	}

	@Override
	public void finish(Long id, String status, LocalDateTime finishedAt, int processedCnt, int failedCnt,
		String message) {
		Job j = jobs.get(id.intValue() - 1);
		j.status = status;
		j.finishedAt = finishedAt;
		j.processedCnt = processedCnt;
		j.failedCnt = failedCnt;
		j.message = message;
	}

	@Override
	public LocalDateTime findLastSuccessStartedAt(String jobName) {
		return jobs.stream().filter(j -> j.jobName.equals(jobName) && j.status.equals("SUCCESS"))
			.map(j -> j.startedAt).max(LocalDateTime::compareTo).orElse(null);
	}
}
