package com.example.inventory.io;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;

class CsvSupportTest {

    @Test
    void roundTripQuotedFields() {
        String csv =
                CsvSupport.write(
                        List.of("sku", "name"),
                        List.of(
                                List.of("A-1", "Cable, braided"),
                                List.of("B-2", "He said \"hi\"")));
        List<List<String>> rows = CsvSupport.parse(csv);
        assertThat(rows.get(1)).containsExactly("A-1", "Cable, braided");
        assertThat(rows.get(2)).containsExactly("B-2", "He said \"hi\"");
    }

    @Test
    void rejectsUnterminatedQuote() {
        assertThatThrownBy(() -> CsvSupport.parse("a,\"b"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
