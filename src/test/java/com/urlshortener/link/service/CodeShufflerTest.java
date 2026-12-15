package com.urlshortener.link.service;

import static com.urlshortener.link.constant.CodeConstants.MAX_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;

class CodeShufflerTest {

    CodeShuffler shuffler = new CodeShuffler("test-key");

    @Test
    void unshuffleIsTheExactOppositeOfShuffle() {
        long[] ids = {0, 1, 2, 3, 62, 1000, 123_456_789L, MAX_ID - 1, MAX_ID};
        for (long id : ids) {
            assertThat(shuffler.unshuffle(shuffler.shuffle(id))).isEqualTo(id);
        }
    }

    @Test
    void roundTripsRandomIdsAcrossTheWholeRange() {
        Random random = new Random(42);
        for (int i = 0; i < 100_000; i++) {
            long id = Math.floorMod(random.nextLong(), MAX_ID + 1);
            assertThat(shuffler.unshuffle(shuffler.shuffle(id))).isEqualTo(id);
        }
    }

    @Test
    void everyResultFitsInSevenCharacters() {
        for (long id = 0; id < 50_000; id++) {
            assertThat(shuffler.shuffle(id)).isBetween(0L, MAX_ID);
        }
    }

    @Test
    void twoIdsNeverShareACode() {
        Set<Long> seen = new HashSet<>();
        for (long id = 1; id <= 300_000; id++) {
            assertThat(seen.add(shuffler.shuffle(id))).as("id %d collided", id).isTrue();
        }
    }

    @Test
    void followingIdsDoNotGiveFollowingCodes() {
        long[] shuffled = new long[10];
        for (int i = 0; i < 10; i++) {
            shuffled[i] = shuffler.shuffle(i + 1);
        }
        Set<Long> gaps = new HashSet<>();
        for (int i = 1; i < 10; i++) {
            gaps.add(shuffled[i] - shuffled[i - 1]);
        }
        assertThat(gaps).hasSizeGreaterThan(6);   // a plain counter or a simple multiplier would give one repeating gap
    }

    @Test
    void aDifferentKeyGivesDifferentCodes() {
        CodeShuffler other = new CodeShuffler("another-key");

        assertThat(other.shuffle(1)).isNotEqualTo(shuffler.shuffle(1));
        assertThat(other.shuffle(2)).isNotEqualTo(shuffler.shuffle(2));
    }

    @Test
    void rejectsNumbersOutsideTheCodeSpace() {
        assertThatThrownBy(() -> shuffler.shuffle(-1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> shuffler.shuffle(MAX_ID + 1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> shuffler.unshuffle(MAX_ID + 1)).isInstanceOf(IllegalArgumentException.class);
    }

    // The same table is in redirect-service's test. If either service changes the scramble, both tests must change together.
    @Test
    void givesTheAgreedCodesForAKnownKey() {
        assertThat(codeFor(1)).isEqualTo("K0C1boS");
        assertThat(codeFor(2)).isEqualTo("1MmfmDS");
        assertThat(codeFor(3)).isEqualTo("UduI9Y3");
        assertThat(codeFor(1000)).isEqualTo("6uBj8K7");
        assertThat(codeFor(123_456_789L)).isEqualTo("LwxKzoa");
        assertThat(codeFor(MAX_ID)).isEqualTo("dIt489");
    }

    private String codeFor(long id) {
        return Base62.encode(shuffler.shuffle(id));
    }
}
