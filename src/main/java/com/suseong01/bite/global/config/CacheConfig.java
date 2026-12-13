package com.suseong01.bite.global.config;

import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Configuration;

/**
 * 서버 메모리 캐시 설정. 거의 바뀌지 않는 마스터 데이터(카테고리·지역)를 캐시한다.
 * 기본 인메모리 캐시 매니저를 쓰며 캐시 이름은 각 서비스의 {@code @Cacheable}에서 정한다.
 * FUNC-COMMON-001, FUNC-COMMON-003
 */
@Configuration
@EnableCaching
public class CacheConfig {

}
