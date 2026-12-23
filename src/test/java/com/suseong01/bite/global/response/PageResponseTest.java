package com.suseong01.bite.global.response;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

class PageResponseTest {

	@Test
	void ofComputesHasNextTrueWhenMoreItemsExist() {
		PageResponse<String> response = PageResponse.of(List.of("a", "b"), 0, 2, 5);

		assertThat(response.items()).containsExactly("a", "b");
		assertThat(response.page()).isEqualTo(0);
		assertThat(response.size()).isEqualTo(2);
		assertThat(response.totalCount()).isEqualTo(5);
		assertThat(response.hasNext()).isTrue();
	}

	@Test
	void ofComputesHasNextFalseOnLastPage() {
		PageResponse<String> response = PageResponse.of(List.of("c"), 2, 2, 5);

		assertThat(response.hasNext()).isFalse();
	}

	@Test
	void nullItemsNormalizedToEmptyList() {
		PageResponse<String> response = PageResponse.of(null, 0, 20, 0);

		assertThat(response.items()).isEmpty();
		assertThat(response.hasNext()).isFalse();
	}

}
