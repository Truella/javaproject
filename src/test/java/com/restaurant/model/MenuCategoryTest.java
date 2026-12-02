
package com.restaurant.model;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

class MenuCategoryTest {

    @Test
    void shouldAddItemToCategory() {

        // Arrange
        MenuCategory rice = new MenuCategory("Rice");

        MenuItem jollof = new MenuItem(
                "Jollof Rice",
                new BigDecimal("3500"),
                rice);

        // Act
        rice.addItem(jollof);

        // Assert
        assertTrue(rice.getItems().contains(jollof));
        assertEquals(rice, jollof.getCategory());
    }

    @Test
    void shouldRemoveItemFromCategory() {

        // Arrange
        MenuCategory rice = new MenuCategory("Rice");

        MenuItem jollof = new MenuItem(
                "Jollof Rice",
                new BigDecimal("3500"),
                rice);

        rice.addItem(jollof);

        // Act
        rice.removeItem(jollof);

        // Assert
        assertFalse(rice.getItems().contains(jollof));
        assertNull(jollof.getCategory());
    }

    @Test
    void shouldMoveItemToAnotherCategory() {

        // Arrange
        MenuCategory rice = new MenuCategory("Rice");
        MenuCategory drinks = new MenuCategory("Drinks");

        MenuItem jollof = new MenuItem(
                "Jollof Rice",
                new BigDecimal("3500"),
                rice);

        rice.addItem(jollof);

        // Act
        drinks.addItem(jollof);

        // Assert
        assertFalse(rice.getItems().contains(jollof));
        assertTrue(drinks.getItems().contains(jollof));
        assertEquals(drinks, jollof.getCategory());
    }

    @Test
    void shouldNotAddSameItemTwice() {

        // Arrange
        MenuCategory rice = new MenuCategory("Rice");

        MenuItem jollof = new MenuItem(
                "Jollof Rice",
                new BigDecimal("3500"),
                rice);

        // Act
        rice.addItem(jollof);
        rice.addItem(jollof);

        // Assert
        assertEquals(1, rice.getItems().size());
    }

    @Test
    void shouldRejectNullItem() {

        // Arrange
        MenuCategory rice = new MenuCategory("Rice");

        // Assert
        assertThrows(
                NullPointerException.class,
                () -> rice.addItem(null));
    }
}
// test file is retained; Stream B tests are in MenuPersistenceTest
