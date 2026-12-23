package com.suseong01.bite.global.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * Refresh Token 해시 등에 사용하는 순수 해시 유틸리티.
 */
public final class HashUtils {

	private static final String SHA_256 = "SHA-256";

	private HashUtils() {
	}

	/**
	 * 입력 문자열을 SHA-256으로 해시해 64자리 소문자 16진수 문자열로 반환한다.
	 */
	public static String sha256(String value) {
		if (value == null) {
			throw new IllegalArgumentException("해시 대상 문자열은 null일 수 없습니다.");
		}
		try {
			MessageDigest digest = MessageDigest.getInstance(SHA_256);
			byte[] hashed = digest.digest(value.getBytes(StandardCharsets.UTF_8));
			return HexFormat.of().formatHex(hashed);
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException("SHA-256 알고리즘을 사용할 수 없습니다.", e);
		}
	}

}
