package com.urlshortener.link.service;

import static com.urlshortener.link.constant.CodeConstants.MAX_ID;
import static com.urlshortener.link.constant.CodeConstants.SHUFFLE_HALF_BITS;
import static com.urlshortener.link.constant.CodeConstants.SHUFFLE_ROUNDS;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

// Scrambles ids before they become short codes, so codes do not run 1, 2, 3 and cannot be guessed one after another.
// It is a reversible one-to-one mapping (every id gets its own number, and the number leads back to the id),
// so the database still stores the plain id and nothing else needs to change.
// How it works: a Feistel network (the same idea as in block ciphers) on 42-bit numbers. 42 bits is a little
// more than the 62^7 numbers we use, so any result that falls outside is scrambled again until it fits ("cycle walking").
// Must stay identical in redirect-service, with the same secret key.
// This stops guessing and enumeration. It is not encryption, and the key should still be kept secret.
@Component
public class CodeShuffler {

    private static final long HALF_MASK = (1L << SHUFFLE_HALF_BITS) - 1;
    private static final long CODE_SPACE = MAX_ID + 1;

    private final long[] roundKeys;

    public CodeShuffler(@Value("${app.code-shuffle-key}") String secretKey) {
        this.roundKeys = deriveRoundKeys(secretKey);
    }

    // The scrambled number for an id. Turn it into a code with Base62.encode.
    public long shuffle(long id) {
        checkInRange(id);
        long value = encrypt(id);
        while (value >= CODE_SPACE) {
            value = encrypt(value);
        }
        return value;
    }

    // The id for a scrambled number, the exact opposite of shuffle
    public long unshuffle(long shuffled) {
        checkInRange(shuffled);
        long value = decrypt(shuffled);
        while (value >= CODE_SPACE) {
            value = decrypt(value);
        }
        return value;
    }

    private long encrypt(long value) {
        long left = value >>> SHUFFLE_HALF_BITS;
        long right = value & HALF_MASK;
        for (int round = 0; round < SHUFFLE_ROUNDS; round++) {
            long next = left ^ mix(right, roundKeys[round]);
            left = right;
            right = next;
        }
        return (left << SHUFFLE_HALF_BITS) | right;
    }

    private long decrypt(long value) {
        long left = value >>> SHUFFLE_HALF_BITS;
        long right = value & HALF_MASK;
        for (int round = SHUFFLE_ROUNDS - 1; round >= 0; round--) {
            long previous = right ^ mix(left, roundKeys[round]);
            right = left;
            left = previous;
        }
        return (left << SHUFFLE_HALF_BITS) | right;
    }

    // A cheap mixing function: the output looks unrelated to the input and depends on the key
    private long mix(long half, long roundKey) {
        long x = (half + roundKey) * 0x9E3779B97F4A7C15L;
        x ^= x >>> 29;
        x *= 0xBF58476D1CE4E5B9L;
        x ^= x >>> 32;
        return x & HALF_MASK;
    }

    // One key per round, taken from a hash of the secret
    private long[] deriveRoundKeys(String secretKey) {
        byte[] hash = sha256(secretKey);
        ByteBuffer buffer = ByteBuffer.wrap(hash);
        long[] keys = new long[SHUFFLE_ROUNDS];
        for (int round = 0; round < SHUFFLE_ROUNDS; round++) {
            keys[round] = buffer.getLong();
        }
        return keys;
    }

    private byte[] sha256(String text) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }

    private void checkInRange(long value) {
        if (value < 0 || value > MAX_ID) {
            throw new IllegalArgumentException("Number out of range: " + value);
        }
    }
}
