package com.urlshortener.link.service;

import static com.urlshortener.link.constant.CodeConstants.MAX_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class Base62Test {

    @Test
    void encodesNumbers() {
        assertThat(Base62.encode(0)).isEqualTo("0");
        assertThat(Base62.encode(1)).isEqualTo("1");
        assertThat(Base62.encode(10)).isEqualTo("a");
        assertThat(Base62.encode(61)).isEqualTo("Z");
        assertThat(Base62.encode(62)).isEqualTo("10");
        assertThat(Base62.encode(MAX_ID)).isEqualTo("ZZZZZZZ");
    }

    @Test
    void decodesCodes() {
        assertThat(Base62.decode("0")).isEqualTo(0);
        assertThat(Base62.decode("a")).isEqualTo(10);
        assertThat(Base62.decode("10")).isEqualTo(62);
        assertThat(Base62.decode("ZZZZZZZ")).isEqualTo(MAX_ID);
    }

    @Test
    void decodeReturnsTheOriginalNumber() {
        for (long id = 0; id < 100_000; id++) {
            assertThat(Base62.decode(Base62.encode(id))).isEqualTo(id);
        }
    }

    @Test
    void rejectsInvalidIds() {
        assertThatThrownBy(() -> Base62.encode(-1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Base62.encode(MAX_ID + 1)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsInvalidCodes() {
        assertThatThrownBy(() -> Base62.decode(null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Base62.decode("")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Base62.decode("abc-def")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Base62.decode("ZZZZZZZZ")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Base62.decode("01")).isInstanceOf(IllegalArgumentException.class);
    }
}
