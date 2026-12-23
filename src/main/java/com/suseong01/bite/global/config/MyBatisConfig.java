package com.suseong01.bite.global.config;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.Configuration;

/**
 * MyBatis 매퍼 스캔 설정. 각 도메인의 {@code mapper} 패키지를 스캔한다.
 */
@Configuration
@MapperScan("com.suseong01.bite.domain.*.mapper")
public class MyBatisConfig {

}
