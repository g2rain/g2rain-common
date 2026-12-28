package com.g2rain.common.utils;


import com.g2rain.common.exception.BusinessException;
import com.g2rain.common.exception.SystemErrorCode;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * <p>敏感配置加解密工具，AES-GCM（JDK {@code javax.crypto}）。</p>
 * <p>密文格式为 {@code Base64(IV + 密文)}，IV 12 字节、标签 128 位，密钥须为 Base64 编码的 256 位。</p>
 *
 * @author alpha
 * @since 2026/12/9
 */
public final class SecretCipher {

    private static final String TRANSFORMATION = "AES/GCM/NoPadding";

    private static final String ALGORITHM = "AES";

    private static final int IV_LENGTH_BYTES = 12;

    private static final int TAG_LENGTH_BITS = 128;

    private static final int KEY_LENGTH_BYTES = 32;

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private SecretCipher() {

    }

    /**
     * 加密明文。
     *
     * @param plain     明文
     * @param base64Key Base64 编码的 256 位密钥
     * @return Base64(IV + 密文)
     */
    public static String encrypt(String plain, String base64Key) {
        byte[] keyBytes = decodeKey(base64Key);
        byte[] iv = new byte[IV_LENGTH_BYTES];
        SECURE_RANDOM.nextBytes(iv);
        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, toSecretKey(keyBytes), new GCMParameterSpec(TAG_LENGTH_BITS, iv));
            byte[] cipherBytes = cipher.doFinal(plain.getBytes(StandardCharsets.UTF_8));
            ByteBuffer buffer = ByteBuffer.allocate(iv.length + cipherBytes.length);
            buffer.put(iv);
            buffer.put(cipherBytes);
            return Base64.getEncoder().encodeToString(buffer.array());
        } catch (GeneralSecurityException ex) {
            throw new BusinessException(SystemErrorCode.SECRET_CIPHER_ERROR, ex);
        }
    }

    /**
     * 解密密文。
     *
     * @param cipherText Base64(IV + 密文)
     * @param base64Key  Base64 编码的 256 位密钥
     * @return 明文
     */
    public static String decrypt(String cipherText, String base64Key) {
        byte[] keyBytes = decodeKey(base64Key);
        byte[] payload;
        try {
            payload = Base64.getDecoder().decode(cipherText);
        } catch (IllegalArgumentException ex) {
            throw new BusinessException(SystemErrorCode.SECRET_CIPHER_ERROR, ex);
        }
        if (payload.length <= IV_LENGTH_BYTES) {
            throw new BusinessException(SystemErrorCode.SECRET_CIPHER_ERROR);
        }
        byte[] iv = new byte[IV_LENGTH_BYTES];
        byte[] cipherBytes = new byte[payload.length - IV_LENGTH_BYTES];
        System.arraycopy(payload, 0, iv, 0, IV_LENGTH_BYTES);
        System.arraycopy(payload, IV_LENGTH_BYTES, cipherBytes, 0, cipherBytes.length);
        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, toSecretKey(keyBytes), new GCMParameterSpec(TAG_LENGTH_BITS, iv));
            byte[] plainBytes = cipher.doFinal(cipherBytes);
            return new String(plainBytes, StandardCharsets.UTF_8);
        } catch (GeneralSecurityException ex) {
            throw new BusinessException(SystemErrorCode.SECRET_CIPHER_ERROR, ex);
        }
    }

    private static byte[] decodeKey(String base64Key) {
        byte[] keyBytes;
        try {
            keyBytes = Base64.getDecoder().decode(base64Key);
        } catch (IllegalArgumentException ex) {
            throw new BusinessException(SystemErrorCode.SECRET_CIPHER_ERROR, ex);
        }
        if (keyBytes.length != KEY_LENGTH_BYTES) {
            throw new BusinessException(SystemErrorCode.SECRET_CIPHER_ERROR);
        }
        return keyBytes;
    }

    private static SecretKey toSecretKey(byte[] keyBytes) {
        return new SecretKeySpec(keyBytes, ALGORITHM);
    }
}
