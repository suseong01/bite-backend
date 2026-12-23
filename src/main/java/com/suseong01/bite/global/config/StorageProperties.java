package com.suseong01.bite.global.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * S3 저장소 설정. application.yml 의 bite-backend.storage.s3.* 를 담는다. FUNC-REVIEW-002
 * 자격증명(access/secret key)은 여기 두지 않고 AWS 기본 자격증명 체인으로 해결한다.
 *
 * @param bucket        업로드 버킷 이름
 * @param region        버킷 리전(예: ap-northeast-2)
 * @param publicBaseUrl 저장한 키를 전체 URL 로 만들 때 앞에 붙이는 도메인(CDN 등). 끝 슬래시는 없어도 된다
 * @param keyPrefix     같은 버킷을 쓰는 환경을 구분하는 키 접두사(예: local/). 비어 있으면 붙이지 않는다. 끝 슬래시는 없어도 된다
 */
@ConfigurationProperties(prefix = "bite-backend.storage.s3")
public record StorageProperties(String bucket, String region, String publicBaseUrl, String keyPrefix) {

	public StorageProperties {
		keyPrefix = keyPrefix == null ? "" : keyPrefix.strip();
		if (!keyPrefix.isEmpty() && !keyPrefix.endsWith("/")) {
			keyPrefix += "/";
		}
	}
}
