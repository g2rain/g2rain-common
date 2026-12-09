package com.g2rain.common.utils;

import com.g2rain.common.exception.BusinessException;
import com.g2rain.common.exception.SystemErrorCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DisplayName("SecretCipher 测试")
class SecretCipherTest {

    private static final String KEY = Base64.getEncoder().encodeToString(new byte[32]);

    @Test
    @DisplayName("加密后再解密可还原明文")
    void encryptThenDecryptRestoresPlain() {
        String plain = "secret-header-value";
        String cipherText = SecretCipher.encrypt(plain, KEY);
        assertEquals(plain, SecretCipher.decrypt(cipherText, KEY));
    }

    @Test
    @DisplayName("同一明文两次加密结果不同")
    void samePlainEncryptsToDifferentCipher() {
        String plain = "same-plain";
        String first = SecretCipher.encrypt(plain, KEY);
        String second = SecretCipher.encrypt(plain, KEY);
        assertNotEquals(first, second);
        assertEquals(plain, SecretCipher.decrypt(first, KEY));
        assertEquals(plain, SecretCipher.decrypt(second, KEY));
    }

    @Test
    @DisplayName("密钥错误时抛异常")
    void wrongKeyThrows() {
        String cipherText = SecretCipher.encrypt("plain", KEY);
        byte[] otherKey = new byte[32];
        otherKey[0] = 1;
        String wrongKey = Base64.getEncoder().encodeToString(otherKey);
        BusinessException ex = assertThrows(BusinessException.class,
            () -> SecretCipher.decrypt(cipherText, wrongKey));
        assertEquals(SystemErrorCode.SECRET_CIPHER_ERROR.code(), ex.getErrorCode());
    }

    @Test
    @DisplayName("密文被篡改时抛异常")
    void tamperedCipherThrows() {
        String cipherText = SecretCipher.encrypt("plain", KEY);
        byte[] payload = Base64.getDecoder().decode(cipherText);
        payload[payload.length - 1] ^= 0x01;
        String tampered = Base64.getEncoder().encodeToString(payload);
        BusinessException ex = assertThrows(BusinessException.class,
            () -> SecretCipher.decrypt(tampered, KEY));
        assertEquals(SystemErrorCode.SECRET_CIPHER_ERROR.code(), ex.getErrorCode());
    }

    @Test
    @DisplayName("密钥长度不对时抛异常")
    void invalidKeyLengthThrows() {
        String shortKey = Base64.getEncoder().encodeToString(new byte[16]);
        BusinessException encryptEx = assertThrows(BusinessException.class,
            () -> SecretCipher.encrypt("plain", shortKey));
        assertEquals(SystemErrorCode.SECRET_CIPHER_ERROR.code(), encryptEx.getErrorCode());

        BusinessException decryptEx = assertThrows(BusinessException.class,
            () -> SecretCipher.decrypt("irrelevant", shortKey));
        assertEquals(SystemErrorCode.SECRET_CIPHER_ERROR.code(), decryptEx.getErrorCode());
    }
}
