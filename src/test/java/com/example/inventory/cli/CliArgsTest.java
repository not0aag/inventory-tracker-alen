package com.example.inventory.cli;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.inventory.model.ValidationException;
import org.junit.jupiter.api.Test;

class CliArgsTest {

    @Test
    void parsesFlagsOptionsAndPositionals() {
        CliArgs args =
                CliArgs.parse(
                        new String[] {"product", "add", "--sku", "A-1", "--dry-run", "--qty=4"});
        assertThat(args.positional(0)).isEqualTo("product");
        assertThat(args.option("sku")).isEqualTo("A-1");
        assertThat(args.flag("dry-run")).isTrue();
        assertThat(args.intOption("qty", 0)).isEqualTo(4);
        assertThatThrownBy(() -> args.requireOption("name"))
                .isInstanceOf(ValidationException.class);
    }
}
