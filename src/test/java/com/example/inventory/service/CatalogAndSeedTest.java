package com.example.inventory.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.inventory.AppContext;
import com.example.inventory.model.ValidationException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CatalogAndSeedTest {

    private AppContext app;

    @BeforeEach
    void setUp() {
        app = AppContext.inMemory();
    }

    @AfterEach
    void tearDown() {
        app.close();
    }

    @Test
    void catalogCrudAndSeedDemo() {
        var category = app.catalog().addCategory("Parts", "Spare parts");
        var supplier =
                app.catalog().addSupplier("Supply Co", "Sam", "sam@supply.example", "555", 6);
        assertThat(app.catalog().listCategories()).hasSize(1);
        app.catalog().updateCategory(category.getId(), "Parts", "Updated");
        app.catalog().updateSupplier(supplier.getId(), null, "Samantha", null, null, 7, true);
        assertThat(app.catalog().requireSupplier(supplier.getId()).getLeadTimeDays()).isEqualTo(7);

        int seeded = app.seed().seedDemoData();
        assertThat(seeded).isGreaterThan(10);
        assertThat(app.seed().seedDemoData()).isZero();
        var electronics = app.catalog().requireCategoryByName("Electronics");
        assertThatThrownBy(() -> app.catalog().deleteCategory(electronics.getId()))
                .isInstanceOf(ValidationException.class);
        app.catalog().deleteCategory(category.getId());
        app.catalog().deactivateSupplier(supplier.getId());
        assertThat(app.catalog().requireSupplier(supplier.getId()).isActive()).isFalse();
    }
}
