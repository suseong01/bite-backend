package com.suseong01.bite.global.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.security.SecurityScheme;

class SwaggerConfigTest {

	@Test
	@DisplayName("OpenAPI 빈에 기본 정보와 JWT Bearer 인증 스킴이 설정된다")
	void openAPI_containsInfoAndBearerAuthScheme() {
		SwaggerConfig config = new SwaggerConfig();

		OpenAPI openAPI = config.openAPI();

		assertThat(openAPI.getInfo().getTitle()).isEqualTo("BITE API");
		assertThat(openAPI.getInfo().getVersion()).isEqualTo("v1");
		assertThat(openAPI.getServers())
				.extracting("url")
				.containsExactly("/");
		assertThat(openAPI.getSecurity())
				.anySatisfy(requirement -> assertThat(requirement).containsKey("bearerAuth"));

		SecurityScheme scheme = openAPI.getComponents().getSecuritySchemes().get("bearerAuth");
		assertThat(scheme).isNotNull();
		assertThat(scheme.getType()).isEqualTo(SecurityScheme.Type.HTTP);
		assertThat(scheme.getScheme()).isEqualTo("bearer");
		assertThat(scheme.getBearerFormat()).isEqualTo("JWT");
	}

}
