package com.suseong01.bite.global.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import lombok.RequiredArgsConstructor;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;

/**
 * S3 클라이언트 설정. 자격증명은 코드에 두지 않고 AWS 기본 자격증명 체인
 * (환경변수 AWS_ACCESS_KEY_ID/AWS_SECRET_ACCESS_KEY, IAM 역할, 프로파일 등)으로 해결한다. FUNC-REVIEW-002
 */
@Configuration
@RequiredArgsConstructor
public class S3Config {

	private final StorageProperties storageProperties;

	@Bean
	public S3Client s3Client() {
		return S3Client.builder()
			.region(Region.of(storageProperties.region()))
			.credentialsProvider(DefaultCredentialsProvider.create())
			.build();
	}
}
