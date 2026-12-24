package com.example.inventory.cli;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.inventory.model.StockStatus;
import java.util.List;
import org.junit.jupiter.api.Test;

class CliSupportTest {

    @Test
    void tableAndAnsiRenderWithoutColorWhenDisabled() {
        String table =
                TableFormatter.render(
                        List.of("SKU", "Qty"),
                        List.of(List.of("A-1", "3"), List.of("LONG-SKU", "12")));
        assertThat(table).contains("SKU").contains("LONG-SKU");
        Ansi ansi = new Ansi(false);
        assertThat(ansi.status(StockStatus.LOW, "LOW")).isEqualTo("LOW");
        Ansi color = new Ansi(true);
        assertThat(color.green("ok")).contains("ok");
        assertThat(TableFormatter.visibleLength(color.red("OUT"))).isEqualTo(3);
    }
}
