package com.suseong01.bite.global.util;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class HashUtilsTest {

	@Test
	void sha256ReturnsExpected64CharLowercaseHex() {
		String hash = HashUtils.sha256("hello");

		assertThat(hash)
			.hasSize(64)
			.isEqualTo("2cf24dba5fb0a30e26e83b2ac5b9e29e1b161e5c1fa7425e73043362938b9824");
	}

	@Test
	void sha256ThrowsOnNull() {
		assertThatThrownBy(() -> HashUtils.sha256(null))
			.isInstanceOf(IllegalArgumentException.class);
	}

}
